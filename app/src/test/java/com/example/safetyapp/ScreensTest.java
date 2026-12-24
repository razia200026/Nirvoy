package com.example.safetyapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Looper;
import android.widget.Spinner;

import com.example.safetyapp.sos.Notifications;
import com.example.safetyapp.sos.SosService;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

/** Opens screens without a signed-in user, against a Firebase project that does not exist. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class ScreensTest {

    private Application app;
    private SharedPreferences settings;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app, new FirebaseOptions.Builder().setApiKey("test")
                    .setApplicationId("1:1:android:1").setProjectId("test")
                    .setDatabaseUrl("https://test.invalid").build());
        }
        Notifications.createChannels(app);
        settings = app.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE);
        settings.edit().clear().commit();
    }

    @Test
    public void sosButtonStartsTheSosServiceWithoutAskingAnything() {
        MainActivity home = Robolectric.buildActivity(MainActivity.class).create().get();
        home.findViewById(R.id.btn_sos).performClick();
        Intent started = shadowOf(app).getNextStartedService();
        assertEquals(SosService.class.getName(), started.getComponent().getClassName());
        assertEquals("BUTTON", started.getStringExtra("trigger"));
    }

    @Test
    public void triggersCanBeSwitchedOff() {
        SettingsActivity screen = Robolectric.buildActivity(SettingsActivity.class).create().get();
        Spinner shakes = screen.findViewById(R.id.spinner_shake_count);
        Spinner presses = screen.findViewById(R.id.spinner_press_count);
        assertEquals("3", shakes.getSelectedItem());
        assertEquals("3", presses.getSelectedItem());

        choose(shakes, "Off");
        choose(presses, "5");
        assertEquals(0, settings.getInt(SosService.SETTING_SHAKES, -1));
        assertEquals(5, settings.getInt(SosService.SETTING_PRESSES, -1));
    }

    @Test
    public void voiceTriggerIsOffUntilTheWarningIsAccepted() {
        SettingsActivity screen = Robolectric.buildActivity(SettingsActivity.class).create().get();
        SwitchMaterial voice = screen.findViewById(R.id.switch_voice_detection);
        assertFalse(voice.isChecked());

        voice.setChecked(true);
        AlertDialog warning = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(warning);
        warning.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(voice.isChecked());
        assertFalse(settings.getBoolean("voice_detection", false));

        voice.setChecked(true);
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(settings.getBoolean("voice_detection", false));
    }

    private static void choose(Spinner spinner, String value) {
        for (int i = 0; i < spinner.getCount(); i++) {
            if (value.equals(spinner.getItemAtPosition(i))) {
                spinner.getOnItemSelectedListener().onItemSelected(spinner, null, i, i);
                return;
            }
        }
        throw new AssertionError(value + " is not an option");
    }
}
