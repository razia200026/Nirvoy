package com.example.safetyapp;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.Insets;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat.Type;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Lifecycle;

import com.example.safetyapp.sos.LiveLocationSession;
import com.example.safetyapp.sos.LocationFeed;
import com.example.safetyapp.sos.Readiness;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.Watchdog;
import com.example.safetyapp.ui.ContactsFragment;
import com.example.safetyapp.ui.HomeFragment;
import com.example.safetyapp.ui.ProfileFragment;
import com.example.safetyapp.ui.SettingsFragment;
import com.example.safetyapp.ui.WindowSize;
import com.example.safetyapp.voice.VoiceSos;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/** The four tabs. */
public class MainActivity extends BaseActivity {

    static final String ONBOARDING_SHOWN = "setup_shown";

    private BottomNavigationView navigation;
    private MaterialToolbar toolbar;

    private final OnBackPressedCallback backToHome = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            openTab(R.id.nav_home);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        if (mAuth.getCurrentUser() == null) {
            openWelcome();
            return;
        }
        setContentView(R.layout.activity_main);
        toolbar = findViewById(R.id.toolbar);
        navigation = findViewById(R.id.bottom_navigation);
        fitWindow(findViewById(R.id.main_root));
        navigation.setOnItemSelectedListener(item -> {
            show(item.getItemId());
            return true;
        });
        getOnBackPressedDispatcher().addCallback(this, backToHome);
        if (savedInstanceState == null) {
            show(R.id.nav_home);
            LiveLocationSession.deleteOld(mAuth.getCurrentUser().getUid());
        }
    }

    @Override
    protected void onRestoreInstanceState(@Nullable Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        describe(navigation.getSelectedItemId()); // The tab itself is restored by Android.
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (mAuth.getCurrentUser() == null) return; // BaseActivity opens the first screen.
        Watchdog.look(this);
        SosService.refresh(this);
        LocationFeed.remember(this);
        VoiceSos.start(this);

        // Offered once. After that, Home shows whatever is still missing.
        SharedPreferences notes = getSharedPreferences(SosService.THIS_PHONE, MODE_PRIVATE);
        if (Readiness.of(this) != Readiness.READY && !notes.getBoolean(ONBOARDING_SHOWN, false)) {
            notes.edit().putBoolean(ONBOARDING_SHOWN, true).apply();
            startActivity(new Intent(this, OnboardingActivity.class));
        }
    }

    public void openTab(int id) {
        navigation.setSelectedItemId(id);
    }

    /** Tabs are hidden, not closed, so that half-finished changes are still there on return. */
    private void show(int id) {
        FragmentManager manager = getSupportFragmentManager();
        FragmentTransaction change = manager.beginTransaction();
        for (Fragment other : manager.getFragments()) {
            change.hide(other).setMaxLifecycle(other, Lifecycle.State.STARTED);
        }
        Fragment tab = manager.findFragmentByTag(tagOf(id));
        if (tab == null) {
            change.add(R.id.main_content, create(id), tagOf(id));
        } else {
            change.show(tab).setMaxLifecycle(tab, Lifecycle.State.RESUMED);
        }
        change.commit();
        describe(id);
    }

    private void describe(int id) {
        boolean isHome = id == R.id.nav_home;
        backToHome.setEnabled(!isHome);
        toolbar.setLogo(isHome ? AppCompatResources.getDrawable(this, R.drawable.logo_small) : null);
        toolbar.setTitle(id == R.id.nav_contacts ? R.string.title_contacts
                : id == R.id.nav_profile ? R.string.tab_profile
                : id == R.id.nav_settings ? R.string.tab_settings : R.string.app_name);
    }

    private static Fragment create(int id) {
        if (id == R.id.nav_contacts) return new ContactsFragment();
        if (id == R.id.nav_profile) return new ProfileFragment();
        if (id == R.id.nav_settings) return new SettingsFragment();
        return new HomeFragment();
    }

    private static String tagOf(int id) {
        return id == R.id.nav_contacts ? "contacts" : id == R.id.nav_profile ? "profile"
                : id == R.id.nav_settings ? "settings" : "home";
    }

    /** The tabs make room for the navigation bar themselves. They step aside for the keyboard. */
    static void fitWindow(View root) {
        // The tab below says the same as the title. In a low window that room is for the SOS button.
        root.findViewById(R.id.toolbar).setVisibility(WindowSize.isLow(root.getContext()) ? View.GONE : View.VISIBLE);
        View navigation = root.findViewById(R.id.bottom_navigation);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(Type.systemBars() | Type.displayCutout());
            boolean keyboard = insets.isVisible(Type.ime());
            root.setPadding(bars.left, bars.top, bars.right, keyboard ? insets.getInsets(Type.ime()).bottom : 0);
            navigation.setVisibility(keyboard ? View.GONE : View.VISIBLE);
            return insets.inset(bars.left, bars.top, bars.right, 0); // The tabs would add them once more.
        });
    }
}
