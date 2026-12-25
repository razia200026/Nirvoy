package com.example.safetyapp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.safetyapp.helper.AppLanguage;
import com.example.safetyapp.sos.LiveLocationSession;
import com.example.safetyapp.sos.LocationFeed;
import com.example.safetyapp.sos.Notifications;
import com.example.safetyapp.sos.SosLocation;
import com.example.safetyapp.ui.Screen;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/** Location sharing started by hand: runs until the user stops it, for at most an hour. */
public class LocationTrackingService extends Service implements LiveLocationSession.Listener {

    private static final String TAG = "LocationTracking";
    private static final String CHANNEL_ID = "LocationTrackingChannel";
    private static final String ACTION_STOP = "stop";
    private static final String EXTRA_SHARE_ID = "shareId";
    private static final long INTERVAL_MS = 5_000;
    private static final long MAX_DURATION_MS = 60 * 60_000;

    private static final MutableLiveData<String> LINK = new MutableLiveData<>();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private LocationFeed locationFeed;
    private LiveLocationSession livePage;
    private PowerManager.WakeLock wakeLock;
    private long endsAt;

    /** The link of the sharing that is going on, or null. */
    public static LiveData<String> link() {
        return LINK;
    }

    /** Call from a visible screen. Returns the link to send to contacts. */
    public static String start(Context context) {
        String shareId = LiveLocationSession.newId();
        context.startService(new Intent(context, LocationTrackingService.class)
                .putExtra(EXTRA_SHARE_ID, shareId));
        return LiveLocationSession.urlOf(shareId);
    }

    public static void stop(Context context) {
        context.stopService(new Intent(context, LocationTrackingService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        locationFeed = new LocationFeed(this, this::onFix);
        wakeLock = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafetyApp::LocationShare");
        wakeLock.setReferenceCounted(false);
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (intent == null || ACTION_STOP.equals(intent.getAction()) || user == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (livePage != null) livePage.close(false);
        try {
            ServiceCompat.startForeground(this, Notifications.LOCATION_SHARE, createNotification(),
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                            ? ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION : 0);
        } catch (RuntimeException e) { // Restarted in the background without "Allow all the time".
            Log.e(TAG, "Not allowed to share the location now", e);
            stopSelf();
            return START_NOT_STICKY;
        }
        String shareId = intent.getStringExtra(EXTRA_SHARE_ID);
        livePage = new LiveLocationSession(this, shareId, user.getUid(), false, this);
        livePage.open();
        locationFeed.start(INTERVAL_MS);
        wakeLock.acquire(MAX_DURATION_MS); // Otherwise a position could wait here until the phone wakes up.
        LINK.setValue(LiveLocationSession.urlOf(shareId));
        endsAt = SystemClock.elapsedRealtime() + MAX_DURATION_MS;
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(this::stopSelf, MAX_DURATION_MS);
        return START_REDELIVER_INTENT; // If Android kills us, carry on with the same link.
    }

    private void onFix(SosLocation fix) {
        if (SystemClock.elapsedRealtime() >= endsAt) stopSelf(); // Should the timer above be late
        else livePage.publish(fix);
    }

    @Override
    public void onLiveOpened(String url) {
    }

    @Override
    public void onLivePublished() {
    }

    @Override
    public void onLiveFailed() {
        stopSelf();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        locationFeed.stop();
        if (livePage != null) livePage.close(false);
        wakeLock.release();
        LINK.setValue(null);
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private Notification createNotification() {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                Screen.SHARE_LOCATION.intent(this), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 0,
                new Intent(this, LocationTrackingService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE);
        Context texts = AppLanguage.context(this);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(texts.getString(R.string.share_on))
                .setContentText(texts.getString(R.string.share_notification))
                .setSmallIcon(R.drawable.icon_share_location)
                .setContentIntent(open)
                .addAction(R.drawable.icon_stop, texts.getString(R.string.share_stop), stop)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        String name = AppLanguage.context(this).getString(R.string.share_channel);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_HIGH));
    }
}
