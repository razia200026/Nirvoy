package com.example.safetyapp;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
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
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.google.android.material.navigation.NavigationView;

import com.example.safetyapp.helper.LocationServiceChecker;
import com.example.safetyapp.sos.LocationFeed;
import com.example.safetyapp.sos.SmsGateway;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosState;
import com.example.safetyapp.sos.SosSync;
import com.example.safetyapp.sos.SosTrigger;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends BaseActivity {

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private View pulseView;
    private View pulseRing;
    private Animation pulseAnimation;
    private Animation pulseRedAnimation;
    private boolean isSOSActive = false;

    private static final int REQ_ALERT_PERMISSIONS = 1001;
    private static final int REQ_CAMERA_PERMISSION = 1002;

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
        requestAlertPermissions();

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

        // Set user info in nav header
        View headerView = navigationView.getHeaderView(0);
        TextView navUserName = headerView.findViewById(R.id.nav_user_name);
        TextView navUserEmail = headerView.findViewById(R.id.nav_user_email);
        ImageView navProfileImage = headerView.findViewById(R.id.nav_profile_image);

        if (mAuth.getCurrentUser() != null) {
            String userId = mAuth.getCurrentUser().getUid();

            // Load user data from Firebase Database
            DatabaseReference userRef = FirebaseDatabase.getInstance().getReference("Users").child(userId);
            userRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(DataSnapshot snapshot) {
                    if (snapshot.exists()) {
                        String name = snapshot.child("name").getValue(String.class);
                        String email = snapshot.child("email").getValue(String.class);
                        String photoBase64 = snapshot.child("photoBase64").getValue(String.class);

                        navUserName.setText(name != null ? name : "User");
                        navUserEmail.setText(email != null ? email : mAuth.getCurrentUser().getEmail());

                        // Load profile picture from Base64
                        if (photoBase64 != null && !photoBase64.isEmpty()) {
                            try {
                                byte[] decodedBytes = Base64.decode(photoBase64, Base64.DEFAULT);
                                Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
                                navProfileImage.setImageBitmap(bitmap);
                            } catch (Exception e) {
                                navProfileImage.setImageResource(R.drawable.user_profile);
                            }
                        } else {
                            navProfileImage.setImageResource(R.drawable.user_profile);
                        }
                    } else {
                        navUserName.setText(mAuth.getCurrentUser().getDisplayName() != null ?
                                mAuth.getCurrentUser().getDisplayName() : "User");
                        navUserEmail.setText(mAuth.getCurrentUser().getEmail());
                    }
                }

                @Override
                public void onCancelled(DatabaseError error) {
                    if (mAuth.getCurrentUser() == null) return; // Logged out in the meantime.
                    navUserName.setText(mAuth.getCurrentUser().getDisplayName() != null ?
                            mAuth.getCurrentUser().getDisplayName() : "User");
                    navUserEmail.setText(mAuth.getCurrentUser().getEmail());
                }
            });
        }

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

        boolean voiceEnabled = getSharedPreferences(SosService.SETTINGS, MODE_PRIVATE)
                .getBoolean("voice_detection", false);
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

        // Reload profile picture in navigation drawer
        if (mAuth.getCurrentUser() != null && navigationView != null) {
            String userId = mAuth.getCurrentUser().getUid();
            DatabaseReference userRef = FirebaseDatabase.getInstance().getReference("Users").child(userId);

            View headerView = navigationView.getHeaderView(0);
            ImageView navProfileImage = headerView.findViewById(R.id.nav_profile_image);
            TextView navUserName = headerView.findViewById(R.id.nav_user_name);
            TextView navUserEmail = headerView.findViewById(R.id.nav_user_email);

            userRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(DataSnapshot snapshot) {
                    if (snapshot.exists()) {
                        String name = snapshot.child("name").getValue(String.class);
                        String email = snapshot.child("email").getValue(String.class);
                        String photoBase64 = snapshot.child("photoBase64").getValue(String.class);

                        navUserName.setText(name != null ? name : "User");
                        navUserEmail.setText(email != null ? email : mAuth.getCurrentUser().getEmail());

                        if (photoBase64 != null && !photoBase64.isEmpty()) {
                            try {
                                byte[] decodedBytes = Base64.decode(photoBase64, Base64.DEFAULT);
                                Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
                                navProfileImage.setImageBitmap(bitmap);
                            } catch (Exception e) {
                                navProfileImage.setImageResource(R.drawable.ic_profile);
                            }
                        } else {
                            navProfileImage.setImageResource(R.drawable.ic_profile);
                        }
                    }
                }

                @Override
                public void onCancelled(DatabaseError error) {
                    // Keep existing values
                }
            });
        }
    }

    private void checkLocationServiceStatus() {
        // Check if location service is enabled
        if (!LocationServiceChecker.isLocationServiceEnabled(this)) {
            // Show a non-intrusive toast first
            Toast.makeText(this, "Location service is disabled. Some features may not work.", Toast.LENGTH_SHORT).show();

            // Optionally show dialog after a delay to not interrupt user flow
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (!LocationServiceChecker.isLocationServiceEnabled(this)) {
                    LocationServiceChecker.showLocationServiceDialog(this);
                }
            }, 2000);
        }
    }

    /** In one request: Android ignores a second one while the first is still on screen. */
    private void requestAlertPermissions() {
        List<String> missing = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.SEND_SMS);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!missing.isEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toArray(new String[0]), REQ_ALERT_PERMISSIONS);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_ALERT_PERMISSIONS && !SmsGateway.isAllowed(this)) {
            Toast.makeText(this, "SMS permission denied. An SOS cannot alert your contacts.", Toast.LENGTH_LONG).show();
        } else if (requestCode == REQ_CAMERA_PERMISSION) {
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
