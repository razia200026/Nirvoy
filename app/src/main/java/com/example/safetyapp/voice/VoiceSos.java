package com.example.safetyapp.voice;

import android.Manifest;
import android.app.ActivityManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.AppLanguage;
import com.example.safetyapp.sos.Notifications;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.ui.Screen;

/** Voice SOS as the rest of the app sees it: on or off, and in which language. {@link VoiceService} does the work. */
public final class VoiceSos {

    private static final String TAG = "VoiceSos";
    /** Up to version 3.0.0 it was "voice_detection". Who had that on has not agreed to loading a voice file. */
    private static final String SETTING_ON = "voice_sos";
    private static final String SETTING_LANGUAGE = "voice_language";
    /** The user knows that it has stopped. Once is enough. */
    private static final String TOLD = "voice_told";

    private VoiceSos() {
    }

    /** The engine only comes for the processors of phones. */
    public static boolean isPossible() {
        String processor = Build.SUPPORTED_ABIS[0];
        return processor.equals("arm64-v8a") || processor.equals("armeabi-v7a");
    }

    public static boolean isOn(Context context) {
        return settings(context).getBoolean(SETTING_ON, false);
    }

    /** Whether everything is there, so that it can listen. */
    public static boolean isReady(Context context) {
        return isMicrophoneAllowed(context) && VoiceFiles.isReady(context, language(context));
    }

    public static boolean isMicrophoneAllowed(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static CallLanguage language(Context context) {
        String name = settings(context).getString(SETTING_LANGUAGE, null);
        return name == null ? CallLanguage.ofApp(context) : CallLanguage.valueOf(name);
    }

    /** For when it is turned on. */
    public static void setLanguage(Context context, CallLanguage language) {
        settings(context).edit().putString(SETTING_LANGUAGE, language.name()).apply();
    }

    /** Whether the voice file of this language is already on the phone. */
    public static boolean hasFile(Context context, CallLanguage language) {
        return VoiceFiles.isReady(context, language);
    }

    /** Call from a visible screen, like {@link #start}. */
    public static void turnOn(Context context, CallLanguage language) {
        settings(context).edit().putBoolean(SETTING_ON, true).putString(SETTING_LANGUAGE, language.name()).apply();
        SosService.refresh(context); // It has to be running to start an SOS from the background.
        VoiceLoad.cancel(); // It could be the one for another language.
        start(context, true);
    }

    public static void turnOff(Context context) {
        settings(context).edit().putBoolean(SETTING_ON, false).apply();
        VoiceLoad.cancel();
        context.stopService(new Intent(context, VoiceService.class));
        NotificationManagerCompat.from(context).cancel(Notifications.VOICE); // It stays if the engine is broken.
        NotificationManagerCompat.from(context).cancel(Notifications.VOICE_PAUSED);
        SosService.refresh(context);
    }

    /** Call from a visible screen: Android gives no microphone to a service started in the background. */
    public static void start(Context context) {
        if (isOn(context)) start(context, false);
    }

    private static void start(Context context, boolean isNew) {
        if (!isMicrophoneAllowed(context) || !isPossible()) return;
        CallLanguage language = language(context);
        if (!VoiceFiles.isReady(context, language)) {
            VoiceLoad.start(context, language);
            return;
        }
        ContextCompat.startForegroundService(context, VoiceService.listen(context, language, isNew));
        settings(context).edit().remove(TOLD).apply();
        NotificationManagerCompat.from(context).cancel(Notifications.VOICE_PAUSED);
    }

    /** After a restart of the phone or an update of the app. */
    public static void onPhoneStarted(Context context) {
        if (!isOn(context)) return;
        // Since Android 11, a service started here cannot hear anything.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) start(context);
        else askToOpen(context);
    }

    /** Tells the user, once, if it should be listening but is not. */
    public static void look(Context context) {
        if (!isOn(context) || isRunning(context) || settings(context).getBoolean(TOLD, false)) return;
        VoiceLoad load = VoiceLoad.current().getValue();
        if (load != null && load.problem == 0) return;
        Log.w(TAG, "The phone has stopped the voice service");
        settings(context).edit().putBoolean(TOLD, true).apply();
        askToOpen(context);
    }

    /** As long as the connection exists, the microphone is free for others. */
    public static void lendMicrophone(Context context, ServiceConnection connection) {
        context.bindService(new Intent(context, VoiceService.class).setAction(VoiceService.ACTION_REST), connection, 0);
    }

    /** Only the user can bring the microphone back, by opening a screen of the app. */
    static void askToOpen(Context context) {
        Context texts = AppLanguage.context(context);
        try {
            NotificationManagerCompat.from(context).notify(Notifications.VOICE_PAUSED,
                    new NotificationCompat.Builder(context, Notifications.CHANNEL_PROBLEMS)
                            .setSmallIcon(R.drawable.icon_mic)
                            .setContentTitle(texts.getString(R.string.voice_paused_title))
                            .setContentText(texts.getString(R.string.voice_paused_text))
                            .setContentIntent(open(context))
                            .setOnlyAlertOnce(true)
                            .setAutoCancel(true)
                            .build());
        } catch (SecurityException e) {
            Log.w(TAG, "Notifications are not allowed", e);
        }
    }

    static PendingIntent open(Context context) {
        return PendingIntent.getActivity(context, 0, Screen.VOICE.intent(context),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @SuppressWarnings("deprecation") // It still tells about the app's own services, in all of its processes.
    private static boolean isRunning(Context context) {
        String name = VoiceService.class.getName();
        for (ActivityManager.RunningServiceInfo service
                : context.getSystemService(ActivityManager.class).getRunningServices(Integer.MAX_VALUE)) {
            if (service.service.getClassName().equals(name)) return true;
        }
        return false;
    }

    /** Only for the main process: two processes would overwrite each other's changes. */
    private static SharedPreferences settings(Context context) {
        return context.getSharedPreferences(SosService.THIS_PHONE, Context.MODE_PRIVATE); // It is allowed here, and only here.
    }
}
