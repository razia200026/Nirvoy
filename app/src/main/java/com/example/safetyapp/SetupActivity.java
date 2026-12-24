package com.example.safetyapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.safetyapp.sos.SosService;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Lists what the phone must allow for an SOS to work, with a reason and a button for each. Nothing
 * here is forced: the user can leave at any time and come back from Settings.
 */
public class SetupActivity extends BaseActivity {

    private static final class Item {
        final int title;
        final int reason;
        final int importance;
        final BooleanSupplier isAllowed;
        final Runnable ask;
        View row;

        Item(int title, int reason, int importance, BooleanSupplier isAllowed, Runnable ask) {
            this.title = title;
            this.reason = reason;
            this.importance = importance;
            this.isAllowed = isAllowed;
            this.ask = ask;
        }
    }

    private final List<Item> items = new ArrayList<>();
    private final ActivityResultLauncher<String[]> permissions = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> onAnswer());
    private String asked;
    private boolean couldExplain;

    /** True when an SOS can reach the contacts, say where the user is, and be cancelled. */
    public static boolean isReady(Context context) {
        return has(context, Manifest.permission.SEND_SMS)
                && has(context, Manifest.permission.ACCESS_FINE_LOCATION)
                && (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || has(context, Manifest.permission.POST_NOTIFICATIONS));
    }

    private static boolean has(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupLayout(R.layout.activity_setup, getString(R.string.setup_title), true, R.id.nav_home, false);
        listItems();
        ViewGroup list = findViewById(R.id.list_setup);
        for (Item item : items) {
            item.row = getLayoutInflater().inflate(R.layout.item_setup, list, false);
            ((TextView) item.row.findViewById(R.id.tv_setup_title)).setText(item.title);
            ((TextView) item.row.findViewById(R.id.tv_setup_importance)).setText(item.importance);
            ((TextView) item.row.findViewById(R.id.tv_setup_reason)).setText(item.reason);
            View allow = item.row.findViewById(R.id.btn_setup_allow);
            allow.setOnClickListener(v -> item.ask.run());
            allow.setContentDescription(getString(R.string.setup_allow_item, getString(item.title)));
            list.addView(item.row);
        }
        findViewById(R.id.btn_setup_done).setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        for (Item item : items) {
            boolean isAllowed = item.isAllowed.getAsBoolean();
            item.row.findViewById(R.id.btn_setup_allow).setVisibility(isAllowed ? View.GONE : View.VISIBLE);
            item.row.findViewById(R.id.tv_setup_allowed).setVisibility(isAllowed ? View.VISIBLE : View.GONE);
        }
        ((TextView) findViewById(R.id.tv_setup_intro))
                .setText(isReady(this) ? R.string.setup_ready : R.string.setup_intro);
        SosService.refresh(this);
    }

    private void listItems() {
        items.add(new Item(R.string.setup_sms, R.string.setup_sms_why, R.string.setup_needed,
                () -> has(this, Manifest.permission.SEND_SMS),
                () -> request(Manifest.permission.SEND_SMS)));
        items.add(new Item(R.string.setup_location, R.string.setup_location_why, R.string.setup_needed,
                () -> has(this, Manifest.permission.ACCESS_FINE_LOCATION), this::requestLocation));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            items.add(new Item(R.string.setup_notifications, R.string.setup_notifications_why, R.string.setup_needed,
                    () -> has(this, Manifest.permission.POST_NOTIFICATIONS),
                    () -> request(Manifest.permission.POST_NOTIFICATIONS)));
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            items.add(new Item(R.string.setup_background, R.string.setup_background_why, R.string.setup_recommended,
                    () -> has(this, Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                    () -> {
                        // Android only offers "all the time" once normal location access is given.
                        if (has(this, Manifest.permission.ACCESS_FINE_LOCATION)) {
                            request(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
                        } else {
                            requestLocation();
                        }
                    }));
        }
        items.add(new Item(R.string.setup_overlay, R.string.setup_overlay_why, R.string.setup_recommended,
                () -> Settings.canDrawOverlays(this),
                () -> openSettings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            items.add(new Item(R.string.setup_full_screen, R.string.setup_full_screen_why, R.string.setup_recommended,
                    () -> getSystemService(NotificationManager.class).canUseFullScreenIntent(),
                    () -> openSettings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)));
        }
        items.add(new Item(R.string.setup_battery, R.string.setup_battery_why, R.string.setup_recommended,
                () -> getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()),
                this::requestUnrestrictedBattery));
        items.add(new Item(R.string.setup_video, R.string.setup_video_why, R.string.setup_optional,
                () -> has(this, Manifest.permission.CAMERA) && has(this, Manifest.permission.RECORD_AUDIO),
                () -> request(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)));
    }

    private void requestLocation() {
        request(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    @SuppressLint("BatteryLife") // Protection has to keep running for as long as the user wants it.
    private void requestUnrestrictedBattery() {
        openSettings(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
    }

    private void request(String... wanted) {
        asked = wanted[0];
        couldExplain = shouldShowRequestPermissionRationale(asked);
        permissions.launch(wanted);
    }

    private void onAnswer() {
        // Refused for good: Android did not even show its question. Only its settings page helps.
        if (asked != null && !has(this, asked) && !couldExplain && !shouldShowRequestPermissionRationale(asked)) {
            openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        }
        asked = null;
    }

    private void openSettings(String action) {
        Uri app = Uri.fromParts("package", getPackageName(), null);
        try {
            startActivity(new Intent(action, app));
        } catch (ActivityNotFoundException e) { // Some phones lack the specific page.
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app));
        }
    }
}
