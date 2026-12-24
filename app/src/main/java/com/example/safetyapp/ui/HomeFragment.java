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
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.MainActivity;
import com.example.safetyapp.R;
import com.example.safetyapp.VideoRecordingService;
import com.example.safetyapp.sos.Readiness;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosState;
import com.example.safetyapp.sos.SosStore;
import com.example.safetyapp.sos.SosTrigger;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

/** Whether an SOS would work, the SOS button, and the things people need most. */
public class HomeFragment extends Fragment {

    private final ActivityResultLauncher<String[]> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), granted -> startVideo());

    private MaterialCardView card;
    private ImageView icon;
    private TextView title;
    private TextView text;
    private MaterialButton fix;
    private TextView hint;
    private View videoTile;

    public HomeFragment() {
        super(R.layout.fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        card = view.findViewById(R.id.card_status);
        icon = view.findViewById(R.id.img_status);
        title = view.findViewById(R.id.tv_status_title);
        text = view.findViewById(R.id.tv_status_text);
        fix = view.findViewById(R.id.btn_status_fix);
        hint = view.findViewById(R.id.tv_sos_hint);
        videoTile = view.findViewById(R.id.action_video);

        SosButton sos = view.findViewById(R.id.btn_sos);
        sos.setOnClickListener(v -> SosService.trigger(requireContext(), SosTrigger.BUTTON));
        sos.setOnHoldListener(() -> {
            SosService.trigger(requireContext(), SosTrigger.BUTTON);
            SosService.sendNow(requireContext());
        });
        SosService.state().observe(getViewLifecycleOwner(), state -> {
            boolean isActive = state.phase != SosState.Phase.IDLE;
            sos.setActive(isActive);
            hint.setText(isActive ? R.string.sos_hint_active : R.string.sos_hint);
        });

        setUpTile(view.findViewById(R.id.action_share), R.drawable.icon_location, R.string.title_share_location,
                v -> Screen.SHARE_LOCATION.open(requireContext()));
        setUpTile(view.findViewById(R.id.action_safe), R.drawable.icon_check, R.string.title_im_safe,
                v -> Screen.IM_SAFE.open(requireContext()));
        setUpTile(view.findViewById(R.id.action_numbers), R.drawable.icon_call, R.string.title_numbers,
                v -> Screen.NUMBERS.open(requireContext()));
        VideoRecordingService.status().observe(getViewLifecycleOwner(), this::showVideo);
        SosStore.get(requireContext()).profileLive()
                .observe(getViewLifecycleOwner(), profile -> showStatus());
    }

    @Override
    public void onResume() {
        super.onResume();
        showStatus(); // Permissions and settings may have changed meanwhile.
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
                showProblem(R.string.home_no_contacts, R.string.home_no_contacts_why, R.string.home_add,
                        v -> ((MainActivity) requireActivity()).openTab(R.id.nav_contacts));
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
            default:
                int contacts = SosStore.get(context).contacts().size();
                String alerted = getResources().getQuantityString(R.plurals.home_ready_contacts, contacts, contacts);
                String gesture = gesture(context);
                fill(R.drawable.icon_shield, R.color.ok_container, R.color.on_ok_container, R.color.ok);
                title.setText(R.string.home_ready);
                text.setText(gesture.isEmpty() ? alerted : alerted + " " + gesture);
                fix.setVisibility(View.GONE);
        }
    }

    private void openSetup(View button) {
        Screen.SETUP.open(requireContext());
    }

    private String gesture(Context context) {
        SharedPreferences settings = context.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE);
        boolean shake = settings.getInt(SosService.SETTING_SHAKES, SosService.DEFAULT_COUNT) > 0;
        boolean power = settings.getInt(SosService.SETTING_PRESSES, SosService.DEFAULT_COUNT) > 0;
        return shake && power ? getString(R.string.home_gesture_both)
                : shake ? getString(R.string.home_gesture_shake)
                : power ? getString(R.string.home_gesture_power) : "";
    }

    private void showProblem(int problem, int why, int action, View.OnClickListener onFix) {
        fill(R.drawable.icon_warning, R.color.warn_container, R.color.on_warn_container, R.color.warn);
        title.setText(problem);
        text.setText(why);
        fix.setVisibility(View.VISIBLE);
        fix.setText(action);
        fix.setOnClickListener(onFix);
    }

    private void fill(int image, int background, int textColor, int accent) {
        Context context = requireContext();
        card.setCardBackgroundColor(ContextCompat.getColor(context, background));
        icon.setImageResource(image);
        icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(context, accent)));
        title.setTextColor(ContextCompat.getColor(context, textColor));
        text.setTextColor(ContextCompat.getColor(context, textColor));
    }

    private void showVideo(VideoRecordingService.Status status) {
        boolean isRecording = status == VideoRecordingService.Status.RECORDING;
        setUpTile(videoTile, R.drawable.icon_video, isRecording ? R.string.action_video_stop : R.string.action_video,
                v -> {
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
