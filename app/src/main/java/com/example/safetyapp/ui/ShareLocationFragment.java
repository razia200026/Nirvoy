package com.example.safetyapp.ui;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.safetyapp.LocationTrackingService;
import com.example.safetyapp.R;
import com.example.safetyapp.helper.LocationServiceChecker;
import com.example.safetyapp.sos.LiveLocationSession;
import com.example.safetyapp.sos.LocationFeed;
import com.example.safetyapp.sos.SosStore;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.function.Consumer;

/** Shares the location on a live map. That goes on in LocationTrackingService when this is closed. */
public class ShareLocationFragment extends SmsFragment {

    private Consumer<String> afterPermission;
    private final ActivityResultLauncher<String[]> permission = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), granted -> {
                if (LocationFeed.isAllowed(requireContext()) && afterPermission != null) share(afterPermission);
                else show(R.string.share_no_location);
                afterPermission = null;
            });

    public ShareLocationFragment() {
        super(R.layout.fragment_share_location);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) LiveLocationSession.deleteOld(user.getUid());

        TextView status = view.findViewById(R.id.tv_share_status);
        View stop = view.findViewById(R.id.btn_share_stop);
        LocationTrackingService.link().observe(getViewLifecycleOwner(), link -> {
            status.setText(link == null ? R.string.share_off : R.string.share_on);
            status.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    link == null ? R.drawable.icon_location : R.drawable.icon_check, 0, 0, 0);
            stop.setVisibility(link == null ? View.GONE : View.VISIBLE);
        });
        stop.setOnClickListener(v -> LocationTrackingService.stop(requireContext()));
        view.findViewById(R.id.btn_share_sms).setOnClickListener(v -> {
            if (SosStore.get(requireContext()).contacts().isEmpty()) show(R.string.message_no_contacts);
            else share(text -> sendSms(SosStore.get(requireContext()).contacts(), text, null));
        });
        view.findViewById(R.id.btn_share_whatsapp).setOnClickListener(v ->
                share(text -> shareOnWhatsApp(requireContext(), text)));
    }

    /** Starts sharing, or uses the link of the sharing that is already going on. */
    private void share(Consumer<String> send) {
        if (!LocationFeed.isAllowed(requireContext())) {
            afterPermission = send;
            permission.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
            return;
        }
        if (!LocationServiceChecker.isLocationServiceEnabled(requireContext())) {
            show(R.string.share_turn_on_location);
            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            return;
        }
        String link = LocationTrackingService.link().getValue();
        if (link == null) link = LocationTrackingService.start(requireContext());
        send.accept(getString(R.string.share_location_message, link));
    }

    private void show(int message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
    }
}
