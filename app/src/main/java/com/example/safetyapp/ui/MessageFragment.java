package com.example.safetyapp.ui;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.TextViewCompat;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.sos.SosMessage;
import com.example.safetyapp.sos.SosProfile;
import com.example.safetyapp.sos.SosStore;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

/** What an SOS says, and how long it can be cancelled. Saved by itself when the user leaves. */
public class MessageFragment extends Fragment {

    private static final int[] COUNTDOWNS = {5, 10, 30, 0};
    /** The ID of each choice is this plus its seconds. */
    private static final int FIRST_ID = 1000;

    private SosStore store;
    private EditText message;
    private RadioGroup countdowns;
    private TextView preview;
    /** What is stored, as last shown here. Tells what the user has changed since. */
    private SosProfile stored;

    public MessageFragment() {
        super(R.layout.fragment_message);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        store = SosStore.get(requireContext());
        message = view.findViewById(R.id.et_message);
        countdowns = view.findViewById(R.id.group_countdowns);
        preview = view.findViewById(R.id.tv_message_preview);
        for (int seconds : COUNTDOWNS) countdowns.addView(choice(seconds));
        message.addTextChangedListener(new AfterTextChanged(this::showPreview));
        stored = null;
        store.profileLive().observe(getViewLifecycleOwner(), this::show);
    }

    /** On a new phone, what the account holds can arrive while this is open. */
    private void show(SosProfile newer) {
        boolean isUntouched = stored == null || text().equals(stored.message);
        if (isUntouched && !text().equals(newer.message)) message.setText(newer.message);
        if (stored == null || seconds() == stored.countdownSeconds) {
            countdowns.check(FIRST_ID + newer.countdownSeconds);
        }
        stored = newer;
        showPreview(); // The user's name is in it as well.
    }

    private String text() {
        return message.getText().toString().trim();
    }

    private int seconds() {
        return countdowns.getCheckedRadioButtonId() - FIRST_ID;
    }

    private MaterialRadioButton choice(int seconds) {
        MaterialRadioButton button = new MaterialRadioButton(requireContext());
        button.setId(FIRST_ID + seconds);
        button.setText(seconds == 0 ? getString(R.string.message_countdown_none)
                : getResources().getQuantityString(R.plurals.seconds, seconds, seconds));
        TextViewCompat.setTextAppearance(button, com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        button.setMinHeight(getResources().getDimensionPixelSize(R.dimen.touch_target));
        button.setLayoutParams(new RadioGroup.LayoutParams(
                RadioGroup.LayoutParams.MATCH_PARENT, RadioGroup.LayoutParams.WRAP_CONTENT));
        return button;
    }

    private void showPreview() {
        preview.setText(SosMessage.preview(requireContext(), message.getText().toString()));
    }

    @Override
    public void onPause() {
        super.onPause();
        save();
    }

    private void save() {
        if (stored == null) return;
        String text = text();
        int seconds = seconds();
        Map<String, Object> changes = new HashMap<>();
        if (!text.equals(stored.message)) changes.put("emergency_message_template", text);
        if (seconds != stored.countdownSeconds) changes.put("countdown_timer_seconds", seconds);
        if (changes.isEmpty()) return;
        store.setMessage(text);
        store.setCountdownSeconds(seconds);
        Context app = requireContext().getApplicationContext();
        Toast.makeText(app, getString(R.string.saved), Toast.LENGTH_SHORT).show();

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        String failure = getString(R.string.saved_on_phone_only);
        FirebaseDatabase.getInstance().getReference("Users").child(user.getUid()).updateChildren(changes)
                .addOnFailureListener(e -> Toast.makeText(app, failure, Toast.LENGTH_LONG).show());
    }

    /** The one part of a TextWatcher that is of use here. */
    static final class AfterTextChanged implements android.text.TextWatcher {
        private final Runnable action;

        AfterTextChanged(Runnable action) {
            this.action = action;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        @Override
        public void afterTextChanged(Editable s) {
            action.run();
        }
    }
}
