package com.example.safetyapp.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;

import androidx.appcompat.app.AlertDialog;

import com.example.safetyapp.R;
import com.example.safetyapp.account.Account;
import com.example.safetyapp.sos.SosPin;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

/** Asks for the PIN that stops an SOS. */
public final class PinDialog {

    private PinDialog() {
    }

    /** Lets the user choose a new PIN and stores it. */
    static void choose(Context context, Runnable onChosen) {
        int help = Account.isGuest() ? R.string.pin_forgot_guest : R.string.pin_forgot;
        show(context, R.string.pin_choose, help, (pin, field) -> {
            if (pin.length() < SosPin.MIN_LENGTH) {
                field.setError(context.getString(R.string.pin_too_short));
                return false;
            }
            SosPin.set(context, pin);
            onChosen.run();
            return true;
        });
    }

    /** Runs the action only after the right PIN. */
    public static void require(Context context, Runnable onCorrect) {
        show(context, R.string.pin_enter, 0, (pin, field) -> {
            SosPin.Check result = SosPin.check(context, pin);
            if (result != SosPin.Check.CORRECT) {
                field.getEditText().setText("");
                field.setError(context.getString(
                        result == SosPin.Check.LOCKED ? R.string.pin_wait : R.string.pin_wrong));
                return false;
            }
            onCorrect.run();
            return true;
        });
    }

    private interface Entered {
        /** @return true to close the dialog */
        boolean onPin(String pin, TextInputLayout field);
    }

    private static void show(Context context, int title, int help, Entered entered) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_pin, null);
        TextInputLayout field = view.findViewById(R.id.field_pin);
        if (help != 0) field.setHelperText(context.getString(help));
        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(view)
                .setPositiveButton(R.string.ok, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        field.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
        // Set here instead of above, so that the dialog stays open after a wrong PIN.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (entered.onPin(field.getEditText().getText().toString(), field)) dialog.dismiss();
        });
    }
}
