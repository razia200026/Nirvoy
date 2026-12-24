package com.example.safetyapp;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.safetyapp.ui.Insets;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;

public class ResetPasswordActivity extends AppCompatActivity {

    private static final String TAG = "ResetPasswordActivity";

    private TextInputLayout email;
    private View send;
    private View progress;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reset_password);
        Insets.pad(findViewById(R.id.reset_root));
        ((MaterialToolbar) findViewById(R.id.toolbar)).setNavigationOnClickListener(v -> finish());
        email = findViewById(R.id.field_email);
        send = findViewById(R.id.btn_send_link);
        progress = findViewById(R.id.progress);
        send.setOnClickListener(v -> sendLink());
    }

    private void sendLink() {
        String address = email.getEditText().getText().toString().trim();
        email.setError(address.isEmpty() ? getString(R.string.needs_email) : null);
        if (address.isEmpty()) return;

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
                .addOnFailureListener(this, e -> {
                    Log.w(TAG, "Reset link not sent", e);
                    showBusy(false);
                    Toast.makeText(this, AuthErrors.textOf(this, e, R.string.reset_failed), Toast.LENGTH_LONG).show();
                });
    }

    private void showBusy(boolean isBusy) {
        send.setEnabled(!isBusy);
        progress.setVisibility(isBusy ? View.VISIBLE : View.GONE);
    }
}
