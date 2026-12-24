package com.example.safetyapp.account;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.example.safetyapp.LanguageActivity;
import com.example.safetyapp.MainActivity;
import com.example.safetyapp.R;
import com.example.safetyapp.helper.Share;
import com.example.safetyapp.ui.Insets;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;

/** The first screen. Nobody needs an account to be safe, so one tap is enough to start. */
public class WelcomeActivity extends LanguageActivity {

    private static final String TAG = "WelcomeActivity";

    private View start;
    private View logIn;
    private View progress;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_welcome);
        Insets.pad(findViewById(R.id.welcome_root));
        start = findViewById(R.id.btn_start);
        logIn = findViewById(R.id.btn_have_account);
        progress = findViewById(R.id.progress);
        start.setOnClickListener(v -> startAsGuest());
        logIn.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
        findViewById(R.id.btn_privacy).setOnClickListener(v -> Share.openPrivacyPolicy(this));
        setUpLanguageButton();
    }

    /** Offers the other language, in that language, for people who cannot read this one. */
    private void setUpLanguageButton() {
        boolean isBangla = getResources().getConfiguration().getLocales().get(0).getLanguage().equals("bn");
        MaterialButton button = findViewById(R.id.btn_language);
        button.setText(isBangla ? R.string.language_english : R.string.language_bangla);
        button.setOnClickListener(v -> AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(isBangla ? "en" : "bn")));
    }

    private void startAsGuest() {
        showBusy(true);
        FirebaseAuth.getInstance().signInAnonymously()
                .addOnSuccessListener(this, result -> {
                    startActivity(new Intent(this, MainActivity.class));
                    finish();
                })
                .addOnFailureListener(this, e -> {
                    Log.w(TAG, "No guest account", e);
                    showBusy(false);
                    if (e instanceof FirebaseNetworkException || e instanceof FirebaseTooManyRequestsException) {
                        Toast.makeText(this, AuthErrors.textOf(this, e, R.string.login_failed), Toast.LENGTH_LONG).show();
                    } else { // The server does not accept guests.
                        startActivity(new Intent(this, SignupActivity.class));
                    }
                });
    }

    private void showBusy(boolean isBusy) {
        progress.setVisibility(isBusy ? View.VISIBLE : View.INVISIBLE);
        start.setEnabled(!isBusy);
        logIn.setEnabled(!isBusy);
    }
}
