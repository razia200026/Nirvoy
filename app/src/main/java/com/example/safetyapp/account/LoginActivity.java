package com.example.safetyapp.account;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;

import com.example.safetyapp.R;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;

/** For people who already have an account. */
public class LoginActivity extends AccountActivity {

    private TextInputLayout email;
    private TextInputLayout password;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUp(R.layout.activity_login, R.id.btn_log_in, R.id.btn_google);
        email = findViewById(R.id.field_email);
        password = findViewById(R.id.field_password);
        findViewById(R.id.btn_log_in).setOnClickListener(v -> logIn());
        findViewById(R.id.btn_google).setOnClickListener(v -> chooseGoogleAccount());
        findViewById(R.id.btn_forgot).setOnClickListener(v -> startActivity(new Intent(this, ResetPasswordActivity.class)));
        findViewById(R.id.btn_sign_up).setOnClickListener(v -> {
            startActivity(new Intent(this, SignupActivity.class));
            finish(); // The two screens lead to each other, and Back should lead out of both.
        });
    }

    private void logIn() {
        String address = textOf(email).trim();
        String secret = textOf(password);
        boolean isComplete = check(email, !address.isEmpty(), R.string.needs_email)
                & check(password, !secret.isEmpty(), R.string.needs_password);
        if (!isComplete) return;

        showBusy(true);
        FirebaseAuth.getInstance().signInWithEmailAndPassword(address, secret)
                .addOnSuccessListener(this, result -> openHome())
                .addOnFailureListener(this, e -> showFailure(e, R.string.login_failed));
    }
}
