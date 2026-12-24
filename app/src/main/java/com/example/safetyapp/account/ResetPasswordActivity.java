package com.example.safetyapp.account;

import android.os.Bundle;

import androidx.annotation.Nullable;

import com.example.safetyapp.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;

public class ResetPasswordActivity extends AccountActivity {

    private TextInputLayout email;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUp(R.layout.activity_reset_password, R.id.btn_send_link);
        email = findViewById(R.id.field_email);
        findViewById(R.id.btn_send_link).setOnClickListener(v -> sendLink());
    }

    private void sendLink() {
        String address = textOf(email).trim();
        if (!check(email, !address.isEmpty(), R.string.needs_email)) return;

        showBusy(true);
        FirebaseAuth.getInstance().sendPasswordResetEmail(address)
                .addOnSuccessListener(this, done -> {
                    showBusy(false);
                    new MaterialAlertDialogBuilder(this)
                            .setMessage(getString(R.string.reset_sent, address))
                            .setPositiveButton(R.string.ok, null)
                            .setOnDismissListener(dialog -> finish())
                            .show();
                })
                .addOnFailureListener(this, e -> showFailure(e, R.string.reset_failed));
    }
}
