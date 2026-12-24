package com.example.safetyapp;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.safetyapp.helper.EmergencyMessageHelper;
import com.example.safetyapp.helper.LocationServiceChecker;
import com.example.safetyapp.sos.LiveLocationSession;
import com.example.safetyapp.sos.SmsGateway;
import com.example.safetyapp.sos.SosStore;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/** Starts and stops location sharing. The sharing itself goes on in LocationTrackingService. */
public class LiveLocation extends BaseActivity {

    private static final int LOCATION_PERMISSION_CODE = 101;
    private static final int BACKGROUND_LOCATION_PERMISSION_CODE = 103;
    private static final int SMS_PERMISSION_CODE = 102;

    private Button btnShare;
    private Button btnStopSharing;
    private TextView tvStatus;
    private View statusDot;
    private View statusDotGlow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Setup layout with toolbar, back button, and no bottom nav
        setupLayout(R.layout.activity_live_location, "Live Location", true, R.id.nav_home, false);

        btnShare = findViewById(R.id.btnShareLocation);
        btnStopSharing = findViewById(R.id.btnStopSharing);
        tvStatus = findViewById(R.id.tvStatus);
        statusDot = findViewById(R.id.statusDot);
        statusDotGlow = findViewById(R.id.statusDotGlow);

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        LiveLocationSession.deleteOld(currentUser.getUid());

        btnShare.setOnClickListener(v -> {
            // Check location service before starting to share
            if (!LocationServiceChecker.isLocationServiceEnabled(this)) {
                LocationServiceChecker.showLocationServiceDialog(this);
            } else if (SosStore.get(this).contacts().isEmpty()) {
                Toast.makeText(this, R.string.message_no_contacts, Toast.LENGTH_LONG).show();
            } else {
                showMethodSelectionDialog();
            }
        });
        btnStopSharing.setOnClickListener(v -> {
            LocationTrackingService.stop(this);
            Toast.makeText(this, "Stopped sharing live location", Toast.LENGTH_SHORT).show();
        });

        // Sharing goes on when this screen is closed, so show what is really happening.
        LocationTrackingService.sharing().observe(this, this::showSharing);
    }

    private void showMethodSelectionDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Share Live Location")
                .setMessage("Choose how to send your live tracking link:")
                .setPositiveButton("SMS", (dialog, which) -> startLiveTrackingWithMethod("sms"))
                .setNegativeButton("WhatsApp", (dialog, which) -> startLiveTrackingWithMethod("whatsapp"))
                .show();
    }

    private void startLiveTrackingWithMethod(String method) {
        if (isMissing(Manifest.permission.ACCESS_FINE_LOCATION)) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_CODE);
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && isMissing(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},
                    BACKGROUND_LOCATION_PERMISSION_CODE);
            return;
        }
        if ("sms".equals(method) && !SmsGateway.isAllowed(this)) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.SEND_SMS},
                    SMS_PERMISSION_CODE);
            return;
        }

        String trackingUrl = LocationTrackingService.start(this);
        // Not the emergency message: sharing a trip home should not read like a call for help.
        new EmergencyMessageHelper(this).sendCustomMessage(method,
                getString(R.string.share_location_message, trackingUrl));
    }

    private boolean isMissing(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED;
    }

    private void showSharing(boolean isSharing) {
        btnShare.setEnabled(!isSharing);
        btnStopSharing.setEnabled(isSharing);
        tvStatus.setText(isSharing ? "Live tracking\nActive now" : "Ready to share\nTap the button to start");
        statusDot.setBackgroundResource(isSharing ? R.drawable.status_dot_active : R.drawable.status_dot_inactive);
        statusDotGlow.setBackgroundResource(isSharing ? R.drawable.status_dot_glow_active : R.drawable.status_dot_glow);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_CODE || requestCode == BACKGROUND_LOCATION_PERMISSION_CODE || requestCode == SMS_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (requestCode == BACKGROUND_LOCATION_PERMISSION_CODE) {
                    Toast.makeText(this, "Background location permission granted. Your location will be tracked even when app is minimized.", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "Permission granted, tap the button again.", Toast.LENGTH_SHORT).show();
                }
            } else {
                if (requestCode == BACKGROUND_LOCATION_PERMISSION_CODE) {
                    Toast.makeText(this, "Background location permission is required for continuous tracking", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "Permission denied", Toast.LENGTH_SHORT).show();
                }
            }
        }
    }
}
