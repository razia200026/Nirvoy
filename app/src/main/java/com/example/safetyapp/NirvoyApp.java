package com.example.safetyapp;

import android.app.Application;

import com.example.safetyapp.sos.Notifications;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosStore;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.FirebaseDatabase;

public class NirvoyApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Keeps changes made without internet, such as a new contact, until they reach the server.
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
        Notifications.createChannels(this);
        // The voice recording and voice print of a feature that was removed.
        deleteFile("enrolled_voice.wav");
        deleteFile("user_embedding.dat");
        FirebaseAuth.getInstance().addAuthStateListener(auth -> {
            if (auth.getCurrentUser() == null) {
                SosStore.get(this).clear();
                SosService.refresh(this);
                LocationTrackingService.stop(this);
            }
        });
    }
}
