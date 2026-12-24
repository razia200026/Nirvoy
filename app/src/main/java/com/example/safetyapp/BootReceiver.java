package com.example.safetyapp;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.safetyapp.helper.AppLanguage;
import com.example.safetyapp.sos.Notifications;
import com.example.safetyapp.sos.SosService;

/** Turns protection back on after a restart of the phone or an update of the app. */
public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;

        SosService.refresh(context);

        if (!VoiceDetectionService.isOn(context)) return;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            ContextCompat.startForegroundService(context, new Intent(context, VoiceDetectionService.class));
        } else {
            // Since Android 11 a service started here cannot hear anything. Only the user can
            // bring the microphone back, by opening the app.
            showVoicePaused(context);
        }
    }

    private void showVoicePaused(Context context) {
        Context texts = AppLanguage.context(context);
        try {
            NotificationManagerCompat.from(context).notify(Notifications.VOICE_PAUSED,
                    new NotificationCompat.Builder(context, Notifications.CHANNEL_GUARD)
                            .setSmallIcon(R.drawable.icon_mic)
                            .setContentTitle(texts.getString(R.string.voice_paused_title))
                            .setContentText(texts.getString(R.string.voice_paused_text))
                            .setContentIntent(PendingIntent.getActivity(context, 0,
                                    new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                            .setAutoCancel(true)
                            .build());
        } catch (SecurityException e) {
            Log.w(TAG, "Notifications are not allowed", e);
        }
    }
}
