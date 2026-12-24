package com.example.safetyapp.account;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosState;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseUser;

/** Removes the account and everything stored about the user. */
public class DeleteAccountFragment extends Fragment {

    private static final String TAG = "DeleteAccountFragment";

    private TextInputLayout password;
    private View delete;
    private View progress;

    public DeleteAccountFragment() {
        super(R.layout.fragment_delete_account);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        password = view.findViewById(R.id.field_password);
        delete = view.findViewById(R.id.btn_delete);
        progress = view.findViewById(R.id.progress);
        password.setVisibility(Account.hasPassword() ? View.VISIBLE : View.GONE);
        delete.setOnClickListener(v -> confirm());
    }

    private void confirm() {
        if (SosService.state().getValue().phase != SosState.Phase.IDLE) {
            show(getString(R.string.log_out_sos)); // Or else this would be a way around the PIN.
            return;
        }
        String secret = password.getEditText().getText().toString();
        boolean isMissing = Account.hasPassword() && secret.isEmpty();
        password.setError(isMissing ? getString(R.string.needs_password) : null);
        if (isMissing) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_question)
                .setMessage(R.string.delete_question_text)
                .setPositiveButton(R.string.contact_menu_delete, (dialog, which) -> prove(secret))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** The server only deletes an account shortly after a login, so the user logs in once more. */
    private void prove(String secret) {
        FirebaseUser user = Account.current();
        if (user == null) return;
        if (user.isAnonymous()) {
            delete(Tasks.forResult(null));
        } else if (Account.hasPassword()) {
            delete(user.reauthenticate(EmailAuthProvider.getCredential(user.getEmail(), secret)));
        } else {
            GoogleLogin.choose(requireActivity(), account -> delete(user.reauthenticate(account)), this::showFailure);
        }
    }

    private void delete(Task<Void> login) {
        Context app = requireContext().getApplicationContext();
        showBusy(true);
        login.onSuccessTask(done -> Account.delete(app))
                .addOnSuccessListener(done -> {
                    Toast.makeText(app, R.string.delete_done, Toast.LENGTH_LONG).show();
                    app.startActivity(new Intent(app, WelcomeActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                })
                .addOnFailureListener(this::showFailure);
    }

    private void showFailure(Exception e) {
        Log.w(TAG, "Not deleted", e);
        if (!isAdded()) return;
        showBusy(false);
        show(AuthErrors.textOf(requireContext(), e, R.string.delete_failed));
    }

    private void showBusy(boolean isBusy) {
        progress.setVisibility(isBusy ? View.VISIBLE : View.INVISIBLE);
        delete.setEnabled(!isBusy);
    }

    private void show(String message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
    }
}
