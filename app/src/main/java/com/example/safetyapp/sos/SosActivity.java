package com.example.safetyapp.sos;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

import com.example.safetyapp.LanguageActivity;
import com.example.safetyapp.R;
import com.example.safetyapp.VideoRecordingService;
import com.example.safetyapp.helper.EmergencyNumbers;
import com.example.safetyapp.helper.LocationServiceChecker;
import com.example.safetyapp.helper.Names;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.helper.Share;
import com.example.safetyapp.helper.Times;
import com.example.safetyapp.sos.SosState.CallStatus;
import com.example.safetyapp.sos.SosState.Phase;
import com.example.safetyapp.ui.Insets;
import com.example.safetyapp.ui.PinDialog;
import com.example.safetyapp.ui.WindowSize;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Shows the running SOS, also over the lock screen. The SOS itself runs in {@link SosService}. */
public class SosActivity extends LanguageActivity {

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

    private EmergencyNumbers numbers;
    private CircularProgressIndicator ring;
    private TextView countdown;
    private TextView title;
    private TextView subtitle;
    private TextView address;
    private TextView locationText;
    private TextView callsText;
    private TextView liveText;
    private TextView videoText;
    private ImageView done;
    private View spinner;
    private View countdownGroup;
    private View details;
    private View callsGroup;
    private View allowSms;
    private View stop;
    private MaterialButton callsButton;
    private ViewGroup people;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        showOverLockScreen();
        setContentView(R.layout.activity_sos);
        Insets.pad(findViewById(R.id.sos_root));
        countdownGroup = findViewById(R.id.group_countdown);
        ring = findViewById(R.id.progress_countdown);
        countdown = findViewById(R.id.tv_sos_countdown);
        details = findViewById(R.id.scroll_sos);
        done = findViewById(R.id.img_sos_done);
        spinner = findViewById(R.id.progress_sos);
        title = findViewById(R.id.tv_sos_title);
        subtitle = findViewById(R.id.tv_sos_subtitle);
        allowSms = findViewById(R.id.btn_sos_allow_sms);
        address = findViewById(R.id.tv_sos_address);
        locationText = findViewById(R.id.tv_sos_location);
        people = findViewById(R.id.list_sos_people);
        callsGroup = findViewById(R.id.group_calls);
        callsText = findViewById(R.id.tv_sos_calls);
        callsButton = findViewById(R.id.btn_sos_calls);
        liveText = findViewById(R.id.tv_sos_live);
        videoText = findViewById(R.id.tv_sos_video);
        stop = findViewById(R.id.btn_sos_stop);

        findViewById(R.id.btn_sos_cancel).setOnClickListener(v -> SosService.cancel(this));
        findViewById(R.id.btn_sos_send_now).setOnClickListener(v -> SosService.sendNow(this));
        findViewById(R.id.btn_sos_share).setOnClickListener(v ->
                Share.withAnotherApp(this, SosService.state().getValue().shareText));
        allowSms.setOnClickListener(v -> allowSms());
        stop.setOnClickListener(v -> askToStop());
        setUpEmergencyCalls();
        fitRing(findViewById(R.id.frame_countdown));
        if (WindowSize.isLow(this)) saveHeight();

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

