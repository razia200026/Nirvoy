package com.example.safetyapp.sos;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.safetyapp.Contact;
import com.example.safetyapp.MainActivity;
import com.example.safetyapp.R;
import com.example.safetyapp.VideoRecordingService;
import com.example.safetyapp.helper.AppLanguage;
import com.example.safetyapp.helper.EmergencyNumbers;
import com.example.safetyapp.sos.SosState.Phase;
import com.example.safetyapp.ui.Screen;
import com.example.safetyapp.voice.VoiceSos;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.List;

/**
 * The one place an SOS happens. Between emergencies it watches for shakes and power-button
 * presses; every trigger in the app ends up in {@link #trigger}. The countdown and sending run
 * here and not in the screen, so the alert goes out even if the screen cannot be shown.
 */
public class SosService extends Service
        implements SosEngine.Host, SmsGateway.Listener, LiveLocationSession.Listener, TriggerSensors.Listener {

    /** What the user has chosen. The only file in Android's backup, see res/xml. */
    public static final String SETTINGS = "AppSettingsPrefs";
    /** Notes that would be wrong on the user's next phone. */
    public static final String THIS_PHONE = "this_phone";
    public static final String SETTING_SHAKES = "shake_count_threshold";
    public static final String SETTING_PRESSES = "power_press_count";
    public static final String SETTING_CALLS = "call_contacts";
    public static final int DEFAULT_COUNT = 3;

    private static final String TAG = "SosService";
    private static final String ACTION_REFRESH = "refresh";
    private static final String ACTION_TRIGGER = "trigger";
    private static final String ACTION_CANCEL = "cancel";
    private static final String ACTION_SEND_NOW = "send_now";
    private static final String ACTION_STOP = "stop";
    private static final String ACTION_STOP_SAFE = "stop_safe";
    private static final String ACTION_STOP_CALLS = "stop_calls";
    private static final String ACTION_CALL = "call";
    private static final String EXTRA_TRIGGER = "trigger";

    private static final long FAST_LOCATION_MS = 5_000;
    private static final long SLOW_LOCATION_MS = 30_000;
    /** After this long, saving battery matters more than following every step. */
    private static final long FAST_LOCATION_PERIOD_MS = 15 * 60_000;

    private static final MutableLiveData<SosState> STATE = new MutableLiveData<>(SosState.IDLE);
    private static boolean running;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable slowDownLocation = this::slowDownLocation;
    private SosEngine engine;
    private SosStore store;
    private SmsGateway sms;
    private TriggerSensors sensors;
    private LocationFeed locationFeed;
    private AddressFinder addressFinder;
    private LiveLocationSession livePage;
    private boolean isSafe;
    private PowerManager.WakeLock wakeLock;
    private SosState shown = SosState.IDLE;
    private String shownText;

    static boolean isRunning() {
        return running;
    }

    public static LiveData<SosState> state() {
        return STATE;
    }

    /** Starts an SOS, whatever the reason. Ignored while one is already running. */
    public static void trigger(Context context, SosTrigger trigger) {
        send(context, new Intent(ACTION_TRIGGER).putExtra(EXTRA_TRIGGER, trigger.name()));
    }

    public static void cancel(Context context) {
        send(context, new Intent(ACTION_CANCEL));
    }

    public static void sendNow(Context context) {
        send(context, new Intent(ACTION_SEND_NOW));
    }

    /** @param isSafe whether everyone who was alerted gets a message that the user is safe */
    public static void stop(Context context, boolean isSafe) {
        send(context, new Intent(isSafe ? ACTION_STOP_SAFE : ACTION_STOP));
    }

    /** No more calls to the contacts, for example because the user is about to call the police. */
    public static void stopCalls(Context context) {
        send(context, new Intent(ACTION_STOP_CALLS));
    }

    /** Calls the contacts one after another, starting now. */
    public static void callContacts(Context context) {
        send(context, new Intent(ACTION_CALL));
    }

    /**
     * Call when settings, login or permissions may have changed, and when one of our screens
     * becomes visible: Android allows more from then on, such as using the location.
     */
    public static void refresh(Context context) {
        boolean wasInterrupted = SosStore.get(context).activeSos(System.currentTimeMillis()) != null;
        if (running || wasInterrupted || wantsGuard(context)) send(context, new Intent(ACTION_REFRESH));
    }

    private static void send(Context context, Intent intent) {
        intent.setClass(context, SosService.class);
        if (running) {
            context.startService(intent);
            return;
        }
        try {
            ContextCompat.startForegroundService(context, intent);
        } catch (IllegalStateException e) {
            // Android 12+, in the background. This is enough while another service is on, such as VoiceService.
            Log.w(TAG, "Not as a foreground service", e);
            context.startService(intent);
        }
    }

    private static boolean wantsGuard(Context context) {
        return SosStore.get(context).hasUser()
                && (shakes(context) > 0 || presses(context) > 0 || VoiceSos.isOn(context));
    }

    /** How many shakes start an SOS. 0 if shaking is off. */
    public static int shakes(Context context) {
        return context.getSharedPreferences(SETTINGS, MODE_PRIVATE)
                .getInt(SETTING_SHAKES, ShakeSensor.isOnByDefault(context) ? DEFAULT_COUNT : 0);
    }

    /** How many presses of the power button start an SOS. 0 if they do not. */
    public static int presses(Context context) {
        return context.getSharedPreferences(SETTINGS, MODE_PRIVATE).getInt(SETTING_PRESSES, DEFAULT_COUNT);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        store = SosStore.get(this);
        engine = new SosEngine(this, new SosMessage(this));
        sms = new SmsGateway(this, this);
        sensors = new TriggerSensors(this, this);
        locationFeed = new LocationFeed(this, this::onFix);
        addressFinder = new AddressFinder(this, this::onAddress);
        wakeLock = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafetyApp::Sos");
        wakeLock.setReferenceCounted(false);

        SosEngine.Saved interrupted = store.activeSos(now());
        if (interrupted != null) {
            Log.w(TAG, "Resuming an SOS that was interrupted");
            useLastLocation();
            engine.resume(interrupted);
        }
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        showInForeground();
        String action = intent == null ? ACTION_REFRESH : String.valueOf(intent.getAction());
        switch (action) {
            case ACTION_TRIGGER:
                startSos(SosTrigger.valueOf(intent.getStringExtra(EXTRA_TRIGGER)));
                break;
            case ACTION_CANCEL:
                engine.cancel();
                break;
            case ACTION_SEND_NOW:
                engine.sendNow();
                break;
            case ACTION_STOP:
                engine.stop();
                break;
            case ACTION_STOP_SAFE:
                stopAndSaySafe();
                break;
            case ACTION_STOP_CALLS:
                engine.stopCalls();
                break;
            case ACTION_CALL:
                engine.resumeCalls();
                break;
            default:
                if (engine.phase() != Phase.IDLE) startLocating();
                if (engine.state().needsSmsPermission() && SmsGateway.isAllowed(this)) engine.retryNow();
        }
        applyGuard();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        sensors.apply(0, 0);
        locationFeed.stop();
        sms.close();
        handler.removeCallbacksAndMessages(null);
        wakeLock.release();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void startSos(SosTrigger trigger) {
        if (engine.phase() != Phase.IDLE) {
            // Not for a shake: that could cover the phone app in the middle of a call to the police.
            if (trigger == SosTrigger.BUTTON) openScreen();
            return;
        }
        Log.i(TAG, "SOS triggered: " + trigger);
        useLastLocation();
        engine.trigger(trigger, store.profile());
    }

    private void stopAndSaySafe() {
        if (engine.phase() != Phase.ACTIVE) return;
        List<Contact> reached = engine.reached();
        isSafe = true;
        engine.stop();
        isSafe = false;
        // Goes on by itself, even if this service ends now.
        if (!reached.isEmpty()) SmsBatch.send(this, reached, new SosMessage(this).safe(store.profile()), null);
    }

    /** Follows the settings, and shuts the service down when there is nothing left to do. */
    private void applyGuard() {
        boolean signedIn = store.hasUser();
        sensors.apply(signedIn ? shakes(this) : 0, signedIn ? presses(this) : 0);
        updateWakeLock();
        if (wantsGuard(this)) Watchdog.start(this);
        else Watchdog.stop(this);
        if (engine.phase() == Phase.IDLE && !wantsGuard(this)) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
    }

    // No time limit: shake detection would silently stop working once it ran out.
    @SuppressLint("WakelockTimeout")
    private void updateWakeLock() {
        if (engine.phase() != Phase.IDLE || sensors.needsProcessorAwake()) wakeLock.acquire();
        else wakeLock.release();
    }

    @Override
    public void onTriggered(SosTrigger trigger) {
        startSos(trigger);
    }

    @Override
    public void onNeedsChanged() {
        updateWakeLock();
    }

    // --- What the engine asks for ---

    @Override
    public long now() {
        return System.currentTimeMillis();
    }

    @Override
    public void schedule(Runnable task, long delayMs) {
        handler.postDelayed(task, delayMs);
    }

    @Override
    public void unschedule(Runnable task) {
        handler.removeCallbacks(task);
    }

    @Override
    public void sendSms(int token, String phone, String text) {
        sms.send(token, phone, text);
    }

    @Override
    public long smsWaitMs(String text) {
        return SmsGateway.waitMs(text);
    }

    @Override
    public boolean hasMobileService() {
        return sms.hasMobileService();
    }

    @Override
    public int batteryPercent() {
        return Battery.percent(this);
    }

    @Override
    public boolean wantsCalls() {
        return getSharedPreferences(SETTINGS, MODE_PRIVATE).getBoolean(SETTING_CALLS, true);
    }

    @Override
    public boolean canCall() {
        return PhoneCalls.isPossible(this) && PhoneCalls.isAllowed(this);
    }

    @Override
    public void placeCall(String phone) {
        PhoneCalls.start(this, phone);
    }

    @Override
    public boolean isInCall() {
        return PhoneCalls.isActive(this);
    }

    @Override
    public void openLiveLink(@Nullable SosLocation known, @Nullable String address) {
        try {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user == null) throw new IllegalStateException("Not signed in");
            String shareId = store.activeShareId(); // Set only when an interrupted SOS is resumed.
            if (shareId == null) {
                shareId = LiveLocationSession.newId();
                store.setActiveShareId(shareId);
            }
            livePage = new LiveLocationSession(this, shareId, user.getUid(), true, this);
            if (known != null) livePage.publish(known);
            livePage.setAddress(known, address);
            livePage.open();
        } catch (RuntimeException e) { // The live page is an extra. It must never stop an SOS.
            Log.e(TAG, "No live page for this SOS", e);
            handler.post(engine::onLiveLinkFailed);
        }
    }

    @Override
    public void onChanged(SosState state) {
        SosState before = shown;
        shown = state;
        STATE.setValue(state);
        store.setActiveSos(engine.save(), now());

        if (state.phase == Phase.IDLE) {
            onSosEnded();
            return;
        }
        if (before.phase == Phase.IDLE) {
            updateWakeLock();
            startLocating();
        }
        if (state.phase != before.phase) {
            showInForeground();
            if (before.phase == Phase.IDLE) openScreen();
        } else if (state.phase == Phase.ACTIVE && !activeText(state).equals(shownText)) {
            getSystemService(NotificationManager.class).notify(Notifications.SOS, sosNotification(state));
        }
        if (state.phase == Phase.COUNTDOWN && state.secondsLeft != before.secondsLeft) {
            vibrate();
            beep();
        }
    }

    private void onSosEnded() {
        handler.removeCallbacks(slowDownLocation);
        locationFeed.stop();
        if (livePage != null) livePage.close(isSafe);
        livePage = null;
        VideoRecordingService.stop(this);
        if (wantsGuard(this)) showInForeground();
        applyGuard();
    }

    // --- Results that go back to the engine ---

    @Override
    public void onSmsSent(int token) {
        engine.onSmsSent(token);
    }

    @Override
    public void onSmsDelivered(int token) {
        engine.onSmsDelivered(token);
    }

    @Override
    public void onSmsFailed(int token, boolean noPermission) {
        engine.onSmsFailed(token, noPermission);
    }

    @Override
    public void onLiveOpened(String url) {
        engine.onLiveLinkReady(url);
    }

    @Override
    public void onLivePublished() {
        engine.onLivePosition();
    }

    @Override
    public void onLiveFailed() {
        engine.onLiveLinkFailed();
    }

    private void onFix(SosLocation fix) {
        store.setLastLocation(fix);
        engine.onLocation(fix);
        if (livePage != null) livePage.publish(fix);
        if (engine.phase() != Phase.IDLE) addressFinder.find(fix);
    }

    private void onAddress(SosLocation place, @Nullable String address) {
        engine.onAddress(place, address);
        if (livePage != null) livePage.setAddress(place, address);
    }

    private void useLastLocation() {
        SosLocation last = store.lastLocation();
        if (last == null) return;
        engine.onLocation(last);
        addressFinder.find(last);
    }

    // --- Phone ---

    private void slowDownLocation() {
        locationFeed.start(SLOW_LOCATION_MS);
    }

    private void startLocating() {
        locationFeed.start(FAST_LOCATION_MS);
        handler.removeCallbacks(slowDownLocation);
        handler.postDelayed(slowDownLocation, FAST_LOCATION_PERIOD_MS);
    }

    /** Off unless the user wants it: a sound could give them away. */
    private void beep() {
        if (!getSharedPreferences(SETTINGS, MODE_PRIVATE).getBoolean("sound", false)) return;
        try {
            ToneGenerator tone = new ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME);
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 150);
            handler.postDelayed(tone::release, 400);
        } catch (RuntimeException e) { // Thrown when the phone has no free audio channel.
            Log.w(TAG, "No beep", e);
        }
    }

    private void vibrate() {
        if (!getSharedPreferences(SETTINGS, MODE_PRIVATE).getBoolean("vibration", true)) return;
        Vibrator vibrator = getSystemService(Vibrator.class);
        if (vibrator == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE),
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        } else {
            vibrator.vibrate(100);
        }
    }

    /** Works if we are visible or may display over other apps. Otherwise the notification does it. */
    private void openScreen() {
        try {
            startActivity(new Intent(this, SosActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            Log.w(TAG, "SOS screen not opened directly", e);
        }
    }

    private void showInForeground() {
        SosState state = engine.state();
        boolean isSos = state.phase != Phase.IDLE;
        int id = isSos ? Notifications.SOS : Notifications.GUARD;
        Notification notification = isSos ? sosNotification(state) : guardNotification();
        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                ? ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE : 0;
        if (isSos && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && LocationFeed.isAllowed(this)) {
            try {
                ServiceCompat.startForeground(this, id, notification,
                        type | ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
                return;
            } catch (RuntimeException e) {
                // Android 14+ without "Allow all the time". The SOS screen calls refresh() once it
                // is visible, and then this succeeds.
                Log.w(TAG, "Location not available in the background yet", e);
            }
        }
        try {
            ServiceCompat.startForeground(this, id, notification, type);
        } catch (RuntimeException e) {
            Log.e(TAG, "Continuing without a foreground service", e);
        }
    }

    // --- Notifications ---

    private Notification guardNotification() {
        int shakes = shakes(this);
        int presses = presses(this);
        String text;
        Intent screen = new Intent(this, MainActivity.class);
        if (!SmsGateway.isAllowed(this)) {
            text = text(R.string.guard_no_sms);
            screen = Screen.SETUP.intent(this);
        } else if (store.contacts().isEmpty()) {
            text = text(R.string.guard_no_contacts);
        } else if (shakes > 0 && presses > 0) {
            text = text(R.string.guard_both, shakes, presses);
        } else if (shakes > 0) {
            text = text(R.string.guard_shake, shakes);
        } else if (presses > 0) {
            text = text(R.string.guard_power, presses);
        } else {
            text = text(R.string.guard_voice);
        }
        return new NotificationCompat.Builder(this, Notifications.CHANNEL_GUARD)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(this, R.color.primary_brand))
                .setContentTitle(text(R.string.guard_title))
                .setContentText(text)
                .setContentIntent(PendingIntent.getActivity(this, 0, screen,
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .build();
    }

    private Notification sosNotification(SosState state) {
        PendingIntent screen = PendingIntent.getActivity(this, 1,
                new Intent(this, SosActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, Notifications.CHANNEL_SOS)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(this, R.color.sos))
                .setContentIntent(screen)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                // Android 12+ may otherwise hold it back for 10 seconds, and the SOS screen with it.
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setOnlyAlertOnce(true)
                .setOngoing(true);
        if (state.phase == Phase.COUNTDOWN) {
            return builder.setContentTitle(text(R.string.sos_sending_title))
                    .setContentText(text(R.string.sos_countdown_hint))
                    .setWhen(now() + state.secondsLeft * 1000L)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setFullScreenIntent(screen, true)
                    .addAction(R.drawable.icon_close, text(R.string.cancel), action(ACTION_CANCEL))
                    .addAction(R.drawable.icon_send, text(R.string.sos_send_now), action(ACTION_SEND_NOW))
                    .build();
        }
        shownText = activeText(state);
        return builder.setContentTitle(text(R.string.sos_active_title))
                .setContentText(shownText)
                .build();
    }

    private String activeText(SosState state) {
        if (state.people.isEmpty()) return text(R.string.sos_no_contacts, EmergencyNumbers.here(this).main);
        if (state.needsSmsPermission()) return text(R.string.sos_needs_sms_permission);
        return text(R.string.sos_alerted_count, state.alertedCount(), state.people.size());
    }

    /** Before Android 13, only screens follow the language chosen in the app by themselves. */
    private String text(int id, Object... values) {
        return AppLanguage.context(this).getString(id, values);
    }

    private PendingIntent action(String action) {
        return PendingIntent.getService(this, 0, new Intent(action).setClass(this, SosService.class),
                PendingIntent.FLAG_IMMUTABLE);
    }
}
