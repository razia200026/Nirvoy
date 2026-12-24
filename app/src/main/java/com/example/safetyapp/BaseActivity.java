package com.example.safetyapp;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;

import com.example.safetyapp.account.WelcomeActivity;
import com.example.safetyapp.sos.SosSync;
import com.google.firebase.auth.FirebaseAuth;

/** A screen for signed-in users. While one is visible, the phone's copy of the SOS data is kept current. */
public abstract class BaseActivity extends LanguageActivity {

    protected FirebaseAuth mAuth;
    private SosSync sosSync;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        mAuth = FirebaseAuth.getInstance();
        sosSync = new SosSync(this);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (mAuth.getCurrentUser() == null) {
            openWelcome();
        } else {
            sosSync.start(mAuth.getCurrentUser());
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        sosSync.stop();
    }

    protected void openWelcome() {
        startActivity(new Intent(this, WelcomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
