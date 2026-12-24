package com.example.safetyapp.ui;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.LoginActivity;
import com.example.safetyapp.NirvoyApp;
import com.example.safetyapp.R;
import com.example.safetyapp.VoiceDetectionService;
import com.example.safetyapp.sos.Readiness;
import com.example.safetyapp.sos.SosPin;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosState;
import com.example.safetyapp.sos.SosStore;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.firebase.auth.FirebaseAuth;

import java.util.function.IntConsumer;

public class SettingsFragment extends Fragment {

    private static final int[] SHAKES = {0, 1, 2, 3, 4, 5};
    private static final int[] PRESSES = {0, 2, 3, 4, 5};
    private static final String[] LANGUAGES = {"", "en", "bn"};
    private static final int[] APPEARANCES = {AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES};

    private final ActivityResultLauncher<String> microphone = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), this::onMicrophoneAnswer);

    private SharedPreferences settings;
    private MaterialSwitch voice;

    public SettingsFragment() {
        super(R.layout.fragment_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        settings = requireContext().getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE);
        voice = view.findViewById(R.id.switch_voice);
        bindSwitch(view.findViewById(R.id.switch_beep), "sound", false);
        bindSwitch(view.findViewById(R.id.switch_vibrate), "vibration", true);
        voice.setOnClickListener(v -> {
            if (voice.isChecked()) {
                confirmVoice();
            } else {
                VoiceDetectionService.turnOff(requireContext());
                showAll();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        showAll();
    }

    /** The switch itself is told apart from taps: only those change the setting. */
    private void bindSwitch(MaterialSwitch toggle, String key, boolean standard) {
        toggle.setChecked(settings.getBoolean(key, standard));
        toggle.setOnClickListener(v -> settings.edit().putBoolean(key, toggle.isChecked()).apply());
    }

    private void showAll() {
        Context context = requireContext();
        int seconds = SosStore.get(context).countdownSeconds();
        row(R.id.row_message, R.string.title_message, seconds == 0 ? getString(R.string.message_countdown_none)
                : count(R.plurals.seconds, seconds), v -> Screen.MESSAGE.open(context));

        int shakes = settings.getInt(SosService.SETTING_SHAKES, SosService.DEFAULT_COUNT);
        row(R.id.row_shakes, R.string.settings_shake, shakes == 0 ? getString(R.string.off)
                        : getString(R.string.settings_shake_battery, count(R.plurals.shakes, shakes)),
                v -> chooseCount(R.string.settings_shake, SHAKES, R.plurals.shakes, SosService.SETTING_SHAKES));
        int presses = settings.getInt(SosService.SETTING_PRESSES, SosService.DEFAULT_COUNT);
        row(R.id.row_presses, R.string.settings_presses,
                presses == 0 ? getString(R.string.off) : count(R.plurals.presses, presses),
                v -> chooseCount(R.string.settings_presses, PRESSES, R.plurals.presses, SosService.SETTING_PRESSES));

        row(R.id.row_pin, R.string.settings_pin, getString(SosPin.isSet(context)
                ? R.string.settings_pin_on : R.string.settings_pin_off), v -> changePin());

        Readiness readiness = Readiness.of(context);
        row(R.id.row_permissions, R.string.settings_permissions, getString(
                        readiness == Readiness.READY || readiness == Readiness.NO_CONTACTS
                                ? R.string.setup_ready : R.string.settings_permissions_missing),
                v -> Screen.SETUP.open(context));
        voice.setChecked(VoiceDetectionService.isOn(context));
        View phrases = requireView().findViewById(R.id.btn_voice_phrases);
        phrases.setVisibility(voice.isChecked() ? View.VISIBLE : View.GONE);
        phrases.setOnClickListener(v -> Screen.VOICE.open(context));

        String[] languages = {getString(R.string.settings_same_as_phone),
                getString(R.string.language_english), getString(R.string.language_bangla)};
        int language = indexOfLanguage();
        row(R.id.row_language, R.string.settings_language, languages[language],
                v -> choose(R.string.settings_language, languages, language, chosen ->
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(LANGUAGES[chosen]))));

        String[] appearances = {getString(R.string.settings_same_as_phone),
                getString(R.string.appearance_light), getString(R.string.appearance_dark)};
        int appearance = indexOf(APPEARANCES, NirvoyApp.nightMode(context));
        row(R.id.row_appearance, R.string.settings_appearance, appearances[appearance],
                v -> choose(R.string.settings_appearance, appearances, appearance, chosen ->
                        NirvoyApp.setNightMode(context, APPEARANCES[chosen])));

        FirebaseAuth auth = FirebaseAuth.getInstance();
        row(R.id.row_log_out, R.string.settings_log_out,
                auth.getCurrentUser() == null ? "" : auth.getCurrentUser().getEmail(), v -> confirmLogOut());
    }

    private String count(int plural, int value) {
        return getResources().getQuantityString(plural, value, value);
    }

    private void row(int id, int title, @Nullable String value, View.OnClickListener onClick) {
        View row = requireView().findViewById(id);
        ((TextView) row.findViewById(R.id.tv_setting_title)).setText(title);
        ((TextView) row.findViewById(R.id.tv_setting_value)).setText(value);
        row.setOnClickListener(onClick);
    }

    private void chooseCount(int title, int[] counts, int plural, String key) {
        String[] texts = new String[counts.length];
        for (int i = 0; i < counts.length; i++) {
            texts[i] = counts[i] == 0 ? getString(R.string.off) : count(plural, counts[i]);
        }
        choose(title, texts, indexOf(counts, settings.getInt(key, SosService.DEFAULT_COUNT)), chosen -> {
            settings.edit().putInt(key, counts[chosen]).apply();
            SosService.refresh(requireContext());
        });
    }

    private void choose(int title, String[] texts, int current, IntConsumer onChosen) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setSingleChoiceItems(texts, current, (dialog, which) -> {
                    dialog.dismiss();
                    onChosen.accept(which);
                    if (isAdded()) showAll();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private static int indexOf(int[] values, int value) {
        for (int i = 0; i < values.length; i++) if (values[i] == value) return i;
        return 0;
    }

    private static int indexOfLanguage() {
        LocaleListCompat chosen = AppCompatDelegate.getApplicationLocales();
        String language = chosen.isEmpty() ? "" : chosen.get(0).getLanguage();
        for (int i = 0; i < LANGUAGES.length; i++) if (LANGUAGES[i].equals(language)) return i;
        return 0;
    }

    private void changePin() {
        Context context = requireContext();
        if (!SosPin.isSet(context)) {
            PinDialog.choose(context, this::showAll);
            return;
        }
        PinDialog.require(context, () -> new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.settings_pin)
                .setMessage(R.string.settings_pin_on)
                .setPositiveButton(R.string.pin_remove, (dialog, which) -> {
                    SosPin.set(context, null);
                    showAll();
                })
                .setNegativeButton(R.string.cancel, null)
                .show());
    }

    private void confirmVoice() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.voice_experimental)
                .setMessage(R.string.voice_warning)
                .setPositiveButton(R.string.turn_on, (dialog, which) -> microphone.launch(Manifest.permission.RECORD_AUDIO))
                .setNegativeButton(R.string.cancel, null)
                .setOnDismissListener(dialog -> {
                    if (isAdded()) showAll(); // Puts the switch back unless it was really turned on.
                })
                .show();
    }

    private void onMicrophoneAnswer(boolean granted) {
        if (granted) {
            VoiceDetectionService.turnOn(requireContext());
        } else {
            Toast.makeText(requireContext(), R.string.voice_no_microphone, Toast.LENGTH_LONG).show();
        }
        showAll();
    }

    private void confirmLogOut() {
        Context context = requireContext();
        if (SosService.state().getValue().phase != SosState.Phase.IDLE) {
            // Logging out removes the PIN, so it would be a way around it.
            Toast.makeText(context, R.string.log_out_sos, Toast.LENGTH_LONG).show();
            return;
        }
        new MaterialAlertDialogBuilder(context)
                .setMessage(R.string.log_out_question)
                .setPositiveButton(R.string.settings_log_out, (dialog, which) -> {
                    FirebaseAuth.getInstance().signOut();
                    // Or else the next login with Google takes the same account without asking.
                    GoogleSignIn.getClient(context, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut();
                    startActivity(new Intent(context, LoginActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
