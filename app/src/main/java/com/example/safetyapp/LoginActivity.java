package com.example.safetyapp;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.example.safetyapp.ui.Insets;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.CommonStatusCodes;
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AdditionalUserInfo;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "LoginActivity";

    private final ActivityResultLauncher<Intent> google = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), this::onGoogleAnswer);

    private TextInputLayout email;
    private TextInputLayout password;
    private View progress;
    private View logIn;
    private View logInWithGoogle;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            openHome();
            return;
        }
        setContentView(R.layout.activity_login);
        Insets.pad(findViewById(R.id.login_root));
        email = findViewById(R.id.field_email);
        password = findViewById(R.id.field_password);
        progress = findViewById(R.id.progress);
        logIn = findViewById(R.id.btn_log_in);
        logInWithGoogle = findViewById(R.id.btn_google);
        logIn.setOnClickListener(v -> logIn());
        logInWithGoogle.setOnClickListener(v -> logInWithGoogle());
        findViewById(R.id.btn_sign_up).setOnClickListener(v -> startActivity(new Intent(this, SignupActivity.class)));
        findViewById(R.id.btn_forgot).setOnClickListener(v -> startActivity(new Intent(this, ResetPasswordActivity.class)));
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

    private void logIn() {
        String address = email.getEditText().getText().toString().trim();
        String secret = password.getEditText().getText().toString();
        email.setError(address.isEmpty() ? getString(R.string.needs_email) : null);
        password.setError(secret.isEmpty() ? getString(R.string.needs_password) : null);
        if (address.isEmpty() || secret.isEmpty()) return;

        showBusy(true);
        FirebaseAuth.getInstance().signInWithEmailAndPassword(address, secret)
                .addOnSuccessListener(this, result -> openHome())
                .addOnFailureListener(this, e -> {
                    if (AuthErrors.isWrongPassword(e)) {
                        showBusy(false);
                        password.setError(getString(R.string.auth_wrong));
                    } else {
                        showFailure(e);
                    }
                });
    }

    private void logInWithGoogle() {
        GoogleSignInOptions options = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        google.launch(GoogleSignIn.getClient(this, options).getSignInIntent());
    }

    private void onGoogleAnswer(ActivityResult answer) {
        try {
            String token = GoogleSignIn.getSignedInAccountFromIntent(answer.getData())
                    .getResult(ApiException.class).getIdToken();
            showBusy(true);
            FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .addOnSuccessListener(this, this::onGoogleLogIn)
                    .addOnFailureListener(this, this::showFailure);
        } catch (ApiException e) {
            boolean isCancelled = e.getStatusCode() == GoogleSignInStatusCodes.SIGN_IN_CANCELLED
                    || e.getStatusCode() == CommonStatusCodes.CANCELED;
            if (!isCancelled) showFailure(e);
        }
    }

    private void onGoogleLogIn(AuthResult result) {
        FirebaseUser user = result.getUser();
        AdditionalUserInfo info = result.getAdditionalUserInfo();
        if (user != null && info != null && info.isNewUser()) {
            UserProfile.create(user, user.getDisplayName(), null);
        }
        openHome();
    }

    private void showFailure(Exception e) {
        Log.w(TAG, "Login failed", e);
        showBusy(false);
        Toast.makeText(this, AuthErrors.textOf(this, e, R.string.login_failed), Toast.LENGTH_LONG).show();
    }

    private void showBusy(boolean isBusy) {
        progress.setVisibility(isBusy ? View.VISIBLE : View.GONE);
        logIn.setEnabled(!isBusy);
        logInWithGoogle.setEnabled(!isBusy);
    }

    private void openHome() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
