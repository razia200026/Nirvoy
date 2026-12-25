package com.example.safetyapp.ui;

import android.Manifest;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.voice.CallLanguage;
import com.example.safetyapp.voice.VoiceLoad;
import com.example.safetyapp.voice.VoiceSos;
import com.example.safetyapp.voice.VoiceState;
import com.example.safetyapp.voice.VoiceTrial;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/** Voice SOS: on or off, the call to remember, and a way to try it out without sending anything. */
public class VoiceFragment extends Fragment implements VoiceTrial.Listener {

    private enum Heard {NOTHING, ONE_CALL, ALARM}

    private static final int[][] NOTES = {
            {R.drawable.icon_warning, R.string.voice_note_missed},
            {R.drawable.icon_countdown, R.string.voice_note_false},
            {R.drawable.icon_policy, R.string.voice_note_private},
            {R.drawable.icon_battery, R.string.voice_note_battery},
            {R.drawable.icon_power, R.string.voice_note_restart}};
    /** As long as the second call has time to come. */
    private static final int HEARD_MS = 8_000;

    private final ActivityResultLauncher<String> microphone = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), this::onMicrophoneAnswer);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable forgetCall = () -> onHeard(Heard.NOTHING);
    private CallLanguage wanted;
    private boolean couldExplain;
    @Nullable private VoiceTrial trial;
    private VoiceState state = VoiceState.STARTING;
    private Heard heard = Heard.NOTHING;

    private MaterialSwitch toggle;
    private View status;
    private ImageView icon;
    private TextView title;
    private TextView detail;
    private LinearProgressIndicator progress;
    private MaterialButton button;

    public VoiceFragment() {
        super(R.layout.fragment_voice);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        toggle = view.findViewById(R.id.switch_voice);
        status = view.findViewById(R.id.card_voice_status);
        icon = view.findViewById(R.id.img_voice_status);
        title = view.findViewById(R.id.tv_voice_status);
        detail = view.findViewById(R.id.tv_voice_detail);
        progress = view.findViewById(R.id.progress_voice);
        button = view.findViewById(R.id.btn_voice);
        toggle.setOnClickListener(v -> {
            if (toggle.isChecked()) turnOn(VoiceSos.language(requireContext()));
            else turnOff();
        });
        view.findViewById(R.id.row_voice_language).setOnClickListener(v -> chooseLanguage());

        ViewGroup notes = view.findViewById(R.id.list_voice_notes);
        for (int[] note : NOTES) {
            TextView text = (TextView) getLayoutInflater().inflate(R.layout.item_note, notes, false);
            text.setCompoundDrawablesRelativeWithIntrinsicBounds(note[0], 0, 0, 0);
            text.setText(note[1]);
            notes.addView(text);
        }
        VoiceLoad.current().observe(getViewLifecycleOwner(), load -> {
            if (load == null) listen(); // The file has arrived.
            show();
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        listen();
        show();
    }

    @Override
    public void onStop() {
        super.onStop();
        stopTrial(); // From here on, a call starts a real SOS.
        handler.removeCallbacksAndMessages(null);
        heard = Heard.NOTHING;
    }

    // --- Turning it on ---

    private void turnOn(CallLanguage language) {
        wanted = language;
        if (VoiceSos.hasFile(requireContext(), language)) {
            askForMicrophone();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(language.title)
                .setMessage(getString(R.string.voice_load_question, language.megabytes()))
                .setPositiveButton(R.string.voice_load, (dialog, which) -> askForMicrophone())
                .setNegativeButton(R.string.cancel, null)
                .setOnDismissListener(dialog -> {
                    if (isAdded()) show(); // Puts the switch back unless it was really turned on.
                })
                .show();
    }

    private void askForMicrophone() {
        couldExplain = shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO);
        microphone.launch(Manifest.permission.RECORD_AUDIO);
    }

    private void onMicrophoneAnswer(boolean isGranted) {
        Context context = requireContext();
        if (isGranted) {
            state = VoiceState.STARTING;
            VoiceSos.turnOn(context, wanted == null ? VoiceSos.language(context) : wanted);
            listen();
        } else if (!couldExplain && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            BlockedPermission.explain(context, getString(R.string.voice_microphone));
        }
        show();
    }

    private void turnOff() {
        stopTrial();
        VoiceSos.turnOff(requireContext());
        show();
    }

    private void chooseLanguage() {
        Context context = requireContext();
        CallLanguage[] languages = CallLanguage.values();
        String[] titles = new String[languages.length];
        for (int i = 0; i < titles.length; i++) titles[i] = getString(languages[i].title);
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.voice_language)
                .setSingleChoiceItems(titles, VoiceSos.language(context).ordinal(), (dialog, which) -> {
                    dialog.dismiss();
                    if (VoiceSos.isOn(context)) {
                        turnOn(languages[which]);
                    } else {
                        VoiceSos.setLanguage(context, languages[which]);
                        show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // --- Trying it out ---

    /** Starts the service if everything is there, and listens in. */
    private void listen() {
        stopTrial();
        Context context = requireContext();
        VoiceSos.start(context);
        if (VoiceSos.isOn(context) && VoiceSos.isReady(context)) trial = new VoiceTrial(context, this);
    }

    private void stopTrial() {
        if (trial != null) trial.close();
        trial = null;
    }

    @Override
    public void onState(VoiceState news) {
        state = news;
        show();
    }

    @Override
    public void onCall(boolean isAlarm) {
        onHeard(isAlarm ? Heard.ALARM : Heard.ONE_CALL);
        handler.postDelayed(forgetCall, HEARD_MS);
    }

    private void onHeard(Heard news) {
        handler.removeCallbacks(forgetCall);
        heard = news;
        show();
    }

    // --- What the user sees ---

    private void show() {
        Context context = requireContext();
        View view = requireView();
        CallLanguage language = VoiceSos.language(context);
        boolean isOn = VoiceSos.isOn(context);
        toggle.setChecked(isOn);
        View row = view.findViewById(R.id.row_voice_language);
        ((ImageView) row.findViewById(R.id.img_setting)).setImageResource(R.drawable.icon_language);
        ((TextView) row.findViewById(R.id.tv_setting_title)).setText(R.string.voice_language);
        ((TextView) row.findViewById(R.id.tv_setting_value)).setText(language.title);
        ((TextView) view.findViewById(R.id.tv_voice_call)).setText(language.call);
        ((TextView) view.findViewById(R.id.tv_voice_more)).setText(language.more);

        VoiceLoad load = VoiceLoad.current().getValue();
        boolean isLoading = load != null && load.problem == 0;
        status.setVisibility(isOn ? View.VISIBLE : View.GONE);
        progress.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        // Otherwise a screen reader would read out every single percent.
        detail.setAccessibilityLiveRegion(isLoading
                ? View.ACCESSIBILITY_LIVE_REGION_NONE : View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if (!VoiceSos.isMicrophoneAllowed(context)) {
            showStatus(R.drawable.icon_warning, R.string.voice_no_microphone, getString(R.string.voice_no_microphone_why));
            offer(R.string.allow, this::askForMicrophone);
        } else if (isLoading) {
            showStatus(R.drawable.icon_mic, R.string.voice_loading,
                    getString(R.string.voice_loading_detail, load.percent, language.megabytes()));
            progress.setProgressCompat(load.percent, true);
        } else if (load != null) {
            showStatus(R.drawable.icon_warning, R.string.voice_no_file, getString(load.problem));
            offer(R.string.try_again, () -> VoiceSos.start(context));
        } else if (heard == Heard.ONE_CALL) {
            showStatus(R.drawable.icon_sound, R.string.voice_heard, getString(R.string.voice_heard_why));
        } else if (heard == Heard.ALARM) {
            showStatus(R.drawable.icon_check, R.string.voice_works, getString(R.string.voice_works_why));
        } else {
            boolean isFine = state == VoiceState.STARTING || state == VoiceState.LISTENING;
            showStatus(isFine ? R.drawable.icon_mic : R.drawable.icon_warning, state.title,
                    state.detail == 0 ? null : getString(state.detail));
        }
    }

    private void showStatus(int image, int text, @Nullable String more) {
        icon.setImageResource(image);
        title.setText(text);
        detail.setText(more);
        detail.setVisibility(more == null ? View.GONE : View.VISIBLE);
        button.setVisibility(View.GONE);
    }

    private void offer(int text, Runnable action) {
        button.setText(text);
        button.setOnClickListener(v -> action.run());
        button.setVisibility(View.VISIBLE);
    }
}
