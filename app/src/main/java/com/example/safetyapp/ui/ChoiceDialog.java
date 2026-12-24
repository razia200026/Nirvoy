package com.example.safetyapp.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.safetyapp.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.function.IntConsumer;

/** Asks how to go on, with a picture for each way. */
final class ChoiceDialog {

    private ChoiceDialog() {
    }

    /** @param onChoice gets the place in the list, from 0 */
    static void show(Context context, int title, int[] icons, int[] texts, IntConsumer onChoice) {
        ArrayAdapter<String> choices = new ArrayAdapter<String>(context, R.layout.item_choice) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View old, @NonNull ViewGroup parent) {
                TextView choice = (TextView) super.getView(position, old, parent);
                choice.setCompoundDrawablesRelativeWithIntrinsicBounds(icons[position], 0, 0, 0);
                return choice;
            }
        };
        for (int text : texts) choices.add(context.getString(text));
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setAdapter(choices, (dialog, which) -> onChoice.accept(which))
                .show();
    }
}
