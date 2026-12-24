package com.example.safetyapp.account;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.ui.Screen;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;

/** Creates an account. A guest keeps everything that is already on the phone. */
public class SignupActivity extends AccountActivity {

    private static final int MIN_PASSWORD_LENGTH = 6; // Firebase refuses shorter ones.

    private TextInputLayout name;
    private TextInputLayout mobile;
    private TextInputLayout email;
    private TextInputLayout password;
    private boolean isGuest;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUp(R.layout.activity_signup, R.id.btn_sign_up, R.id.btn_google);
        name = findViewById(R.id.field_name);
        mobile = findViewById(R.id.field_mobile);
        email = findViewById(R.id.field_email);
        password = findViewById(R.id.field_password);
        isGuest = Account.isGuest();
        if (isGuest) { // The set-up has already asked for both.
            name.setVisibility(View.GONE);
            mobile.setVisibility(View.GONE);
            findViewById(R.id.tv_signup_guest).setVisibility(View.VISIBLE);
        }
        findViewById(R.id.btn_sign_up).setOnClickListener(v -> signUp());
        findViewById(R.id.btn_google).setOnClickListener(v -> chooseGoogleAccount());
        findViewById(R.id.btn_log_in).setOnClickListener(v -> logInInstead());
    }

    private void signUp() {
        String typedMobile = textOf(mobile).trim();
        String number = typedMobile.isEmpty() ? "" : PhoneNumbers.normalize(this, typedMobile);
        String address = textOf(email).trim();
        String secret = textOf(password);
        boolean isComplete = check(name, isGuest || !textOf(name).trim().isEmpty(), R.string.signup_needs_name)
                & check(mobile, number != null, R.string.contact_bad_number)
                & check(email, !address.isEmpty(), R.string.needs_email)
                & check(password, secret.length() >= MIN_PASSWORD_LENGTH, R.string.signup_password_short);
        if (!isComplete) return;

        showBusy(true);
        Task<AuthResult> newAccount = isGuest ? Account.open(EmailAuthProvider.getCredential(address, secret))
                : FirebaseAuth.getInstance().createUserWithEmailAndPassword(address, secret);
        newAccount.addOnSuccessListener(this, result -> {
            UserProfile.save(this, result.getUser(), textOf(name), number);
            openHome();
        }).addOnFailureListener(this, this::onRefused);
    }

    @Override
    protected void onGoogleRefused(Exception e) {
        onRefused(e);
    }

    private void onRefused(Exception e) {
        showFailure(e, R.string.signup_failed);
        if (isGuest && AuthErrors.isTaken(e)) logInInstead();
    }

    @Override
    protected void openHome() {
        if (isGuest) Toast.makeText(this, R.string.signup_guest_done, Toast.LENGTH_LONG).show();
        super.openHome();
    }

    /** The contacts of a guest and those of an existing account cannot be mixed without asking. */
    private void logInInstead() {
        if (!isGuest) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.signup_other_title)
                .setMessage(R.string.signup_other_text)
                .setPositiveButton(R.string.title_delete, (dialog, which) -> Screen.DELETE_ACCOUNT.open(this))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
