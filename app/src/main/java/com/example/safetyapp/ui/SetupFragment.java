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
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.PhoneMaker;
import com.example.safetyapp.sos.PhoneCalls;
import com.example.safetyapp.sos.SosService;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Lists what the phone must allow for an SOS to work, with a reason and a button for each. Nothing
 * here is forced: the user can leave at any time and come back from Settings.
 */
public class SetupFragment extends Fragment {

    private static final class Item {
        final int icon;
        final String title;
        final int reason;
        final BooleanSupplier isAllowed;
        final Runnable ask;
        View row;

        Item(int icon, String title, int reason, BooleanSupplier isAllowed, Runnable ask) {
            this.icon = icon;
            this.title = title;
            this.reason = reason;
            this.isAllowed = isAllowed;
            this.ask = ask;
        }
    }

    private final List<Item> needed = new ArrayList<>();
    private final List<Item> recommended = new ArrayList<>();
    private final List<Item> optional = new ArrayList<>();
    private final ActivityResultLauncher<String[]> permissions = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> onAnswer());
    private String asked;
    private String askedTitle;
    private boolean couldExplain;

    public SetupFragment() {
        super(R.layout.fragment_setup);
    }

    private boolean has(String... wanted) {
        for (String permission : wanted) {
            if (ContextCompat.checkSelfPermission(requireContext(), permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        needed.clear();
        recommended.clear();
        optional.clear();
        listItems();
        ViewGroup list = view.findViewById(R.id.list_setup);
        addGroup(list, R.string.setup_needed, needed);
        addGroup(list, R.string.setup_recommended, recommended);
        addGroup(list, R.string.setup_optional, optional);
        view.findViewById(R.id.btn_setup_all).setOnClickListener(v -> requestAllNeeded());
    }

    private void addGroup(ViewGroup list, int name, List<Item> items) {
        View group = getLayoutInflater().inflate(R.layout.item_setup_group, list, false);
        ((TextView) group.findViewById(R.id.tv_setup_group)).setText(name);
        ViewGroup rows = group.findViewById(R.id.list_setup_group);
        for (Item item : items) {
            item.row = getLayoutInflater().inflate(R.layout.item_setup, rows, false);
            ((ImageView) item.row.findViewById(R.id.img_setup)).setImageResource(item.icon);
            ((TextView) item.row.findViewById(R.id.tv_setup_title)).setText(item.title);
            ((TextView) item.row.findViewById(R.id.tv_setup_reason)).setText(item.reason);
            MaterialButton allow = item.row.findViewById(R.id.btn_setup_allow);
            if (item.reason == R.string.setup_phone_why) allow.setText(R.string.setup_show);
            allow.setContentDescription(getString(R.string.setup_allow_item, item.title));
            allow.setOnClickListener(v -> {
                askedTitle = item.title;
                item.ask.run();
            });
            WindowSize.stackIfNarrow(allow, R.id.group_setup_texts);
            rows.addView(item.row);
        }
        list.addView(group);
    }

    @Override
    public void onResume() {
        super.onResume();
        int missing = showAllowed(needed);
        showAllowed(recommended);
        showAllowed(optional);
        ((TextView) requireView().findViewById(R.id.tv_setup_intro))
                .setText(missing == 0 ? R.string.setup_ready : R.string.setup_intro);
        requireView().findViewById(R.id.btn_setup_all).setVisibility(missing > 1 ? View.VISIBLE : View.GONE);
        SosService.refresh(requireContext());
    }

    /** @return how many are missing */
    private static int showAllowed(List<Item> items) {
        int missing = 0;
        for (Item item : items) {
            boolean isAllowed = item.isAllowed.getAsBoolean();
            item.row.findViewById(R.id.btn_setup_allow).setVisibility(isAllowed ? View.GONE : View.VISIBLE);
            item.row.findViewById(R.id.img_setup_allowed).setVisibility(isAllowed ? View.VISIBLE : View.GONE);
            if (!isAllowed) missing++;
        }
        return missing;
    }

    private void listItems() {
        Context context = requireContext();
        needed.add(new Item(R.drawable.icon_sms, getString(R.string.setup_sms), R.string.setup_sms_why,
                () -> has(Manifest.permission.SEND_SMS), () -> request(Manifest.permission.SEND_SMS)));
        needed.add(new Item(R.drawable.icon_location, getString(R.string.setup_location), R.string.setup_location_why,
                () -> has(Manifest.permission.ACCESS_FINE_LOCATION), this::requestLocation));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(new Item(R.drawable.icon_notifications, getString(R.string.setup_notifications),
                    R.string.setup_notifications_why, () -> has(Manifest.permission.POST_NOTIFICATIONS),
                    () -> request(Manifest.permission.POST_NOTIFICATIONS)));
        }

        if (PhoneCalls.isPossible(context)) {
            recommended.add(new Item(R.drawable.icon_calling, getString(R.string.setup_calls), R.string.setup_calls_why,
                    () -> PhoneCalls.isAllowed(context), () -> request(PhoneCalls.PERMISSIONS)));
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            recommended.add(new Item(R.drawable.icon_my_location, getString(R.string.setup_background),
                    R.string.setup_background_why, () -> has(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                    this::requestBackgroundLocation));
        }
        recommended.add(new Item(R.drawable.icon_battery, getString(R.string.setup_battery), R.string.setup_battery_why,
                () -> context.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(context.getPackageName()),
                this::requestUnrestrictedBattery));
        PhoneMaker maker = PhoneMaker.ofThisPhone();
        if (maker != null) {
            recommended.add(new Item(R.drawable.icon_phone, getString(R.string.setup_phone, maker.name),
                    R.string.setup_phone_why, () -> PhoneMaker.isDone(context), () -> Screen.PHONE_GUIDE.open(context)));
        }
        recommended.add(new Item(R.drawable.icon_layers, getString(R.string.setup_overlay), R.string.setup_overlay_why,
                () -> Settings.canDrawOverlays(context), () -> openSettings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            recommended.add(new Item(R.drawable.icon_fullscreen, getString(R.string.setup_full_screen),
                    R.string.setup_full_screen_why,
                    () -> context.getSystemService(NotificationManager.class).canUseFullScreenIntent(),
                    () -> openSettings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)));
        }

        optional.add(new Item(R.drawable.icon_video, getString(R.string.setup_video), R.string.setup_video_why,
                () -> has(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
                () -> request(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)));
    }

    /** One after the other, without going back to the list. */
    private void requestAllNeeded() {
        List<String> all = new ArrayList<>(Arrays.asList(Manifest.permission.SEND_SMS,
                Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) all.add(Manifest.permission.POST_NOTIFICATIONS);
        askedTitle = getString(R.string.setup_sms);
        request(all.toArray(new String[0]));
    }

    private void requestLocation() {
        request(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    /**
     * Google Play wants this explanation right before Android's own question. Android only offers "all
     * the time" once normal location access is given.
     */
    private void requestBackgroundLocation() {
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestLocation();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.background_title)
                .setMessage(R.string.background_text)
                .setPositiveButton(R.string.background_go_on, (dialog, which) ->
                        request(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
                .setNegativeButton(R.string.background_no, null)
                .show();
    }

    @SuppressLint("BatteryLife") // Google allows this for safety apps: the protection has to keep running.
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
        if (asked != null && !has(asked) && !couldExplain && !shouldShowRequestPermissionRationale(asked)) {
            explainAppInfo();
        }
        asked = null;
    }

    private void explainAppInfo() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.setup_blocked)
                .setMessage(getString(R.string.setup_blocked_steps, askedTitle))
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