    /** The ring takes the room that the texts and buttons leave, up to its normal size. */
    private void fitRing(View frame) {
        int normal = getResources().getDimensionPixelSize(R.dimen.sos_countdown);
        frame.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int size = Math.min(normal, Math.min(right - left, bottom - top));
            if (size <= 0 || size == countdown.getLayoutParams().width) return;
            view.post(() -> { // Android ignores changes that are made while it arranges the screen.
                ring.setIndicatorSize(size);
                ViewGroup.LayoutParams params = countdown.getLayoutParams();
                params.width = size;
                params.height = size;
                countdown.setLayoutParams(params);
            });
        });
    }

    /** On its side or in a split screen: the texts and buttons matter more than the picture on top. */
    private void saveHeight() {
        findViewById(R.id.badge_sos).setVisibility(View.GONE);
        LinearLayout buttons = findViewById(R.id.group_countdown_buttons);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        findViewById(R.id.btn_sos_send_now).getLayoutParams().height = ViewGroup.LayoutParams.MATCH_PARENT;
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

    private void setUpEmergencyCalls() {
        numbers = EmergencyNumbers.here(this);
        MaterialButton main = findViewById(R.id.btn_sos_call);
        main.setText(numbers.isPoliceOnly() ? getString(R.string.number_with_name, getString(R.string.number_police), numbers.main)
                : getString(R.string.call_number, numbers.main));
        main.setOnClickListener(v -> callForHelp(numbers.main));
        MaterialButton ambulance = findViewById(R.id.btn_sos_ambulance);
        ambulance.setVisibility(numbers.isPoliceOnly() ? View.VISIBLE : View.GONE);
        ambulance.setText(getString(R.string.number_with_name, getString(R.string.number_ambulance), numbers.ambulance));
        ambulance.setOnClickListener(v -> callForHelp(numbers.ambulance));
    }

    /** The app must not start a call of its own while the user talks to the police. */
    private void callForHelp(String number) {
        SosService.stopCalls(this);
        PhoneNumbers.dial(this, number);
    }

    private void show(SosState state) {
        if (state.phase == Phase.IDLE) {
            finish();
            return;
        }
        boolean isCountdown = state.phase == Phase.COUNTDOWN;
        duringCountdown.setEnabled(isCountdown);
        countdownGroup.setVisibility(isCountdown ? View.VISIBLE : View.GONE);
        details.setVisibility(isCountdown ? View.GONE : View.VISIBLE);
        stop.setVisibility(isCountdown ? View.GONE : View.VISIBLE);
        if (isCountdown) {
            showCountdown(state);
        } else {
            showHeading(state);
            showPlace(state);
            showPeople(state.people);
            showCalls(state.calls);
            setText(liveText, getString(state.liveLink == SosState.LiveLink.ON ? R.string.sos_live_on
                    : state.liveLink == SosState.LiveLink.FAILED ? R.string.sos_live_failed
                    : R.string.sos_live_waiting));
        }
    }

    private void showCountdown(SosState state) {
        setText(findViewById(R.id.tv_countdown_people), state.people.isEmpty()
                ? getString(R.string.sos_no_contacts, numbers.main)
                : getString(R.string.sos_countdown_people, Names.join(this, namesOf(state.people))));
        String left = NumberFormat.getIntegerInstance(getResources().getConfiguration().getLocales().get(0))
                .format(state.secondsLeft);
        if (left.contentEquals(countdown.getText())) return;
        countdown.setText(left);
        int whole = Math.max(state.secondsLeft, SosStore.get(this).countdownSeconds());
        ring.setMax(whole * 1000);
        ObjectAnimator animation = ObjectAnimator.ofInt(ring, "progress",
                state.secondsLeft * 1000, Math.max(0, state.secondsLeft - 1) * 1000);
        animation.setInterpolator(new LinearInterpolator());
        animation.setDuration(1000).start();
    }

    private void showHeading(SosState state) {
        int all = state.people.size();
        int alerted = state.alertedCount();
        boolean isBlocked = state.needsSmsPermission();
        boolean isSending = all > 0 && alerted == 0 && !isBlocked;
        spinner.setVisibility(isSending ? View.VISIBLE : View.GONE);
        done.setVisibility(isSending ? View.GONE : View.VISIBLE);
        done.setImageResource(alerted > 0 ? R.drawable.icon_check : R.drawable.icon_warning);
        allowSms.setVisibility(isBlocked ? View.VISIBLE : View.GONE);
        if (all == 0) {
            setText(title, getString(R.string.sos_active_title));
            setText(subtitle, getString(R.string.sos_no_contacts, numbers.main));
            return;
        }
        String names = Names.join(this, namesOf(state.people));
        setText(title, isBlocked ? getString(R.string.sos_blocked)
                : isSending ? getString(R.string.sos_alerting, names)
                : all == 1 ? getString(R.string.sos_sent_to, names)
                : alerted == all ? getString(R.string.sos_sent_to_all, all)
                : getString(R.string.sos_sent_to_some, alerted, all));
        setText(subtitle, getString(R.string.sos_since, Times.clock(this, state.id)));
    }

    /** Written so that the user can read it out on the phone. */
    private void showPlace(SosState state) {
        SosLocation place = state.location;
        if (place == null) {
            boolean isPossible = LocationFeed.isAllowed(this) && LocationServiceChecker.isLocationServiceEnabled(this);
            setText(address, getString(isPossible ? R.string.sos_location_searching : R.string.sos_location_off));
            locationText.setVisibility(View.GONE);
            return;
        }
        setText(address, state.address != null ? state.address
                : String.format(Locale.US, "%.5f, %.5f", place.latitude, place.longitude));
        String time = Times.clock(this, place.timeMs);
        String howGood = place.isFresh(System.currentTimeMillis())
                ? getString(R.string.sos_location_found, Math.max(5, Math.round(place.accuracyMeters)), time)
                : getString(R.string.sos_location_last, time);
        setText(locationText, howGood + "\n" + getString(R.string.sos_location_read, numbers.main));
        locationText.setVisibility(View.VISIBLE);
    }

    private void showPeople(List<SosState.Person> list) {
        while (people.getChildCount() < list.size()) {
            getLayoutInflater().inflate(R.layout.item_sos_person, people);
        }
        while (people.getChildCount() > list.size()) people.removeViewAt(0);
        for (int i = 0; i < list.size(); i++) {
            SosState.Person person = list.get(i);
            View row = people.getChildAt(i);
            String status = getString(textOf(person.delivery));
            if (person.calls > 0) {
                status += " · " + getResources().getQuantityString(R.plurals.sos_called, person.calls, person.calls);
            }
            setText(row.findViewById(R.id.tv_person_name), person.name);
            setText(row.findViewById(R.id.tv_person_delivery), status);
            row.findViewById(R.id.img_person_done).setVisibility(person.isAlerted() ? View.VISIBLE : View.INVISIBLE);
            View call = row.findViewById(R.id.btn_person_call);
            call.setContentDescription(getString(R.string.call_person, person.name));
            call.setOnClickListener(v -> PhoneCalls.callOrDial(this, person.phone));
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

    private void showCalls(SosState.Calls calls) {
        callsGroup.setVisibility(calls.status == CallStatus.OFF ? View.GONE : View.VISIBLE);
        boolean isGoingOn = calls.status == CallStatus.WAITING || calls.status == CallStatus.CALLING;
        switch (calls.status) {
            case WAITING:
                setText(callsText, getResources().getQuantityString(R.plurals.sos_calls_next,
                        calls.secondsLeft, calls.name, calls.secondsLeft));
                break;
            case CALLING:
                setText(callsText, getString(R.string.sos_calls_now, calls.name));
                break;
            case STOPPED:
                setText(callsText, getString(R.string.sos_calls_stopped));
                break;
            default:
                setText(callsText, getString(R.string.sos_calls_done));
        }
        callsButton.setText(isGoingOn ? R.string.sos_calls_stop : R.string.sos_calls_start);
        callsButton.setOnClickListener(v -> {
            if (isGoingOn) SosService.stopCalls(this);
            else SosService.callContacts(this);
        });
    }

    private void showVideo(VideoRecordingService.Status status) {
        setText(videoText, getString(status == VideoRecordingService.Status.RECORDING ? R.string.sos_video_recording
                : status == VideoRecordingService.Status.SAVED ? R.string.sos_video_saved
                : R.string.sos_video_off));
    }

    private static List<String> namesOf(List<SosState.Person> people) {
        List<String> names = new ArrayList<>();
        for (SosState.Person person : people) names.add(person.name);
        return names;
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

    private void askToStop() {
        if (SosPin.isSet(this)) PinDialog.require(normalColours(), this::askHowToStop);
        else askHowToStop();
    }

    private void askHowToStop() {
        MaterialAlertDialogBuilder question = new MaterialAlertDialogBuilder(normalColours())
                .setTitle(R.string.sos_stop_question)
                .setNegativeButton(R.string.sos_keep_going, null);
        if (SosService.state().getValue().alertedCount() == 0) { // Nobody needs to hear that it is over.
            question.setMessage(R.string.sos_stop_quiet)
                    .setPositiveButton(R.string.sos_stop, (dialog, which) -> SosService.stop(this, false));
        } else {
            question.setMessage(R.string.sos_stop_tell)
                    .setPositiveButton(R.string.sos_stop_and_tell, (dialog, which) -> SosService.stop(this, true))
                    .setNeutralButton(R.string.sos_stop_only, (dialog, which) -> SosService.stop(this, false));
        }
        question.show();
    }

    /** For dialogs. White on red is only for the screen itself. */
    private Context normalColours() {
        return new ContextThemeWrapper(this, R.style.Theme_SafetyApp);
    }

    /** Skips unchanged text, which a screen reader would otherwise read out every second. */
    private static void setText(TextView view, String text) {
        if (!text.contentEquals(view.getText())) view.setText(text);
    }
}
