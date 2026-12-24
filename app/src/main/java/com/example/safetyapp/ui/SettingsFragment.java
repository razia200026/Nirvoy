package com.example.safetyapp.ui;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.TextAppearanceSpan;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.NirvoyApp;
import com.example.safetyapp.R;
import com.example.safetyapp.VoiceDetectionService;
import com.example.safetyapp.account.Account;
import com.example.safetyapp.account.SignupActivity;
import com.example.safetyapp.account.WelcomeActivity;
import com.example.safetyapp.helper.AppLanguage;
import com.example.safetyapp.helper.Country;
import com.example.safetyapp.helper.PhoneMaker;
import com.example.safetyapp.helper.Share;
import com.example.safetyapp.sos.PhoneCalls;
import com.example.safetyapp.sos.Readiness;
import com.example.safetyapp.sos.SosPin;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosState;
import com.example.safetyapp.sos.SosStore;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Arrays;
import java.util.function.IntConsumer;

public class SettingsFragment extends Fragment {

    private static final int[] SHAKES = {0, 1, 2, 3, 4, 5};
    private static final int[] PRESSES = {0, 2, 3, 4, 5};
    private static final String[] LANGUAGES = {"", "en", "bn"};
    private static final int[] APPEARANCES = {AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES};

    private final ActivityResultLauncher<String> microphone = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), this::onMicrophoneAnswer);
    private final ActivityResultLauncher<String[]> phone = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), granted -> onPhoneAnswer());

    private SharedPreferences settings;
    private MaterialSwitch calls;
    private MaterialSwitch voice;

    public SettingsFragment() {
        super(R.layout.fragment_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        settings = requireContext().getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE);
        calls = view.findViewById(R.id.switch_calls);
        voice = view.findViewById(R.id.switch_voice);
        describe(calls, R.string.settings_calls, R.string.settings_calls_why);
        calls.setVisibility(PhoneCalls.isPossible(requireContext()) ? View.VISIBLE : View.GONE);
        calls.setOnClickListener(v -> onCallsTapped());
        bindSwitch(view.findViewById(R.id.switch_beep), R.string.settings_beep, R.string.settings_beep_why, "sound", false);
        bindSwitch(view.findViewById(R.id.switch_vibrate), R.string.settings_vibrate, 0, "vibration", true);
        describe(voice, R.string.voice_experimental, 0);
        voice.setOnClickListener(v -> {
            if (voice.isChecked()) {
                confirmVoice();
            } else {
                VoiceDetectionService.turnOff(requireContext());
                showAll();
            }
        });
        ((TextView) view.findViewById(R.id.tv_version)).setText(versionName());
    }

    @Override
    public void onResume() {
        super.onResume();
        showAll();
    }

    /** The switch itself is told apart from taps: only those change the setting. */
    private void bindSwitch(MaterialSwitch toggle, int title, int why, String key, boolean standard) {
        describe(toggle, title, why);
        toggle.setChecked(settings.getBoolean(key, standard));
        toggle.setOnClickListener(v -> settings.edit().putBoolean(key, toggle.isChecked()).apply());
    }

    /** Both lines are part of the switch, so that a screen reader reads them together. */
    private void describe(MaterialSwitch toggle, int title, int why) {
        SpannableStringBuilder text = new SpannableStringBuilder(getString(title));
        if (why != 0) {
            text.append('\n').append(getString(why), new TextAppearanceSpan(requireContext(),
                    R.style.TextAppearance_App_SettingDetail), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        toggle.setText(text);
    }

    private void showAll() {
        Context context = requireContext();
        int seconds = SosStore.get(context).countdownSeconds();
        row(R.id.row_message, R.drawable.icon_countdown, R.string.title_message,
                seconds == 0 ? getString(R.string.message_countdown_none) : count(R.plurals.seconds, seconds),
                v -> Screen.MESSAGE.open(context));
        calls.setChecked(settings.getBoolean(SosService.SETTING_CALLS, true) && PhoneCalls.isAllowed(context));
        row(R.id.row_pin, R.drawable.icon_pin, R.string.settings_pin, getString(SosPin.isSet(context)
                ? R.string.settings_pin_on : R.string.settings_pin_off), v -> changePin());

        int shakes = settings.getInt(SosService.SETTING_SHAKES, SosService.DEFAULT_COUNT);
        row(R.id.row_shakes, R.drawable.icon_shake, R.string.settings_shake, shakes == 0 ? getString(R.string.off)
                        : getString(R.string.settings_shake_battery, count(R.plurals.shakes, shakes)),
                v -> chooseCount(R.string.settings_shake, SHAKES, R.plurals.shakes, SosService.SETTING_SHAKES));
        int presses = settings.getInt(SosService.SETTING_PRESSES, SosService.DEFAULT_COUNT);
        row(R.id.row_presses, R.drawable.icon_power, R.string.settings_presses,
                presses == 0 ? getString(R.string.off) : count(R.plurals.presses, presses),
                v -> chooseCount(R.string.settings_presses, PRESSES, R.plurals.presses, SosService.SETTING_PRESSES));
        row(R.id.row_permissions, R.drawable.icon_ready, R.string.settings_permissions, getString(
                        Readiness.of(context).isAboutPermissions() ? R.string.settings_permissions_missing : R.string.setup_ready),
                v -> Screen.SETUP.open(context));
        PhoneMaker maker = PhoneMaker.ofThisPhone();
        requireView().findViewById(R.id.row_guide).setVisibility(maker == null ? View.GONE : View.VISIBLE);
        if (maker != null) {
            row(R.id.row_guide, R.drawable.icon_phone, R.string.title_guide,
                    getString(R.string.settings_guide, maker.name), v -> Screen.PHONE_GUIDE.open(context));
        }
        voice.setChecked(VoiceDetectionService.isOn(context));
        requireView().findViewById(R.id.row_voice_phrases).setVisibility(voice.isChecked() ? View.VISIBLE : View.GONE);
        row(R.id.row_voice_phrases, R.drawable.icon_mic, R.string.voice_phrases, null, v -> Screen.VOICE.open(context));

        showAppSettings(context);
        showAccount(context);
    }

    private void showAppSettings(Context context) {
        String country = Country.here(context);
        row(R.id.row_country, R.drawable.icon_country, R.string.title_country, country.isEmpty()
                ? getString(R.string.country_unknown) : Country.nameOf(context, country), v -> Screen.COUNTRY.open(context));

        int first = AppLanguage.isOnPhone(context) ? 0 : 1; // Otherwise there is nothing to follow.
        String[] languages = Arrays.copyOfRange(new String[]{getString(R.string.settings_same_as_phone),
                getString(R.string.language_english), getString(R.string.language_bangla)}, first, LANGUAGES.length);
        int language = Math.max(0, indexOfLanguage() - first);
        row(R.id.row_language, R.drawable.icon_language, R.string.settings_language, languages[language],
                v -> choose(R.string.settings_language, languages, language, chosen ->
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(LANGUAGES[first + chosen]))));

        String[] appearances = {getString(R.string.settings_same_as_phone),
                getString(R.string.appearance_light), getString(R.string.appearance_dark)};
        int appearance = indexOf(APPEARANCES, NirvoyApp.nightMode(context));
        row(R.id.row_appearance, R.drawable.icon_appearance, R.string.settings_appearance, appearances[appearance],
                v -> choose(R.string.settings_appearance, appearances, appearance, chosen ->
                        NirvoyApp.setNightMode(context, APPEARANCES[chosen])));
    }

    private void showAccount(Context context) {
        if (Account.isGuest()) {
            row(R.id.row_account, R.drawable.icon_person_add, R.string.settings_sign_up,
                    getString(R.string.settings_sign_up_why), v -> startActivity(new Intent(context, SignupActivity.class)));
        } else {
            row(R.id.row_account, R.drawable.icon_logout, R.string.settings_log_out,
                    Account.current() == null ? null : Account.current().getEmail(), v -> confirmLogOut());
        }
        row(R.id.row_delete, R.drawable.icon_delete, R.string.title_delete, null, v -> Screen.DELETE_ACCOUNT.open(context));
        row(R.id.row_privacy, R.drawable.icon_policy, R.string.privacy_policy, null, v -> Share.openPrivacyPolicy(context));
    }

    private String count(int plural, int value) {
        return getResources().getQuantityString(plural, value, value);
    }

    private void row(int id, int icon, int title, @Nullable String value, View.OnClickListener onClick) {
        View row = requireView().findViewById(id);
        ((ImageView) row.findViewById(R.id.img_setting)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.tv_setting_title)).setText(title);
        TextView second = row.findViewById(R.id.tv_setting_value);
        second.setText(value);
        second.setVisibility(value == null ? View.GONE : View.VISIBLE);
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

    private String versionName() {
        try {
            String version = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
            return getString(R.string.settings_version, version);
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e); // This is the app itself.
        }
    }

    private void onCallsTapped() {
        if (calls.isChecked() && !PhoneCalls.isAllowed(requireContext())) {
            phone.launch(PhoneCalls.PERMISSIONS);
        } else {
            settings.edit().putBoolean(SosService.SETTING_CALLS, calls.isChecked()).apply();
        }
    }

    private void onPhoneAnswer() {
        boolean isAllowed = PhoneCalls.isAllowed(requireContext());
        if (isAllowed) settings.edit().putBoolean(SosService.SETTING_CALLS, true).apply();
        else Toast.makeText(requireContext(), R.string.settings_calls_refused, Toast.LENGTH_LONG).show();
        showAll();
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
                    Account.logOut(context);
                    startActivity(new Intent(context, WelcomeActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
