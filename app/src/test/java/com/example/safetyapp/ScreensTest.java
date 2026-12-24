package com.example.safetyapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Looper;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import com.example.safetyapp.sos.Notifications;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosStore;
import com.example.safetyapp.ui.HomeFragment;
import com.example.safetyapp.ui.MessageFragment;
import com.example.safetyapp.ui.NumbersFragment;
import com.example.safetyapp.ui.ProfileFragment;
import com.example.safetyapp.ui.SettingsFragment;
import com.example.safetyapp.ui.SetupFragment;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowToast;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Opens screens without a signed-in user, against a Firebase project that does not exist. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w411dp-h891dp")
public class ScreensTest {

    /** Only a place to put a fragment. */
    public static class Host extends FragmentActivity {
        @Override
        protected void onCreate(android.os.Bundle state) {
            setTheme(R.style.Theme_SafetyApp);
            super.onCreate(state);
        }
    }

    private Application app;
    private SharedPreferences settings;
    private SosStore store;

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
        store = SosStore.get(app);
        store.clear();
    }

    // --- Home ---

    @Test
    public void tappingSosStartsTheCountdown() {
        View sos = open(new HomeFragment()).findViewById(R.id.btn_sos);
        touch(sos, 300);
        assertEquals("trigger", nextAction());
        assertNull(nextAction());
    }

    @Test
    public void holdingSosSendsWithoutCountdown() {
        View sos = open(new HomeFragment()).findViewById(R.id.btn_sos);
        touch(sos, 2_100);
        assertEquals("trigger", nextAction());
        assertEquals("send_now", nextAction());
        assertNull("lifting the finger is not a tap as well", nextAction());
    }

    @Test
    public void slidingOffTheButtonDoesNothing() {
        View sos = open(new HomeFragment()).findViewById(R.id.btn_sos);
        send(sos, MotionEvent.ACTION_DOWN, 10);
        send(sos, MotionEvent.ACTION_MOVE, -50);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));
        send(sos, MotionEvent.ACTION_UP, -50);
        assertNull(nextAction());
    }

    @Test
    public void homeSaysWhatIsMissing() {
        View home = open(new HomeFragment());
        assertEquals("Add an emergency contact", textOf(home, R.id.tv_status_title));

        store.setContacts(Collections.singletonList(new Contact("Ma", "+8801711111111")));
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals("Allow text messages", textOf(home, R.id.tv_status_title));
        assertEquals(View.VISIBLE, home.findViewById(R.id.btn_status_fix).getVisibility());

        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS);
        assertEquals("SOS is ready", textOf(open(new HomeFragment()), R.id.tv_status_title));
    }

    // --- Settings ---

    @Test
    public void triggersCanBeSwitchedOff() {
        View screen = open(new SettingsFragment());
        assertTrue(valueOf(screen, R.id.row_shakes).startsWith("3 shakes"));
        screen.findViewById(R.id.row_shakes).performClick();
        AlertDialog choices = (AlertDialog) ShadowDialog.getLatestDialog();
        choices.getListView().performItemClick(null, 0, 0);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(0, settings.getInt(SosService.SETTING_SHAKES, -1));
        assertEquals("Off", valueOf(screen, R.id.row_shakes));
    }

    @Test
    public void voiceTriggerStaysOffWhenTheWarningIsDeclined() {
        View screen = open(new SettingsFragment());
        android.widget.CompoundButton voice = screen.findViewById(R.id.switch_voice);
        voice.performClick();
        assertTrue(voice.isChecked());
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(voice.isChecked());
        assertFalse(settings.getBoolean("voice_detection", false));
    }

    // --- Other screens ---

    @Test
    public void appOpensWithoutDemandingPermissions() {
        SplashActivity splash = Robolectric.buildActivity(SplashActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        assertNull(shadowOf(splash).getLastRequestedPermission());
        assertEquals(MainActivity.class.getName(),
                shadowOf(splash).getNextStartedActivity().getComponent().getClassName());
        assertTrue(splash.isFinishing());
    }

    @Test
    public void setupShowsWhatIsAllowedAndWhatIsMissing() {
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS);
        View screen = open(new SetupFragment());
        assertEquals(View.GONE, setupButton(screen, R.string.setup_sms).getVisibility());
        assertEquals(View.VISIBLE, setupButton(screen, R.string.setup_location).getVisibility());
    }

    @Test
    public void permissionThatAndroidBlocksIsExplained() {
        View screen = open(new SetupFragment());
        refuseSms(screen, true);
        assertNull("the user just said no", ShadowDialog.getLatestDialog());

        refuseSms(screen, false); // No question: so it is for SMS in apps that do not come from a store.
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        String steps = ((TextView) dialog.findViewById(android.R.id.message)).getText().toString();
        assertTrue(steps, steps.contains("“Allow restricted settings”") && steps.contains("“Text messages (SMS)”"));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                shadowOf(host.get()).getNextStartedActivity().getAction());
    }

    @Test
    public void messageIsSavedOnLeaving() {
        View screen = open(new MessageFragment());
        ((TextView) screen.findViewById(R.id.et_message)).setText("I am in danger");
        assertTrue(textOf(screen, R.id.tv_message_preview).startsWith("EMERGENCY: I am in danger"));
        ((android.widget.RadioButton) screen.findViewById(1030)).setChecked(true);
        host.pause();
        assertEquals("I am in danger", store.message());
        assertEquals(30, store.countdownSeconds());
    }

    @Test
    public void messageFromTheAccountIsNotOverwritten() {
        View screen = open(new MessageFragment());
        store.setMessage("From my account"); // Arrives late, as on a new phone.
        store.setCountdownSeconds(30);
        assertEquals("From my account", textOf(screen, R.id.et_message));
        host.pause();
        assertEquals("From my account", store.message());
        assertEquals(30, store.countdownSeconds());
    }

    @Test
    public void typedMessageIsKeptWhenTheOneFromTheAccountArrives() {
        View screen = open(new MessageFragment());
        ((TextView) screen.findViewById(R.id.et_message)).setText("Typed here");
        store.setMessage("From my account");
        store.setCountdownSeconds(30);
        host.pause();
        assertEquals("Typed here", store.message());
        assertEquals("not touched here, so the newer one counts", 30, store.countdownSeconds());
    }

    @Test
    public void longMessageFromAnOlderVersionIsNotCut() {
        String message = String.join(" ", Collections.nCopies(100, "help"));
        store.setMessage(message);
        open(new MessageFragment());
        host.pause();
        assertEquals(message, store.message());
    }

    @Test
    public void allBloodGroupsAreOfferedAfterTurningThePhone() {
        View screen = open(new ProfileFragment());
        ((AutoCompleteTextView) screen.findViewById(R.id.et_blood)).setText("A+", false);
        host.recreate();
        shadowOf(Looper.getMainLooper()).idle();
        AutoCompleteTextView blood = host.get().findViewById(R.id.et_blood);
        assertEquals("A+", blood.getText().toString());
        assertEquals(9, blood.getAdapter().getCount());
    }

    @Test
    public void nothingKeepsRunningAfterLoggingOut() {
        VoiceDetectionService.turnOn(app);
        store.setContacts(Collections.singletonList(new Contact("Ma", "+8801711111111")));
        NirvoyApp.forgetUser(app);
        assertFalse(VoiceDetectionService.isOn(app));
        assertTrue(store.contacts().isEmpty());
        List<String> stopped = new ArrayList<>();
        for (Intent next; (next = shadowOf(app).getNextStoppedService()) != null; ) {
            stopped.add(next.getComponent().getClassName());
        }
        assertTrue(stopped.contains(VoiceDetectionService.class.getName()));
        assertTrue(stopped.contains(LocationTrackingService.class.getName()));
    }

    @Test
    public void usualLoginMistakesAreExplained() {
        assertTrue(AuthErrors.isWrongPassword(
                new FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "malformed or expired")));
        assertEquals("This is not an email address", loginError(
                new FirebaseAuthInvalidCredentialsException("ERROR_INVALID_EMAIL", "badly formatted")));
        assertEquals("There already is an account with this email", loginError(
                new FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", "in use")));
        assertEquals("No internet connection", loginError(new FirebaseNetworkException("timeout")));
        assertEquals("Could not log in: something else", loginError(new Exception("something else")));
    }

    private String loginError(Exception e) {
        return AuthErrors.textOf(app, e, R.string.login_failed);
    }

    @Test
    public void tabsAddTheRoomForTheNavigationBarOnlyOnce() {
        MainActivity main = Robolectric.buildActivity(MainActivity.class).create().get();
        View root = main.findViewById(R.id.main_root);
        ViewCompat.dispatchApplyWindowInsets(root, new WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 96, 48)).build());
        View tabs = main.findViewById(R.id.bottom_navigation);
        assertEquals(96, root.getPaddingRight());
        assertEquals(0, tabs.getPaddingRight());
        assertEquals("the tabs reach behind the bar, their labels do not", 48, tabs.getPaddingBottom());
    }

    @Test
    public void signUpNeedsANameForTheSos() {
        SignupActivity screen = Robolectric.buildActivity(SignupActivity.class).setup().get();
        screen.findViewById(R.id.btn_sign_up).performClick();
        assertNotNull(((TextInputLayout) screen.findViewById(R.id.field_name)).getError());

        ((TextView) screen.findViewById(R.id.et_name)).setText("Munna");
        ((TextView) screen.findViewById(R.id.et_mobile)).setText("not a number");
        screen.findViewById(R.id.btn_sign_up).performClick();
        assertNull(((TextInputLayout) screen.findViewById(R.id.field_name)).getError());
        assertNotNull(((TextInputLayout) screen.findViewById(R.id.field_mobile)).getError());
    }

    @Test
    public void ambulanceDials999() {
        ViewGroup list = open(new NumbersFragment()).findViewById(R.id.list_numbers);
        list.getChildAt(2).performClick(); // After the introduction and the police.
        assertEquals("tel:999", shadowOf(app).getNextStartedActivity().getDataString());
    }

    @Test
    public void callingOnATabletWithoutPhoneAppDoesNotCrash() {
        shadowOf(app).checkActivities(true);
        ViewGroup list = open(new NumbersFragment()).findViewById(R.id.list_numbers);
        list.getChildAt(1).performClick();
        assertEquals("This device has no phone app", ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void exampleTextsAreNotTakenForRealDetails() {
        assertEquals("", UserProfile.real("Full Name"));
        assertEquals("", UserProfile.real("+1234567890"));
        assertEquals("", UserProfile.real(null));
        assertEquals("Munna", UserProfile.real(" Munna "));
    }

    // --- helpers ---

    private org.robolectric.android.controller.ActivityController<Host> host;

    private View open(Fragment fragment) {
        host = Robolectric.buildActivity(Host.class).setup();
        host.get().getSupportFragmentManager().beginTransaction().add(android.R.id.content, fragment).commitNow();
        shadowOf(Looper.getMainLooper()).idle();
        return fragment.requireView();
    }

    private void refuseSms(View setup, boolean wasAsked) {
        shadowOf(app.getPackageManager()).setShouldShowRequestPermissionRationale(Manifest.permission.SEND_SMS, false);
        setupButton(setup, R.string.setup_sms).performClick();
        shadowOf(app.getPackageManager()).setShouldShowRequestPermissionRationale(Manifest.permission.SEND_SMS, wasAsked);
        ShadowActivity.PermissionsRequest request = shadowOf(host.get()).getLastRequestedPermission();
        host.get().onRequestPermissionsResult(request.requestCode, request.requestedPermissions,
                new int[]{PackageManager.PERMISSION_DENIED});
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static void touch(View view, long ms) {
        send(view, MotionEvent.ACTION_DOWN, 10);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
        send(view, MotionEvent.ACTION_UP, 10);
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static void send(View view, int action, float x) {
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, x, 10, 0);
        view.dispatchTouchEvent(event);
        event.recycle();
    }

    private String nextAction() {
        Intent started = shadowOf(app).getNextStartedService();
        return started == null ? null : started.getAction();
    }

    private static String textOf(View root, int id) {
        return ((TextView) root.findViewById(id)).getText().toString();
    }

    private static String valueOf(View screen, int row) {
        return textOf(screen.findViewById(row), R.id.tv_setting_value);
    }

    private static View setupButton(View screen, int title) {
        ViewGroup list = screen.findViewById(R.id.list_setup);
        for (int i = 0; i < list.getChildCount(); i++) {
            TextView text = list.getChildAt(i).findViewById(R.id.tv_setup_title);
            if (screen.getContext().getString(title).contentEquals(text.getText())) {
                return list.getChildAt(i).findViewById(R.id.btn_setup_allow);
            }
        }
        throw new AssertionError("not in the list");
    }
}
