package com.example.safetyapp;

import android.app.Application;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

import com.example.safetyapp.sos.Notifications;
import com.example.safetyapp.sos.ShakeSensor;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosStore;
import com.example.safetyapp.voice.VoiceSos;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.FirebaseDatabase;

public class NirvoyApp extends Application {

    private static final String SETTING_NIGHT = "night_mode";

    @Override
    public void onCreate() {
        super.onCreate();
        Notifications.createChannels(this);
        if (FirebaseApp.getApps(this).isEmpty()) return; // In the process of VoiceService, which needs nothing else.
        AppCompatDelegate.setDefaultNightMode(nightMode(this));
        ShakeSensor.decide(this);
        // Keeps changes made without internet, such as a new contact, until they reach the server.
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
        FirebaseAuth.getInstance().addAuthStateListener(auth -> {
            if (auth.getCurrentUser() == null) forgetUser(this);
        });
    }

    /** Nothing may keep running for an account that is no longer signed in. */
    static void forgetUser(Context context) {
        SosStore.get(context).clear();
        context.getSharedPreferences(SosService.THIS_PHONE, MODE_PRIVATE)
                .edit().remove(MainActivity.ONBOARDING_SHOWN).apply();
        SosService.refresh(context);
        LocationTrackingService.stop(context);
        VoiceSos.turnOff(context);
    }

    /** One of the MODE_NIGHT values of AppCompatDelegate. */
    public static int nightMode(Context context) {
        return context.getSharedPreferences(SosService.SETTINGS, MODE_PRIVATE)
                .getInt(SETTING_NIGHT, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public static void setNightMode(Context context, int mode) {
        context.getSharedPreferences(SosService.SETTINGS, MODE_PRIVATE).edit().putInt(SETTING_NIGHT, mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }
}
