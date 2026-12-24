package com.example.safetyapp.sos;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;


import com.example.safetyapp.R;
import com.example.safetyapp.helper.AppLanguage;

/** Notification IDs and channels. Two services sharing an ID would overwrite each other's notification. */
public final class Notifications {

    public static final int GUARD = 1101;
    public static final int SOS = 1102;
    public static final int GUARD_STOPPED = 1103;
    public static final int VOICE = 1201;
    public static final int VOICE_PAUSED = 1202;
    public static final int LOCATION_SHARE = 1301;

    public static final String CHANNEL_GUARD = "sos_guard";
    public static final String CHANNEL_SOS = "sos_alert";
    public static final String CHANNEL_PROBLEMS = "problems";

    private Notifications() {
    }

    public static void createChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        Context texts = AppLanguage.context(context);

        manager.createNotificationChannel(new NotificationChannel(CHANNEL_GUARD,
                texts.getString(R.string.channel_guard), NotificationManager.IMPORTANCE_LOW));
        manager.createNotificationChannel(new NotificationChannel(CHANNEL_PROBLEMS,
                texts.getString(R.string.channel_problems), NotificationManager.IMPORTANCE_DEFAULT));

        // High importance is what lets the SOS screen open over the lock screen. No sound: it may
        // not be safe to draw attention.
        NotificationChannel sos = new NotificationChannel(CHANNEL_SOS,
                texts.getString(R.string.sos), NotificationManager.IMPORTANCE_HIGH);
        sos.setSound(null, null);
        sos.enableVibration(false);
        sos.setLockscreenVisibility(android.app.Notification.VISIBILITY_PUBLIC);
        manager.createNotificationChannel(sos);
    }
}
