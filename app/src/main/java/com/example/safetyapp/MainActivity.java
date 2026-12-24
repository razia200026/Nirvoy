package com.example.safetyapp;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.lifecycle.Lifecycle;

import com.google.android.material.navigation.NavigationView;

import com.example.safetyapp.helper.LocationServiceChecker;
import com.example.safetyapp.sos.LocationFeed;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosState;
import com.example.safetyapp.sos.SosSync;
import com.example.safetyapp.sos.SosTrigger;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class MainActivity extends BaseActivity {

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private View pulseView;
    private View pulseRing;
    private Animation pulseAnimation;
    private Animation pulseRedAnimation;
    private boolean isSOSActive = false;

    private static final int REQ_CAMERA_PERMISSION = 1002;
    private static final String SETUP_SHOWN = "setup_shown";

    private SosSync sosSync;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        pulseView = findViewById(R.id.pulse_view);
        pulseRing = findViewById(R.id.pulse_ring);

        FrameLayout startShakeButton = findViewById(R.id.btn_sos);
        pulseAnimation = AnimationUtils.loadAnimation(this, R.anim.pulse);
        pulseRedAnimation = AnimationUtils.loadAnimation(this, R.anim.pulse_red);
        sosSync = new SosSync(this);

        // SOS Button click: starts the countdown, or reopens a running SOS
        startShakeButton.setOnClickListener(v -> SosService.trigger(this, SosTrigger.BUTTON));
        SosService.state().observe(this, state -> {
            if (state.phase == SosState.Phase.IDLE) stopRedPulsing();
            else startRedPulsing();
        });

        // Drawer setup
        drawerLayout = findViewById(R.id.drawer_layout);
        navigationView = findViewById(R.id.nav_view);

        // Menu button to open drawer
        ImageButton btnMenu = findViewById(R.id.btn_menu);
        btnMenu.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));

        View headerView = navigationView.getHeaderView(0);
        ImageView navProfileImage = headerView.findViewById(R.id.nav_profile_image);

        // Make profile image clickable to change picture
        navProfileImage.setOnClickListener(v -> {
            // Open image picker or profile activity
            startActivity(new Intent(this, ProfileActivity.class));
        });

        // Navigation drawer item click
        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.nav_drawer_profile) {
                startActivity(new Intent(this, ProfileActivity.class));
            } else if (id == R.id.nav_drawer_settings) {
                startActivity(new Intent(this, SettingsActivity.class));
            } else if (id == R.id.nav_drawer_logout) {
                mAuth.signOut();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                finish();
            }

            drawerLayout.closeDrawer(GravityCompat.START);
            return true;
        });

        // Navigation Buttons
        findViewById(R.id.btn_save_contatcs).setOnClickListener(v -> startActivity(new Intent(this, SaveSMSActivity.class)));
        findViewById(R.id.btn_ai_voice).setOnClickListener(v -> startActivity(new Intent(this, AIVoiceActivity.class)));
        findViewById(R.id.btn_share_location).setOnClickListener(v -> startActivity(new Intent(this, LiveLocation.class)));
        findViewById(R.id.btn_emergency_mode).setOnClickListener(v -> startActivity(new Intent(this, InCaseEmergencyActivity.class)));
        findViewById(R.id.btn_safe_zone).setOnClickListener(v -> startActivity(new Intent(this, SafeZoneActivity.class)));

        // Video Recording button - 60-second background recording
        findViewById(R.id.btn_alert).setOnClickListener(v -> {
            if (VideoRecordingService.start(this)) {
                Toast.makeText(this, "Starting 60-second video recording...", Toast.LENGTH_SHORT).show();
            } else {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERMISSION);
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (mAuth.getCurrentUser() == null) return; // BaseActivity opens the login screen.
        sosSync.start(mAuth.getCurrentUser());
        SosService.refresh(this);
        LocationFeed.remember(this);

        SharedPreferences settings = getSharedPreferences(SosService.SETTINGS, MODE_PRIVATE);
        // Offered once. After that the notification says so if something essential is missing.
        if (!SetupActivity.isReady(this) && !settings.getBoolean(SETUP_SHOWN, false)) {
            settings.edit().putBoolean(SETUP_SHOWN, true).apply();
            startActivity(new Intent(this, SetupActivity.class));
        }

        boolean voiceEnabled = settings.getBoolean("voice_detection", false);
        findViewById(R.id.btn_ai_voice).setVisibility(voiceEnabled ? View.VISIBLE : View.GONE);
        if (voiceEnabled) VoiceDetectionService.start(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        sosSync.stop();
    }

    private void startRedPulsing() {
        if (!isSOSActive) {
            isSOSActive = true;
            pulseView.startAnimation(pulseRedAnimation);
            pulseRing.startAnimation(pulseRedAnimation);
        }
    }

    private void stopRedPulsing() {
        if (isSOSActive) {
            isSOSActive = false;
            pulseView.clearAnimation();
            pulseRing.clearAnimation();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Check if location service is enabled when app resumes
        checkLocationServiceStatus();

        // Background service handles all shake detection
        // No in-app shake detection needed

        showUserInDrawer();
    }

    private void showUserInDrawer() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;
        View header = navigationView.getHeaderView(0);
        ImageView photo = header.findViewById(R.id.nav_profile_image);
        TextView name = header.findViewById(R.id.nav_user_name);
        ((TextView) header.findViewById(R.id.nav_user_email)).setText(user.getEmail());

        FirebaseDatabase.getInstance().getReference("Users").child(user.getUid())
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot details) {
                        String stored = UserProfile.valueOf(details, "name");
                        if (stored.isEmpty()) stored = UserProfile.real(user.getDisplayName());
                        name.setText(stored.isEmpty() ? getString(R.string.profile_add_name) : stored);
                        photo.setImageResource(R.drawable.ic_profile);
                        try {
                            byte[] image = Base64.decode(UserProfile.valueOf(details, "photoBase64"), Base64.DEFAULT);
                            Bitmap bitmap = BitmapFactory.decodeByteArray(image, 0, image.length);
                            if (bitmap != null) photo.setImageBitmap(bitmap);
                        } catch (IllegalArgumentException e) {
                            // Not an image. The default stays.
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        // Keep what is shown.
                    }
                });
    }

    private void checkLocationServiceStatus() {
        // Check if location service is enabled
        if (!LocationServiceChecker.isLocationServiceEnabled(this)) {
            // Show a non-intrusive toast first
            Toast.makeText(this, "Location service is disabled. Some features may not work.", Toast.LENGTH_SHORT).show();

            // Optionally show dialog after a delay to not interrupt user flow
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                // By now the user may have gone elsewhere, or logged out.
                if (getLifecycle().getCurrentState() == Lifecycle.State.RESUMED
                        && !LocationServiceChecker.isLocationServiceEnabled(this)) {
                    LocationServiceChecker.showLocationServiceDialog(this);
                }
            }, 2000);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA_PERMISSION) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) VideoRecordingService.start(this);
            else Toast.makeText(this, R.string.video_needs_camera, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }
}
