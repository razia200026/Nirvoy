package com.example.safetyapp.ui;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.Contact;
import com.example.safetyapp.MainActivity;
import com.example.safetyapp.R;
import com.example.safetyapp.VideoRecordingService;
import com.example.safetyapp.helper.Country;
import com.example.safetyapp.helper.EmergencyNumbers;
import com.example.safetyapp.helper.Names;
import com.example.safetyapp.helper.PhoneMaker;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.sos.Readiness;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosState;
import com.example.safetyapp.sos.SosStore;
import com.example.safetyapp.sos.SosTrigger;
import com.example.safetyapp.sos.Watchdog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.List;

/** Whether an SOS would work, the SOS button, and the things people need most. */
public class HomeFragment extends Fragment {

    private static final int MOST_AVATARS = 3;

    private final ActivityResultLauncher<String[]> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), granted -> startVideo());

    /** The quick settings at the top of the phone can switch location or flight mode without leaving this screen. */
    private final ViewTreeObserver.OnWindowFocusChangeListener onFocus = hasFocus -> {
        if (hasFocus) showStatus();
    };

    private MaterialCardView card;
    private ImageView icon;
    private TextView title;
    private TextView text;
    private LinearLayout avatars;
    private MaterialButton fix;
    private TextView hint;
    private View videoTile;
    private boolean isSosRunning;

    public HomeFragment() {
        super(R.layout.fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        card = view.findViewById(R.id.card_status);
        icon = view.findViewById(R.id.img_status);
        title = view.findViewById(R.id.tv_status_title);
        text = view.findViewById(R.id.tv_status_text);
        avatars = view.findViewById(R.id.list_avatars);
        fix = view.findViewById(R.id.btn_status_fix);
        WindowSize.stackIfNarrow(fix, R.id.group_status_texts);
        hint = view.findViewById(R.id.tv_sos_hint);
        videoTile = view.findViewById(R.id.action_video);

        SosButton sos = view.findViewById(R.id.btn_sos);
        sos.setOnClickListener(v -> SosService.trigger(requireContext(), SosTrigger.BUTTON));
        sos.setOnHoldListener(() -> {
            SosService.trigger(requireContext(), SosTrigger.BUTTON);
            SosService.sendNow(requireContext());
        });
        SosService.state().observe(getViewLifecycleOwner(), state -> {
            isSosRunning = state.phase != SosState.Phase.IDLE;
            sos.setActive(isSosRunning);
            showHint();
        });

        setUpTile(view.findViewById(R.id.action_share), R.drawable.icon_share_location, R.string.action_share_location,
                v -> Screen.SHARE_LOCATION.open(requireContext()));
        setUpTile(view.findViewById(R.id.action_safe), R.drawable.icon_done, R.string.title_im_safe,
                v -> Screen.IM_SAFE.open(requireContext()));
        VideoRecordingService.status().observe(getViewLifecycleOwner(), this::showVideo);
        view.findViewById(R.id.btn_numbers).setOnClickListener(v -> Screen.NUMBERS.open(requireContext()));
        SosStore.get(requireContext()).profileLive().observe(getViewLifecycleOwner(), profile -> showStatus());
    }

    @Override
    public void onResume() {
        super.onResume();
        showStatus(); // Permissions and settings may have changed meanwhile.
        showHint();
        showEmergencyNumber();
        requireView().getViewTreeObserver().addOnWindowFocusChangeListener(onFocus);
    }

    @Override
    public void onPause() {
        super.onPause();
        requireView().getViewTreeObserver().removeOnWindowFocusChangeListener(onFocus);
    }

    private static void setUpTile(View tile, int image, int label, View.OnClickListener onClick) {
        ((ImageView) tile.findViewById(R.id.img_action)).setImageResource(image);
        ((TextView) tile.findViewById(R.id.tv_action)).setText(label);
        tile.setOnClickListener(onClick);
    }

    private void showStatus() {
        Context context = requireContext();
        switch (Readiness.of(context)) {
            case NO_CONTACTS:
                showProblem(R.string.home_no_contacts, R.string.home_no_contacts_why, R.string.home_add, v -> openContacts());
                break;
            case NO_SMS:
                showProblem(R.string.home_no_sms, R.string.home_no_sms_why, R.string.allow, this::openSetup);
                break;
            case NO_LOCATION:
                showProblem(R.string.home_no_location, R.string.home_no_location_why, R.string.allow, this::openSetup);
                break;
            case LOCATION_OFF:
                showProblem(R.string.home_location_off, R.string.home_location_off_why, R.string.turn_on,
                        v -> startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
                break;
            case NO_NOTIFICATIONS:
                showProblem(R.string.home_no_notifications, R.string.home_no_notifications_why, R.string.allow,
                        this::openSetup);
                break;
            case NO_SIM:
                showProblem(R.string.home_no_sim, R.string.home_no_sim_why, 0, null);
                break;
            case FLIGHT_MODE:
                showProblem(R.string.home_flight_mode, R.string.home_flight_mode_why, R.string.turn_off,
                        v -> startActivity(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)));
                break;
            default:
                if (Watchdog.hasBadNews(context)) {
                    showProblem(R.string.home_stopped, R.string.home_stopped_why, R.string.home_stopped_fix, this::openGuide);
                } else {
                    showReady(SosStore.get(context).contacts());
                }
        }
    }

    private void showReady(List<Contact> contacts) {
        fill(R.drawable.icon_ready, R.color.ok_container, R.color.on_ok_container, R.color.ok);
        title.setText(R.string.home_ready);
        text.setText(getResources().getQuantityString(R.plurals.home_ready_contacts, contacts.size(), contacts.size()));
        fix.setVisibility(View.GONE);
        card.setOnClickListener(v -> openContacts());
        avatars.setVisibility(View.VISIBLE);
        avatars.removeAllViews();
        int shown = contacts.size() > MOST_AVATARS ? MOST_AVATARS - 1 : contacts.size();
        for (int i = 0; i < shown; i++) addAvatar(Names.initial(contacts.get(i).getName()));
        if (contacts.size() > shown) addAvatar("+" + (contacts.size() - shown));
    }

    /** Each one covers the edge of the one before. */
    private void addAvatar(String letter) {
        TextView avatar = (TextView) getLayoutInflater().inflate(R.layout.item_avatar, avatars, false);
        avatar.setText(letter);
        if (avatars.getChildCount() > 0) {
            ((ViewGroup.MarginLayoutParams) avatar.getLayoutParams())
                    .setMarginStart(Math.round(-8 * getResources().getDisplayMetrics().density));
        }
        avatars.addView(avatar);
    }

    /** @param action 0 if there is nothing to tap */
    private void showProblem(int problem, int why, int action, @Nullable View.OnClickListener onFix) {
        fill(R.drawable.icon_warning, R.color.warn_container, R.color.on_warn_container, R.color.warn);
        title.setText(problem);
        text.setText(why);
        avatars.setVisibility(View.GONE);
        fix.setVisibility(action == 0 ? View.GONE : View.VISIBLE);
        if (action != 0) fix.setText(action);
        fix.setOnClickListener(onFix);
        card.setOnClickListener(onFix);
        card.setClickable(action != 0);
    }

    private void fill(int image, int background, int textColor, int accent) {
        Context context = requireContext();
        int backgroundColor = ContextCompat.getColor(context, background);
        card.setCardBackgroundColor(backgroundColor);
        icon.setImageResource(image);
        icon.setImageTintList(ColorStateList.valueOf(backgroundColor));
        icon.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(context, accent)));
        title.setTextColor(ContextCompat.getColor(context, textColor));
        text.setTextColor(ContextCompat.getColor(context, textColor));
    }

    private void openContacts() {
        ((MainActivity) requireActivity()).openTab(R.id.nav_contacts);
    }

    private void openSetup(View button) {
        Screen.SETUP.open(requireContext());
    }

    private void showHint() {
        if (isSosRunning) {
            hint.setText(R.string.sos_hint_active);
            return;
        }
        SharedPreferences settings = requireContext().getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE);
        int shakes = settings.getInt(SosService.SETTING_SHAKES, SosService.DEFAULT_COUNT);
        int presses = settings.getInt(SosService.SETTING_PRESSES, SosService.DEFAULT_COUNT);
        String tap = getString(R.string.sos_hint);
        hint.setText(shakes > 0 && presses > 0 ? tap + "\n" + getString(R.string.home_gesture_both, shakes, presses)
                : shakes > 0 ? tap + "\n" + getString(R.string.home_gesture_shake, shakes)
                : presses > 0 ? tap + "\n" + getString(R.string.home_gesture_power, presses) : tap);
    }

    /** Some phones close apps to save battery. Only the user can prevent that. */
    private void openGuide(View button) {
        Context context = requireContext();
        Watchdog.onNewsRead(context);
        PhoneMaker.setDone(context, false); // Whatever was set, it was not enough.
        (PhoneMaker.ofThisPhone() == null ? Screen.SETUP : Screen.PHONE_GUIDE).open(context);
    }

    private void showEmergencyNumber() {
        Context context = requireContext();
        EmergencyNumbers numbers = EmergencyNumbers.here(context);
        ((TextView) requireView().findViewById(R.id.tv_emergency_call)).setText(getString(R.string.call_number, numbers.main));
        ((TextView) requireView().findViewById(R.id.tv_emergency_country)).setText(numbers.country.isEmpty()
                ? getString(R.string.number_main) : Country.withFlag(context, numbers.country));
        requireView().findViewById(R.id.card_emergency)
                .setOnClickListener(v -> PhoneNumbers.dial(context, numbers.main));
    }

    private void showVideo(VideoRecordingService.Status status) {
        boolean isRecording = status == VideoRecordingService.Status.RECORDING;
        setUpTile(videoTile, isRecording ? R.drawable.icon_stop : R.drawable.icon_video,
                isRecording ? R.string.action_video_stop : R.string.action_video, v -> {
                    if (isRecording) VideoRecordingService.stop(requireContext());
                    else if (hasCamera()) startVideo();
                    else cameraPermission.launch(new String[]{
                                Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO});
                });
    }

    private boolean hasCamera() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void startVideo() {
        if (!VideoRecordingService.start(requireContext())) {
            Toast.makeText(requireContext(), R.string.video_needs_camera, Toast.LENGTH_LONG).show();
        }
    }
}
