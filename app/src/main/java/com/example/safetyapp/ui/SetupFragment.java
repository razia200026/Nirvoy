package com.example.safetyapp.ui;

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
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.sos.SosService;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Lists what the phone must allow for an SOS to work, with a reason and a button for each. Nothing
 * here is forced: the user can leave at any time and come back from Settings.
 */
public class SetupFragment extends Fragment {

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
    private int askedTitle;
    private boolean couldExplain;

    public SetupFragment() {
        super(R.layout.fragment_setup);
    }

    private static boolean has(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        items.clear();
        listItems();
        ViewGroup list = view.findViewById(R.id.list_setup);
        for (Item item : items) {
            item.row = getLayoutInflater().inflate(R.layout.item_setup, list, false);
            ((TextView) item.row.findViewById(R.id.tv_setup_title)).setText(item.title);
            ((TextView) item.row.findViewById(R.id.tv_setup_importance)).setText(item.importance);
            ((TextView) item.row.findViewById(R.id.tv_setup_reason)).setText(item.reason);
            View allow = item.row.findViewById(R.id.btn_setup_allow);
            allow.setOnClickListener(v -> {
                askedTitle = item.title;
                item.ask.run();
            });
            allow.setContentDescription(getString(R.string.setup_allow_item, getString(item.title)));
            list.addView(item.row);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        for (Item item : items) {
            boolean isAllowed = item.isAllowed.getAsBoolean();
            item.row.findViewById(R.id.btn_setup_allow).setVisibility(isAllowed ? View.GONE : View.VISIBLE);
            item.row.findViewById(R.id.tv_setup_allowed).setVisibility(isAllowed ? View.VISIBLE : View.GONE);
        }
        boolean isReady = true;
        for (Item item : items) {
            if (item.importance == R.string.setup_needed && !item.isAllowed.getAsBoolean()) isReady = false;
        }
        ((TextView) requireView().findViewById(R.id.tv_setup_intro))
                .setText(isReady ? R.string.setup_ready : R.string.setup_intro);
        SosService.refresh(requireContext());
    }

    private void listItems() {
        items.add(new Item(R.string.setup_sms, R.string.setup_sms_why, R.string.setup_needed,
                () -> has(requireContext(), Manifest.permission.SEND_SMS),
                () -> request(Manifest.permission.SEND_SMS)));
        items.add(new Item(R.string.setup_location, R.string.setup_location_why, R.string.setup_needed,
                () -> has(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION), this::requestLocation));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            items.add(new Item(R.string.setup_notifications, R.string.setup_notifications_why, R.string.setup_needed,
                    () -> has(requireContext(), Manifest.permission.POST_NOTIFICATIONS),
                    () -> request(Manifest.permission.POST_NOTIFICATIONS)));
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            items.add(new Item(R.string.setup_background, R.string.setup_background_why, R.string.setup_recommended,
                    () -> has(requireContext(), Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                    () -> {
                        // Android only offers "all the time" once normal location access is given.
                        if (has(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)) {
                            request(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
                        } else {
                            requestLocation();
                        }
                    }));
        }
        items.add(new Item(R.string.setup_overlay, R.string.setup_overlay_why, R.string.setup_recommended,
                () -> Settings.canDrawOverlays(requireContext()),
                () -> openSettings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            items.add(new Item(R.string.setup_full_screen, R.string.setup_full_screen_why, R.string.setup_recommended,
                    () -> requireContext().getSystemService(NotificationManager.class).canUseFullScreenIntent(),
                    () -> openSettings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)));
        }
        items.add(new Item(R.string.setup_battery, R.string.setup_battery_why, R.string.setup_recommended,
                () -> requireContext().getSystemService(PowerManager.class)
                        .isIgnoringBatteryOptimizations(requireContext().getPackageName()),
                this::requestUnrestrictedBattery));
        items.add(new Item(R.string.setup_video, R.string.setup_video_why, R.string.setup_optional,
                () -> has(requireContext(), Manifest.permission.CAMERA) && has(requireContext(), Manifest.permission.RECORD_AUDIO),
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
        // Android did not even show its question. Either the user refused for good, or the app does not come
        // from a store: since Android 15 such apps get no SMS until the user lifts the block in App info.
        if (asked != null && !has(requireContext(), asked) && !couldExplain && !shouldShowRequestPermissionRationale(asked)) {
            explainAppInfo();
        }
        asked = null;
    }

    private void explainAppInfo() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.setup_blocked)
                .setMessage(getString(R.string.setup_blocked_steps, getString(askedTitle)))
                .setPositiveButton(R.string.setup_open_app_info,
                        (dialog, which) -> openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void openSettings(String action) {
        Uri app = Uri.fromParts("package", requireContext().getPackageName(), null);
        try {
            startActivity(new Intent(action, app));
        } catch (ActivityNotFoundException e) { // Some phones lack the specific page.
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app));
        }
    }
}
