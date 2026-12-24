package com.example.safetyapp;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.ui.Insets;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;

public class SignupActivity extends AppCompatActivity {

    private static final String TAG = "SignupActivity";
    private static final int MIN_PASSWORD_LENGTH = 6; // Firebase refuses shorter ones.

    private TextInputLayout name;
    private TextInputLayout mobile;
    private TextInputLayout email;
    private TextInputLayout password;
    private TextInputLayout repeat;
    private View progress;
    private View signUp;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);
        Insets.pad(findViewById(R.id.signup_root));
        name = findViewById(R.id.field_name);
        mobile = findViewById(R.id.field_mobile);
        email = findViewById(R.id.field_email);
        password = findViewById(R.id.field_password);
        repeat = findViewById(R.id.field_repeat);
        progress = findViewById(R.id.progress);
        signUp = findViewById(R.id.btn_sign_up);
        signUp.setOnClickListener(v -> signUp());
        findViewById(R.id.btn_log_in).setOnClickListener(v -> finish()); // Back to the login screen.
    }

    private void signUp() {
        String typedMobile = textOf(mobile).trim();
        String number = typedMobile.isEmpty() ? "" : PhoneNumbers.normalize(this, typedMobile);
        String secret = textOf(password);
        boolean isComplete = check(name, !textOf(name).trim().isEmpty(), R.string.signup_needs_name)
                & check(mobile, number != null, R.string.contact_bad_number)
                & check(email, !textOf(email).trim().isEmpty(), R.string.needs_email)
                & check(password, secret.length() >= MIN_PASSWORD_LENGTH, R.string.signup_password_short)
                & check(repeat, secret.equals(textOf(repeat)), R.string.signup_password_different);
        if (!isComplete) return;

        showBusy(true);
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(textOf(email).trim(), secret)
                .addOnSuccessListener(this, result -> {
                    UserProfile.create(result.getUser(), textOf(name), number);
                    // Also closes the login screen, so that Back does not lead to it.
                    startActivity(new Intent(this, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                })
                .addOnFailureListener(this, e -> {
                    Log.w(TAG, "Sign-up failed", e);
                    showBusy(false);
                    Toast.makeText(this, AuthErrors.textOf(this, e, R.string.signup_failed), Toast.LENGTH_LONG).show();
                });
    }

    private void showBusy(boolean isBusy) {
        progress.setVisibility(isBusy ? View.VISIBLE : View.GONE);
        signUp.setEnabled(!isBusy);
    }

    /** Shows or clears the message below the field. */
    private boolean check(TextInputLayout field, boolean isFine, int message) {
        field.setError(isFine ? null : getString(message));
        return isFine;
    }

    private static String textOf(TextInputLayout field) {
        return field.getEditText().getText().toString();
    }
}
