package com.example.safetyapp.voice;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.PowerManager;
import android.os.RemoteException;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.AppLanguage;
import com.example.safetyapp.sos.Notifications;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosTrigger;

/**
 * Listens for calls for help, also with the screen off, and starts the SOS. It has a process of its own: the
 * engine needs a lot of memory, and if it ever crashes, shaking and the power button go on working.
 */
public final class VoiceService extends Service implements CallListener.Listener {

    /** Bind with it to get the microphone. */
    static final String ACTION_REST = "rest";
    /** Bind with it to try Voice SOS out. Calls are then only reported, see {@link VoiceTrial}. */
    static final String ACTION_TRIAL = "trial";
    static final int NEWS_STATE = 1;
    static final int NEWS_CALL = 2;

    private static final String TAG = "VoiceService";
    private static final String EXTRA_LANGUAGE = "language";
    private static final String EXTRA_IS_NEW = "is_new";

    /** The only file for this process: two processes would overwrite each other's changes. */
    private static final String NOTES = "voice_process";
    /** How many times in a row the engine did not even start, most likely because it crashed. */
    private static final String FAILED_STARTS = "failed_starts";
    private static final int MAX_FAILED_STARTS = 3;
    /**
     * Long enough to start, and to get a lost microphone back. Android itself keeps the phone awake while the
     * microphone is recording, and Google Play warns about apps that also do it on their own all day.
     */
    private static final int AWAKE_MS = 60_000;

    /** Opens the listener. */
    interface Listeners {
        CallListener open(Context context, CallLanguage language, CallListener.Listener listener);
    }

    @VisibleForTesting
    static Listeners listeners = CallListener::new;

    private final Messenger door = new Messenger(new Handler(Looper.getMainLooper(), this::onVisitor));
    private PowerManager.WakeLock wakeLock;
    private CallListener listener;
    private CallLanguage language;
    private CallRule rule;
    private VoiceState state = VoiceState.STARTING;
    /** Is told everything while the user is trying Voice SOS out. */
    @Nullable private Messenger visitor;
    private boolean isResting;
    private int lastStartId;

    /** @param isNew whether the user has just turned it on, so that earlier crashes no longer count */
    static Intent listen(Context context, CallLanguage language, boolean isNew) {
        return new Intent(context, VoiceService.class)
                .putExtra(EXTRA_LANGUAGE, language.name()).putExtra(EXTRA_IS_NEW, isNew);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        wakeLock = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafetyApp::Voice");
        wakeLock.setReferenceCounted(false);
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        lastStartId = startId;
        try {
            ServiceCompat.startForeground(this, Notifications.VOICE, notification(),
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.R ? 0 : ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } catch (RuntimeException e) { // Restarted by Android in the background, where there is no microphone.
            Log.w(TAG, "Not allowed to listen", e);
            VoiceSos.askToOpen(this);
            stopSelf();
            return START_NOT_STICKY;
        }
        // Without an intent, Android has restarted this process, so the setting is read afresh.
        CallLanguage wanted = intent == null ? VoiceSos.language(this)
                : CallLanguage.valueOf(intent.getStringExtra(EXTRA_LANGUAGE));
        if (intent != null && intent.getBooleanExtra(EXTRA_IS_NEW, false)) notes().edit().clear().apply();
        // A new start from a visible screen can bring the microphone back.
        if (listener == null || wanted != language || state == VoiceState.DEAF) {
            language = wanted;
            listen();
        }
        return START_STICKY;
    }

    @SuppressLint("ApplySharedPref") // The attempt has to be noted before the engine starts, because that could crash.
    private void listen() {
        close();
        if (isResting) return;
        int failed = notes().getInt(FAILED_STARTS, 0);
        if (failed == MAX_FAILED_STARTS) {
            onState(VoiceState.BROKEN);
            return;
        }
        notes().edit().putInt(FAILED_STARTS, failed + 1).commit();
        wakeLock.acquire(AWAKE_MS);
        rule = new CallRule();
        listener = listeners.open(this, language, this);
    }

    private void close() {
        if (listener != null) listener.close();
        listener = null;
    }

    @Override
    public void onState(VoiceState news) {
        state = news;
        if (news == VoiceState.DEAF) wakeLock.acquire(AWAKE_MS);
        if (news != VoiceState.STARTING && news != VoiceState.BROKEN) notes().edit().clear().apply();
        tell(NEWS_STATE, news.ordinal());
        if (news == VoiceState.BROKEN) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH); // The text stays.
            stopSelf(lastStartId); // Unless the user has already tried again.
        }
        getSystemService(NotificationManager.class).notify(Notifications.VOICE, notification());
    }

    @Override
    public void onCall(long soundMs) {
        if (rule.isPaused(soundMs)) return;
        boolean isAlarm = rule.isAlarm(soundMs);
        Log.i(TAG, "A call for help" + (isAlarm ? ", the second one" : ""));
        if (visitor != null) {
            if (isAlarm) rule.startAgain();
            tell(NEWS_CALL, isAlarm ? 1 : 0);
        } else if (isAlarm) {
            SosService.trigger(this, SosTrigger.VOICE);
        }
    }

    private void tell(int what, int value) {
        if (visitor == null) return;
        try {
            visitor.send(Message.obtain(null, what, value, 0));
        } catch (RemoteException e) {
            Log.w(TAG, "The screen is gone", e);
            visitor = null;
        }
    }

    /** The screen has said who it is. */
    private boolean onVisitor(Message message) {
        visitor = message.replyTo;
        rule = new CallRule();
        tell(NEWS_STATE, state.ordinal());
        return true;
    }

    @Override
    public IBinder onBind(Intent intent) {
        if (ACTION_REST.equals(intent.getAction())) rest(true);
        return door.getBinder();
    }

    @Override
    public void onRebind(Intent intent) {
        onBind(intent);
    }

    /** Also called when the other side has crashed, so it never stays silent by mistake. */
    @Override
    public boolean onUnbind(Intent intent) {
        if (ACTION_REST.equals(intent.getAction())) rest(false);
        else visitor = null;
        return true;
    }

    private void rest(boolean isOn) {
        if (isOn == isResting) return;
        isResting = isOn;
        if (isOn) {
            close();
            onState(VoiceState.DEAF);
        } else if (language != null) {
            listen();
        }
    }

    @Override
    public void onDestroy() {
        close();
        wakeLock.release();
        super.onDestroy();
    }

    private SharedPreferences notes() {
        return getSharedPreferences(NOTES, MODE_PRIVATE);
    }

    private Notification notification() {
        Context texts = AppLanguage.context(this);
        return new NotificationCompat.Builder(this, Notifications.CHANNEL_GUARD)
                .setSmallIcon(R.drawable.icon_mic)
                .setContentTitle(texts.getString(R.string.title_voice))
                .setContentText(texts.getString(state.title))
                .setContentIntent(VoiceSos.open(this))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(state != VoiceState.BROKEN)
                .setOnlyAlertOnce(true)
                .build();
    }
}
