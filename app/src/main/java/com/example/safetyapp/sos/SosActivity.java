package com.example.safetyapp.sos;

import android.Manifest;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.safetyapp.R;
import com.example.safetyapp.VideoRecordingService;
import com.example.safetyapp.helper.LocationServiceChecker;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.sos.SosState.Phase;
import com.example.safetyapp.ui.Insets;
import com.example.safetyapp.ui.PinDialog;
import com.example.safetyapp.ui.SmsFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Shows the running SOS, also over the lock screen. The SOS itself runs in {@link SosService}. */
public class SosActivity extends AppCompatActivity {

    /** The SOS that video was already started for, so that coming back here does not restart it. */
    private static long videoStartedFor;

    private final ActivityResultLauncher<String[]> permissions = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), granted -> SosService.refresh(this));

    private final OnBackPressedCallback duringCountdown = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            // Leaving would look like cancelling, while the SOS would still be sent.
            Toast.makeText(SosActivity.this, R.string.sos_back_hint, Toast.LENGTH_SHORT).show();
        }
    };

    private TextView title;
    private TextView subtitle;
    private TextView countdown;
    private TextView locationText;
    private TextView liveText;
    private TextView videoText;
    private View countdownGroup;
    private View activeGroup;
    private View details;
    private View allowSms;
    private ViewGroup people;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        showOverLockScreen();
        setContentView(R.layout.activity_sos);
        Insets.pad(findViewById(R.id.sos_root));
        title = findViewById(R.id.tv_sos_title);
        subtitle = findViewById(R.id.tv_sos_subtitle);
        countdown = findViewById(R.id.tv_sos_countdown);
        locationText = findViewById(R.id.tv_sos_location);
        liveText = findViewById(R.id.tv_sos_live);
        videoText = findViewById(R.id.tv_sos_video);
        countdownGroup = findViewById(R.id.group_countdown);
        activeGroup = findViewById(R.id.group_active);
        details = findViewById(R.id.scroll_sos_details);
        allowSms = findViewById(R.id.btn_sos_allow_sms);
        people = findViewById(R.id.list_sos_people);

        findViewById(R.id.btn_sos_cancel).setOnClickListener(v -> SosService.cancel(this));
        findViewById(R.id.btn_sos_send_now).setOnClickListener(v -> SosService.sendNow(this));
        findViewById(R.id.btn_sos_call).setOnClickListener(v -> PhoneNumbers.dial(this, "999"));
        findViewById(R.id.btn_sos_share).setOnClickListener(v ->
                SmsFragment.shareOnWhatsApp(this, SosService.state().getValue().shareText));
        findViewById(R.id.btn_sos_stop).setOnClickListener(v -> confirmStop());
        allowSms.setOnClickListener(v -> allowSms());

        getOnBackPressedDispatcher().addCallback(this, duringCountdown);
        SosService.state().observe(this, this::show);
        VideoRecordingService.status().observe(this, this::showVideo);
        if (savedInstanceState == null) askForMissingPermissions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        SosService.refresh(this);
        SosState state = SosService.state().getValue();
        if (state.phase != Phase.IDLE && videoStartedFor != state.id) {
            videoStartedFor = state.id;
            VideoRecordingService.start(this);
        }
    }

    private void showOverLockScreen() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) return; // Set in the manifest.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    }

    /** Only what the alert itself cannot do without. */
    private void askForMissingPermissions() {
        List<String> missing = new ArrayList<>();
        if (!SmsGateway.isAllowed(this)) missing.add(Manifest.permission.SEND_SMS);
        if (!LocationFeed.isAllowed(this)) {
            missing.add(Manifest.permission.ACCESS_FINE_LOCATION);
            missing.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (!missing.isEmpty()) permissions.launch(missing.toArray(new String[0]));
    }

    private void show(SosState state) {
        if (state.phase == Phase.IDLE) {
            finish();
            return;
        }
        boolean isCountdown = state.phase == Phase.COUNTDOWN;
        duringCountdown.setEnabled(isCountdown);
        countdownGroup.setVisibility(isCountdown ? View.VISIBLE : View.GONE);
        activeGroup.setVisibility(isCountdown ? View.GONE : View.VISIBLE);
        countdown.setVisibility(isCountdown ? View.VISIBLE : View.GONE);
        details.setVisibility(isCountdown ? View.GONE : View.VISIBLE);
        setText(title, getString(isCountdown ? R.string.sos_sending_title : R.string.sos_active_title));

        if (state.people.isEmpty()) {
            setText(subtitle, getString(R.string.sos_no_contacts));
        } else if (isCountdown) {
            setText(subtitle, getString(R.string.sos_alerting, namesOf(state.people)));
        } else {
            setText(subtitle, getString(R.string.sos_alerted_count, state.alertedCount(), state.people.size()));
        }

        if (isCountdown) {
            countdown.setText(NumberFormat.getIntegerInstance(locale()).format(state.secondsLeft));
            return;
        }
        allowSms.setVisibility(state.needsSmsPermission() ? View.VISIBLE : View.GONE);
        showPeople(state.people);
        setText(locationText, locationOf(state));
        setText(liveText, getString(state.liveLink == SosState.LiveLink.ON ? R.string.sos_live_on
                : state.liveLink == SosState.LiveLink.FAILED ? R.string.sos_live_failed
                : R.string.sos_live_waiting));
    }

    private void showPeople(List<SosState.Person> list) {
        while (people.getChildCount() < list.size()) {
            getLayoutInflater().inflate(R.layout.item_sos_person, people);
        }
        while (people.getChildCount() > list.size()) people.removeViewAt(0);
        for (int i = 0; i < list.size(); i++) {
            View row = people.getChildAt(i);
            setText(row.findViewById(R.id.tv_person_name), list.get(i).name);
            setText(row.findViewById(R.id.tv_person_delivery), getString(textOf(list.get(i).delivery)));
        }
    }

    private static int textOf(SosState.Delivery delivery) {
        switch (delivery) {
            case SENDING: return R.string.delivery_sending;
            case SENT: return R.string.delivery_sent;
            case DELIVERED: return R.string.delivery_delivered;
            case RETRYING: return R.string.delivery_retrying;
            case NO_PERMISSION: return R.string.delivery_no_permission;
            default: return R.string.delivery_waiting;
        }
    }

    private String locationOf(SosState state) {
        if (state.location != null) {
            return getString(R.string.sos_location_found, Math.max(5, Math.round(state.location.accuracyMeters)),
                    new SimpleDateFormat("h:mm a", locale()).format(new Date(state.location.timeMs)));
        }
        boolean isPossible = LocationFeed.isAllowed(this) && LocationServiceChecker.isLocationServiceEnabled(this);
        return getString(isPossible ? R.string.sos_location_searching : R.string.sos_location_off);
    }

    /** The language chosen in the app, which also decides about the digits. */
    private Locale locale() {
        return getResources().getConfiguration().getLocales().get(0);
    }

    private void showVideo(VideoRecordingService.Status status) {
        setText(videoText, getString(status == VideoRecordingService.Status.RECORDING ? R.string.sos_video_recording
                : status == VideoRecordingService.Status.SAVED ? R.string.sos_video_saved
                : R.string.sos_video_off));
    }

    private static String namesOf(List<SosState.Person> people) {
        StringBuilder names = new StringBuilder();
        for (SosState.Person person : people) {
            if (names.length() > 0) names.append(", ");
            names.append(person.name);
        }
        return names.toString();
    }

    /** After two refusals Android no longer asks, so then the settings page is the only way. */
    private void allowSms() {
        if (shouldShowRequestPermissionRationale(Manifest.permission.SEND_SMS)) {
            permissions.launch(new String[]{Manifest.permission.SEND_SMS});
        } else {
            startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)));
        }
    }

    private void confirmStop() {
        if (SosPin.isSet(this)) {
            PinDialog.require(this, () -> SosService.stop(this));
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setMessage(R.string.sos_stop_question)
                .setPositiveButton(R.string.sos_stop, (dialog, which) -> SosService.stop(this))
                .setNegativeButton(R.string.sos_keep_going, null)
                .show();
    }

    /** Skips unchanged text, which a screen reader would otherwise read out every second. */
    private static void setText(TextView view, String text) {
        if (!text.contentEquals(view.getText())) view.setText(text);
    }
}
