package com.example.safetyapp;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.sos.SosStore;
import com.example.safetyapp.ui.ContactsFragment;
import com.example.safetyapp.ui.Insets;
import com.example.safetyapp.ui.NameFragment;
import com.example.safetyapp.ui.SetupFragment;
import com.example.safetyapp.ui.TestAlertFragment;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.Arrays;
import java.util.List;

/** For new users: who they are, whom to alert, what the phone must allow, and a test. */
public class OnboardingActivity extends BaseActivity {

    /** A step that has something to check or save before the next one. */
    public interface Step {
        /** @return false to stay here, for example because something is missing */
        boolean finishStep();
    }

    private static final String STATE_FIRST = "first";
    private static final String STATE_STEP = "step";
    private static final List<Class<? extends Fragment>> STEPS = Arrays.asList(
            NameFragment.class, ContactsFragment.class, SetupFragment.class, TestAlertFragment.class);
    private static final int[] TITLES = {
            R.string.title_name, R.string.title_contacts, R.string.setup_title, R.string.title_test};

    /** 1 if the name is known already, from signing up. */
    private int first;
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
        toolbar.setOnMenuItemClickListener(item -> {
            finish();
            return true;
        });
        back.setOnClickListener(v -> open(step - 1));
        next.setOnClickListener(v -> goOn());
        getOnBackPressedDispatcher().addCallback(this, toPreviousStep);
        if (savedInstanceState == null) {
            first = SosStore.get(this).userName().isEmpty() ? 0 : 1;
            open(first);
        } else {
            first = savedInstanceState.getInt(STATE_FIRST);
            step = savedInstanceState.getInt(STATE_STEP);
            describe();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(STATE_FIRST, first);
        state.putInt(STATE_STEP, step);
    }

    private void goOn() {
        Fragment shown = getSupportFragmentManager().findFragmentById(R.id.onboarding_content);
        if (shown instanceof Step && !((Step) shown).finishStep()) return;
        if (step == STEPS.size() - 1) finish();
        else open(step + 1);
    }

    private void open(int newStep) {
        step = newStep;
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.onboarding_content, STEPS.get(step), null).commit();
        describe();
    }

    private void describe() {
        int count = STEPS.size() - first;
        toolbar.setTitle(TITLES[step]);
        toolbar.setSubtitle(getString(R.string.onboarding_step, step - first + 1, count));
        progress.setMax(count);
        progress.setProgressCompat(step - first + 1, true);
        back.setVisibility(step == first ? View.GONE : View.VISIBLE);
        next.setText(step == STEPS.size() - 1 ? R.string.finish : R.string.next);
        toPreviousStep.setEnabled(step > first);
    }
}
