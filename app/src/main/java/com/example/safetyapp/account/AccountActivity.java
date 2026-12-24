package com.example.safetyapp.account;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;

import com.example.safetyapp.LanguageActivity;
import com.example.safetyapp.MainActivity;
import com.example.safetyapp.R;
import com.example.safetyapp.ui.Insets;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.AuthResult;

/** What the screens for logging in and signing up have in common. */
abstract class AccountActivity extends LanguageActivity {

    private int[] buttons;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
    }

    /** @param asking the buttons that ask the server. They rest until it has answered. */
    protected void setUp(int layout, int... asking) {
        buttons = asking;
        setContentView(layout);
        Insets.pad(findViewById(R.id.account_root));
        ((MaterialToolbar) findViewById(R.id.toolbar)).setNavigationOnClickListener(v -> finish());
    }

    protected void showBusy(boolean isBusy) {
        findViewById(R.id.progress).setVisibility(isBusy ? View.VISIBLE : View.INVISIBLE);
        for (int button : buttons) findViewById(button).setEnabled(!isBusy);
    }

    protected void showFailure(Exception e, int text) {
        Log.w(getClass().getSimpleName(), "Refused", e);
        showBusy(false);
        Toast.makeText(this, AuthErrors.textOf(this, e, text), Toast.LENGTH_LONG).show();
    }

    protected void chooseGoogleAccount() {
        GoogleLogin.choose(this, this::openWithGoogle, this::onGoogleRefused);
    }

    private void openWithGoogle(AuthCredential account) {
        showBusy(true);
        Account.open(account).addOnSuccessListener(this, this::onGoogleLogin)
                .addOnFailureListener(this, this::onGoogleRefused);
    }

    protected void onGoogleRefused(Exception e) {
        showFailure(e, R.string.login_failed);
    }

    private void onGoogleLogin(AuthResult result) {
        boolean isNew = result.getAdditionalUserInfo() != null && result.getAdditionalUserInfo().isNewUser();
        if (isNew) UserProfile.save(this, result.getUser(), result.getUser().getDisplayName(), null);
        openHome();
    }

    /** Also closes the screens before this one, so that Back does not lead to them. */
    protected void openHome() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    /** Shows or clears the message below the field. */
    protected boolean check(TextInputLayout field, boolean isFine, int message) {
        field.setError(isFine ? null : getString(message));
        return isFine;
    }

    protected static String textOf(TextInputLayout field) {
        return field.getEditText().getText().toString();
    }
}
