package com.example.safetyapp.sos;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.safetyapp.MainActivity;
import com.example.safetyapp.R;
import com.example.safetyapp.helper.AppLanguage;
import com.example.safetyapp.voice.VoiceSos;

/**
 * Notices when the phone has stopped the protection, which some phones do to save battery. An alarm
 * starts it again. Where Android does not allow that, the user is told, and Home explains what helps.
 */
public final class Watchdog extends BroadcastReceiver {

    private static final String TAG = "Watchdog";
    /** When the protection was last known to be running. Missing if it is not meant to. */
    private static final String SEEN = "guard_seen";
    private static final String WAS_STOPPED = "guard_was_stopped";
    private static final long INTERVAL_MS = AlarmManager.INTERVAL_FIFTEEN_MINUTES;
    /** Shorter gaps mean nothing: Android itself may stop an app and start it again. */
    private static final long GAP_MS = 3 * INTERVAL_MS;
    /** After a restart of the phone, it can take this long until apps are started. */
    private static final long BOOT_MS = 5 * 60_000;

    /** The protection is running. The alarm does not wake the phone, so it costs no battery. */
    static void start(Context context) {
        notes(context).edit().putLong(SEEN, System.currentTimeMillis()).apply();
        context.getSystemService(AlarmManager.class).setInexactRepeating(AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + INTERVAL_MS, INTERVAL_MS, alarm(context));
        NotificationManagerCompat.from(context).cancel(Notifications.GUARD_STOPPED);
    }

    /** The protection has been switched off on purpose. */
    static void stop(Context context) {
        notes(context).edit().remove(SEEN).remove(WAS_STOPPED).apply();
        context.getSystemService(AlarmManager.class).cancel(alarm(context));
    }

    /** Call when the user opens the app, before the protection is started again. */
    public static void look(Context context) {
        long seen = notes(context).getLong(SEEN, 0);
        boolean isGap = System.currentTimeMillis() - seen > GAP_MS && SystemClock.elapsedRealtime() > BOOT_MS;
        if (seen != 0 && isGap && !SosService.isRunning()) {
            notes(context).edit().putBoolean(WAS_STOPPED, true).apply();
        }
    }

    /** Whether the user should be told about a gap in the protection. */
    public static boolean hasBadNews(Context context) {
        return notes(context).getBoolean(WAS_STOPPED, false);
    }

    public static void onNewsRead(Context context) {
        notes(context).edit().remove(WAS_STOPPED).apply();
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        VoiceSos.look(context);
        if (SosService.isRunning()) {
            notes(context).edit().putLong(SEEN, System.currentTimeMillis()).apply();
            return;
        }
        try {
            SosService.refresh(context);
        } catch (IllegalStateException e) { // Android 12+, unless the app may use the battery freely.
            Log.w(TAG, "The protection has stopped and cannot be started from here", e);
            askToOpenApp(context);
        }
    }

    private static void askToOpenApp(Context context) {
        Context texts = AppLanguage.context(context);
        try {
            NotificationManagerCompat.from(context).notify(Notifications.GUARD_STOPPED,
                    new NotificationCompat.Builder(context, Notifications.CHANNEL_PROBLEMS)
                            .setSmallIcon(R.drawable.ic_notification)
                            .setContentTitle(texts.getString(R.string.guard_stopped_title))
                            .setContentText(texts.getString(R.string.guard_stopped_text))
                            .setContentIntent(PendingIntent.getActivity(context, 0,
                                    new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                            .setOnlyAlertOnce(true)
                            .setAutoCancel(true)
                            .build());
        } catch (SecurityException e) {
            Log.w(TAG, "Notifications are not allowed", e);
        }
    }

    private static PendingIntent alarm(Context context) {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, Watchdog.class), PendingIntent.FLAG_IMMUTABLE);
    }

    private static SharedPreferences notes(Context context) {
        return context.getSharedPreferences(SosService.THIS_PHONE, Context.MODE_PRIVATE);
    }
}
