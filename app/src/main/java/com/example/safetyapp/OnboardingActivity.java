package com.example.safetyapp;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.ui.ContactsFragment;
import com.example.safetyapp.ui.Insets;
import com.example.safetyapp.ui.MessageFragment;
import com.example.safetyapp.ui.SetupFragment;
import com.example.safetyapp.ui.TestAlertFragment;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.Arrays;
import java.util.List;

/** After the first login: whom to alert, what to say, what the phone must allow, and a test. */
public class OnboardingActivity extends BaseActivity {

    private static final String STATE_STEP = "step";
    private static final List<Class<? extends Fragment>> STEPS = Arrays.asList(
            ContactsFragment.class, MessageFragment.class, SetupFragment.class, TestAlertFragment.class);
    private static final int[] TITLES = {
            R.string.title_contacts, R.string.title_message, R.string.setup_title, R.string.title_test};

    private int step;
    private MaterialToolbar toolbar;
    private LinearProgressIndicator progress;
    private Button back;
    private Button next;

    private final OnBackPressedCallback toPreviousStep = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            open(step - 1);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        Insets.pad(findViewById(R.id.onboarding_root));
        toolbar = findViewById(R.id.toolbar);
        progress = findViewById(R.id.progress_steps);
        back = findViewById(R.id.btn_step_back);
        next = findViewById(R.id.btn_step_next);
        progress.setMax(STEPS.size());
        toolbar.setOnMenuItemClickListener(item -> {
            finish();
            return true;
        });
        back.setOnClickListener(v -> open(step - 1));
        next.setOnClickListener(v -> {
            if (step == STEPS.size() - 1) finish();
            else open(step + 1);
        });
        getOnBackPressedDispatcher().addCallback(this, toPreviousStep);
        if (savedInstanceState == null) {
            open(0);
        } else {
            step = savedInstanceState.getInt(STATE_STEP);
            describe();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(STATE_STEP, step);
    }

    private void open(int newStep) {
        step = newStep;
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.onboarding_content, STEPS.get(step), null).commit();
        describe();
    }

    private void describe() {
        toolbar.setTitle(TITLES[step]);
        toolbar.setSubtitle(getString(R.string.onboarding_step, step + 1, STEPS.size()));
        progress.setProgressCompat(step + 1, true);
        back.setVisibility(step == 0 ? View.INVISIBLE : View.VISIBLE);
        next.setText(step == STEPS.size() - 1 ? R.string.finish : R.string.next);
        toPreviousStep.setEnabled(step > 0);
    }
}
