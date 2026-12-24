package com.example.safetyapp.ui;

import android.os.Bundle;
import android.widget.EditText;

import androidx.annotation.Nullable;

import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Text fields that show stored values. A newer value is shown unless the user has changed that
 * field, and only what the user has changed is written back. So an old copy on this phone never
 * replaces what was saved on another one.
 */
final class SyncedFields {

    private static final String STATE = "stored_values";

    private final Map<String, EditText> fields = new LinkedHashMap<>();
    /** The stored value of each field, as far as it is known. */
    private final Bundle stored = new Bundle();

    void add(String key, EditText field) {
        fields.put(key, field);
    }

    /** When the phone is turned, Android keeps what was typed, but not what was there before. */
    void saveState(Bundle state) {
        state.putBundle(STATE, stored);
    }

    void restoreState(@Nullable Bundle state) {
        Bundle values = state == null ? null : state.getBundle(STATE);
        if (values != null) stored.putAll(values);
    }

    Set<String> keys() {
        return fields.keySet();
    }

    String textOf(String key) {
        return fields.get(key).getText().toString().trim();
    }

    void setText(String key, String text) {
        EditText field = fields.get(key);
        if (field instanceof MaterialAutoCompleteTextView) {
            // A drop-down would otherwise only offer the entries that match its current value.
            ((MaterialAutoCompleteTextView) field).setText(text, false);
        } else {
            field.setText(text);
        }
    }

    /** @param value the stored value, or "" if there is none */
    void onStored(String key, String value) {
        boolean isUntouched = textOf(key).equals(storedValue(key));
        stored.putString(key, value);
        if (isUntouched && !textOf(key).equals(value)) setText(key, value);
    }

    /** What the user has changed. Null stands for a value to remove. */
    Map<String, Object> changes() {
        Map<String, Object> changes = new HashMap<>();
        for (String key : fields.keySet()) {
            String text = textOf(key);
            if (!text.equals(storedValue(key))) changes.put(key, text.isEmpty() ? null : text);
        }
        return changes;
    }

    private String storedValue(String key) {
        return stored.getString(key, "");
    }
}
