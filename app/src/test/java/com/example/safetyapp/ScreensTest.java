package com.example.safetyapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.Looper;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AutoCompleteTextView;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.example.safetyapp.account.DeleteAccountFragment;
import com.example.safetyapp.account.LoginActivity;
import com.example.safetyapp.account.SignupActivity;
import com.example.safetyapp.account.UserProfile;
import com.example.safetyapp.account.WelcomeActivity;
import com.example.safetyapp.helper.Country;
import com.example.safetyapp.helper.PhoneMaker;
import com.example.safetyapp.sos.Notifications;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosStore;
import com.example.safetyapp.sos.TriggerSensorsTest;
import com.example.safetyapp.ui.ContactsFragment;
import com.example.safetyapp.ui.CountryFragment;
import com.example.safetyapp.ui.HomeFragment;
import com.example.safetyapp.ui.ImSafeFragment;
import com.example.safetyapp.ui.LicensesFragment;
import com.example.safetyapp.ui.MessageFragment;
import com.example.safetyapp.ui.NumbersFragment;
import com.example.safetyapp.ui.PhoneGuideFragment;
import com.example.safetyapp.ui.ProfileFragment;
import com.example.safetyapp.ui.SettingsFragment;
import com.example.safetyapp.ui.SetupFragment;
import com.example.safetyapp.ui.VoiceFragment;
import com.example.safetyapp.voice.CallLanguage;
import com.example.safetyapp.voice.VoiceLoad;
import com.example.safetyapp.voice.VoiceService;
import com.example.safetyapp.voice.VoiceSos;
import com.example.safetyapp.voice.VoiceState;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowBuild;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowToast;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Opens screens without a signed-in user, against a Firebase project that does not exist. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w411dp-h891dp")
public class ScreensTest {

    /** Only a place to put a fragment. */
    public static class Host extends LanguageActivity {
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

    /** Otherwise they would go on listening to what happens in the next tests. */
    @After
    public void closeScreens() {
        for (ActivityController<Host> screen : hosts) screen.close();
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

        beReady();
        assertEquals("SOS is ready", textOf(open(new HomeFragment()), R.id.tv_status_title));
    }

    @Test
    public void homeDoesNotPromiseAnSosThatCannotGoOut() {
        beReady();
        TelephonyManager phone = app.getSystemService(TelephonyManager.class);
        shadowOf(phone).setSimState(TelephonyManager.SIM_STATE_ABSENT);
        View home = open(new HomeFragment());
        assertEquals("No SIM card", textOf(home, R.id.tv_status_title));
        assertEquals(View.GONE, home.findViewById(R.id.btn_status_fix).getVisibility());
        assertFalse(home.findViewById(R.id.card_status).isClickable());

        shadowOf(phone).setSimState(TelephonyManager.SIM_STATE_READY);
        Settings.Global.putInt(app.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 1);
        host.windowFocusChanged(false).windowFocusChanged(true);
        assertEquals("Flight mode is on", textOf(home, R.id.tv_status_title));
        home.findViewById(R.id.btn_status_fix).performClick();
        assertEquals(Settings.ACTION_AIRPLANE_MODE_SETTINGS,
                shadowOf(host.get()).getNextStartedActivity().getAction());

        Settings.Global.putInt(app.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0);
        host.windowFocusChanged(false).windowFocusChanged(true); // As after closing the quick settings
        assertEquals("SOS is ready", textOf(home, R.id.tv_status_title));
    }

    @Test
    public void aContactCanBeChosenOrTypedIn() {
        store.setContacts(new ArrayList<>());
        View screen = open(new ContactsFragment());
        screen.findViewById(R.id.btn_contact_add).performClick();
        ListView ways = ((AlertDialog) ShadowDialog.getLatestDialog()).getListView();
        assertEquals(2, ways.getAdapter().getCount());
        shadowOf(ways).performItemClick(0);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(Intent.ACTION_PICK, shadowOf(host.get()).getNextStartedActivityForResult().intent.getAction());

        screen.findViewById(R.id.btn_contact_add).performClick();
        shadowOf(((AlertDialog) ShadowDialog.getLatestDialog()).getListView()).performItemClick(1);
        shadowOf(Looper.getMainLooper()).idle();
        AlertDialog editor = (AlertDialog) ShadowDialog.getLatestDialog();
        editor.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        assertTrue("nothing is saved without a name and number", editor.isShowing());
        assertTrue(store.contacts().isEmpty());
    }

    // --- Language ---

    @Test
    @Config(qualifiers = "ar-rEG-ldrtl-w411dp-h891dp")
    public void aPhoneInAnotherLanguageGetsEnglishAsAWhole() {
        beReady();
        store.setTestedAt(store.contacts().get(0).getPhone(), 1_700_049_600_000L);
        View home = open(new HomeFragment());
        assertEquals(View.LAYOUT_DIRECTION_LTR, home.getResources().getConfiguration().getLayoutDirection());
        assertEquals("1 person will be alerted", textOf(home, R.id.tv_status_text));
        RecyclerView contacts = open(new ContactsFragment()).findViewById(R.id.list_contacts);
        contacts.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY));
        contacts.layout(0, 0, 800, 1600);
        assertEquals("Test sent Nov 15, 2023", textOf(contacts, R.id.tv_contact_tested));
        assertEquals("nothing to follow", "[English, বাংলা]", choicesOf(R.id.row_language));
    }

    @Test
    public void theAppCanFollowThePhone() {
        assertEquals("[Same as phone, English, বাংলা]", choicesOf(R.id.row_language));
    }

    private String choicesOf(int row) {
        open(new SettingsFragment()).findViewById(row).performClick();
        ListAdapter choices = ((AlertDialog) ShadowDialog.getLatestDialog()).getListView().getAdapter();
        List<Object> texts = new ArrayList<>();
        for (int i = 0; i < choices.getCount(); i++) texts.add(choices.getItem(i));
        return texts.toString();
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
        assertTrue(valueOf(screen, R.id.row_shakes).startsWith("Off"));
    }

    @Test
    public void shakingTellsWhatItCostsOnThisPhone() {
        assertTrue(aboutShakes(3).endsWith("because this phone cannot sleep deeply then."));
        assertEquals("Off. On this phone, it would use some battery.", aboutShakes(0));
        TriggerSensorsTest.addWaking(app, 3000);
        assertEquals("4 shakes. While the screen is off, it can take up to 3 seconds longer.", aboutShakes(4));
        assertEquals("Off", aboutShakes(0));
    }

    private String aboutShakes(int shakes) {
        settings.edit().putInt(SosService.SETTING_SHAKES, shakes).commit();
        return valueOf(open(new SettingsFragment()), R.id.row_shakes);
    }

    // --- Voice SOS ---

    @Test
    public void voiceSosAsksBeforeItLoadsAnything() {
        View screen = open(new VoiceFragment());
        assertEquals("Help me! Help me!", textOf(screen, R.id.tv_voice_call));
        assertEquals(View.GONE, screen.findViewById(R.id.card_voice_status).getVisibility());
        CompoundButton voice = screen.findViewById(R.id.switch_voice);
        voice.performClick();
        assertTrue(voice.isChecked());
        AlertDialog question = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(textOf(question.getWindow().getDecorView(), android.R.id.message).contains("55 MB"));
        question.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(voice.isChecked());
        assertFalse(VoiceSos.isOn(app));
        assertNull(VoiceLoad.current().getValue());
    }

    @Test
    public void voiceSosSaysWhatIsMissing() {
        VoiceSos.turnOn(app, CallLanguage.BANGLA);
        View screen = open(new VoiceFragment());
        assertEquals("আমাকে বাঁচাও! আমাকে বাঁচাও!", textOf(screen, R.id.tv_voice_call));
        assertEquals("The microphone is not allowed", textOf(screen, R.id.tv_voice_status));
        assertEquals("Allow", textOf(screen, R.id.btn_voice));
        assertEquals(View.VISIBLE, screen.findViewById(R.id.btn_voice).getVisibility());
        host.pause().stop();
        assertEquals("Not ready yet", valueOf(open(new SettingsFragment()), R.id.row_voice));
    }

    @Test
    public void callsAreShownWhileTryingVoiceSosOut() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);
        // As if the voice file had been loaded. Otherwise this would load it from the internet.
        assertTrue(new File(app.getNoBackupFilesDir(), "voice/nirvoy-voice-en-1").mkdirs());
        shadowOf(app).setComponentNameAndServiceForBindService(new ComponentName(app, VoiceService.class), new Binder());
        VoiceSos.turnOn(app, CallLanguage.ENGLISH);
        VoiceFragment voice = new VoiceFragment();
        View screen = open(voice);

        voice.onState(VoiceState.LISTENING);
        assertEquals("Listening for your call", textOf(screen, R.id.tv_voice_status));
        voice.onCall(false);
        assertEquals("Heard you", textOf(screen, R.id.tv_voice_status));
        voice.onCall(true);
        assertEquals("It works", textOf(screen, R.id.tv_voice_status));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(9));
        assertEquals("Listening for your call", textOf(screen, R.id.tv_voice_status));

        host.pause().stop();
        assertEquals("On, English", valueOf(open(new SettingsFragment()), R.id.row_voice));
        assertNull(VoiceLoad.current().getValue());
    }

    @Test
    public void licencesOfTheWorksInTheAppCanBeRead() {
        String text = textOf(open(new LicensesFragment()), R.id.tv_licenses);
        for (String part : new String[]{"sherpa-onnx", "Kroko ASR", "Alpha Cephei", "MIT License",
                "Apache License", "SIL OPEN FONT LICENSE"}) assertTrue(part, text.contains(part));
    }

    // --- Other screens ---

    @Test
    public void appOpensWithTheFirstScreenAndDemandsNothing() {
        MainActivity main = Robolectric.buildActivity(MainActivity.class).create().get();
        assertNull(shadowOf(main).getLastRequestedPermission());
        assertEquals(WelcomeActivity.class.getName(),
                shadowOf(main).getNextStartedActivity().getComponent().getClassName());
        assertTrue(main.isFinishing());
    }

    @Test
    public void theFirstScreenLeadsToTheLogin() {
        WelcomeActivity welcome = Robolectric.buildActivity(WelcomeActivity.class).setup().get();
        assertEquals("offered in the other language", "বাংলা", textOf(welcome, R.id.btn_language));
        welcome.findViewById(R.id.btn_have_account).performClick();
        assertEquals(LoginActivity.class.getName(),
                shadowOf(welcome).getNextStartedActivity().getComponent().getClassName());
        welcome.findViewById(R.id.btn_privacy).performClick();
        assertEquals("https://nirvoy-app.web.app/privacy", shadowOf(welcome).getNextStartedActivity().getDataString());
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
        assertTrue(steps, steps.contains("“Allow restricted settings”")
                && steps.contains("“" + app.getString(R.string.setup_sms) + "”"));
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
        VoiceSos.turnOn(app, CallLanguage.ENGLISH);
        store.setContacts(Collections.singletonList(new Contact("Ma", "+8801711111111")));
        NirvoyApp.forgetUser(app);
        assertFalse(VoiceSos.isOn(app));
        assertTrue(store.contacts().isEmpty());
        List<String> stopped = new ArrayList<>();
        for (Intent next; (next = shadowOf(app).getNextStoppedService()) != null; ) {
            stopped.add(next.getComponent().getClassName());
        }
        assertTrue(stopped.contains(VoiceService.class.getName()));
        assertTrue(stopped.contains(LocationTrackingService.class.getName()));
    }

    @Test
    public void homeTellsThatThePhoneHadStoppedTheProtection() {
        beReady();
        app.getSharedPreferences(SosService.THIS_PHONE, Context.MODE_PRIVATE)
                .edit().putBoolean("guard_was_stopped", true).commit();
        ShadowBuild.setBrand("Redmi");
        View home = open(new HomeFragment());
        assertEquals("Protection was off", textOf(home, R.id.tv_status_title));
        home.findViewById(R.id.btn_status_fix).performClick();
        assertEquals("the settings of this phone", "PHONE_GUIDE",
                shadowOf(app).getNextStartedActivity().getStringExtra("screen"));
        host.pause().resume();
        assertEquals("told once", "SOS is ready", textOf(home, R.id.tv_status_title));
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land")
    @GraphicsMode(GraphicsMode.Mode.NATIVE) // Texts get their real height.
    public void onItsSideThePhoneStillShowsTheWholeSosButton() {
        beReady();
        host = Robolectric.buildActivity(Host.class).setup();
        hosts.add(host);
        host.get().setContentView(R.layout.activity_main);
        View root = host.get().findViewById(R.id.main_root);
        MainActivity.fitWindow(root);
        host.get().getSupportFragmentManager().beginTransaction().add(R.id.main_content, new HomeFragment()).commitNow();
        ViewCompat.dispatchApplyWindowInsets(root, new WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 24, 0, 0)).build());
        root.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 640, 360);
        View sos = root.findViewById(R.id.btn_sos);
        android.graphics.Rect inSight = new android.graphics.Rect();
        assertTrue(sos.getLocalVisibleRect(inSight));
        assertEquals("nothing is cut off", sos.getHeight(), inSight.height());
        assertTrue(sos.getHeight() >= 176);
    }

    @Test
    public void tabsAddTheRoomForTheNavigationBarOnlyOnce() {
        View root = LayoutInflater.from(Robolectric.buildActivity(Host.class).setup().get())
                .inflate(R.layout.activity_main, null);
        MainActivity.fitWindow(root);
        ViewCompat.dispatchApplyWindowInsets(root, new WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 96, 48)).build());
        View tabs = root.findViewById(R.id.bottom_navigation);
        assertEquals(96, root.getPaddingRight());
        assertEquals(0, tabs.getPaddingRight());
        assertEquals("the tabs reach behind the bar, their labels do not", 48, tabs.getPaddingBottom());
    }

    @Test
    public void signUpNeedsANameForTheSos() {
        SignupActivity screen = Robolectric.buildActivity(SignupActivity.class).setup().get();
        assertEquals(View.GONE, screen.findViewById(R.id.tv_signup_guest).getVisibility());
        screen.findViewById(R.id.btn_sign_up).performClick();
        assertNotNull(((TextInputLayout) screen.findViewById(R.id.field_name)).getError());

        ((TextView) screen.findViewById(R.id.et_name)).setText("Anika");
        ((TextView) screen.findViewById(R.id.et_mobile)).setText("not a number");
        screen.findViewById(R.id.btn_sign_up).performClick();
        assertNull(((TextInputLayout) screen.findViewById(R.id.field_name)).getError());
        assertNotNull(((TextInputLayout) screen.findViewById(R.id.field_mobile)).getError());
    }

    @Test
    public void emergencyNumbersAreThoseOfTheCountry() {
        beIn("bd");
        View screen = open(new NumbersFragment());
        assertEquals("999", textOf(screen, R.id.tv_main_number));
        screen.findViewById(R.id.card_main_number).performClick();
        assertEquals("tel:999", shadowOf(app).getNextStartedActivity().getDataString());
        assertNotNull("the child helpline", screen.findViewWithTag("1098"));

        beIn("jp");
        screen = open(new NumbersFragment());
        assertEquals("110", textOf(screen, R.id.tv_main_number));
        assertNull(screen.findViewWithTag("1098"));
        screen.findViewWithTag("119").performClick();
        assertEquals("tel:119", shadowOf(app).getNextStartedActivity().getDataString());
    }

    @Test
    public void callingOnATabletWithoutPhoneAppDoesNotCrash() {
        shadowOf(app).checkActivities(true);
        open(new NumbersFragment()).findViewById(R.id.card_main_number).performClick();
        assertEquals("This device has no phone app", ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void theCountryCanBeFoundByItsName() throws InterruptedException {
        View screen = open(new CountryFragment());
        ListView list = screen.findViewById(R.id.list_countries);
        assertTrue(list.getAdapter().getItem(0).toString().startsWith("Automatic"));
        ((TextView) screen.findViewById(R.id.et_country)).setText("Nepal");
        for (int i = 0; i < 100 && list.getAdapter().getCount() > 1; i++) { // The search runs in the background.
            Thread.sleep(20);
            shadowOf(Looper.getMainLooper()).idle();
        }
        assertEquals(1, list.getAdapter().getCount());
        list.performItemClick(null, 0, 0);
        assertEquals("NP", Country.here(app));
        assertTrue(host.get().isFinishing());
    }

    @Test
    public void homeOffersTheEmergencyNumber() {
        beIn("us");
        View home = open(new HomeFragment());
        assertEquals("Call 911", textOf(home, R.id.tv_emergency_call));
        home.findViewById(R.id.card_emergency).performClick();
        assertEquals("tel:911", shadowOf(app).getNextStartedActivity().getDataString());
    }

    @Test
    public void homeTellsWhatElseStartsAnSos() {
        settings.edit().putInt(SosService.SETTING_SHAKES, 4).putInt(SosService.SETTING_PRESSES, 0).commit();
        assertTrue(textOf(open(new HomeFragment()), R.id.tv_sos_hint).endsWith("Also works: shake 4×"));
        settings.edit().putInt(SosService.SETTING_PRESSES, 5).commit();
        assertTrue(textOf(open(new HomeFragment()), R.id.tv_sos_hint)
                .endsWith("Also works: shake 4× or press power 5×"));
    }

    @Test
    public void noNewContactBeforeTheListHasArrived() {
        store.clear();
        store.setUser("user-2");
        View screen = open(new ContactsFragment());
        screen.findViewById(R.id.btn_contact_add).performClick();
        AlertDialog notYet = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(textOf(notYet.getWindow().getDecorView(), android.R.id.message).startsWith("Your contacts are still loading"));
        notYet.dismiss();
        store.setContacts(new ArrayList<>());
        screen.findViewById(R.id.btn_contact_add).performClick();
        assertNotNull("an empty list is fine", ((AlertDialog) ShadowDialog.getLatestDialog()).getListView());
    }

    @Test
    public void thereCanBeTenContacts() {
        List<Contact> contacts = new ArrayList<>();
        for (int i = 0; i < 9; i++) contacts.add(new Contact("Person " + i, "+880171111111" + i));
        store.setContacts(contacts);
        View screen = open(new ContactsFragment());
        screen.findViewById(R.id.btn_contact_add).performClick();
        assertNotNull("asks where from", ((AlertDialog) ShadowDialog.getLatestDialog()).getListView());
        contacts.add(new Contact("Person 9", "+8801711111119"));
        store.setContacts(contacts);
        screen.findViewById(R.id.btn_contact_add).performClick();
        AlertDialog no = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(textOf(no.getWindow().getDecorView(), android.R.id.message).startsWith("You can have up to 10 contacts"));
    }

    @Test
    public void textsCannotBeTooLongForTheServer() {
        TextView details = open(new ProfileFragment()).findViewById(R.id.et_conditions);
        details.setText(new String(new char[5000]).replace('\0', 'x'));
        assertEquals(1000, details.getText().length());
    }

    @Test
    public void iAmSafeOpensTheSmsAppWithEveryone() {
        store.setContacts(Arrays.asList(new Contact("Ma", "+8801711111111"), new Contact("Rahim", "+8801811111111")));
        open(new ImSafeFragment()).findViewById(R.id.btn_safe_sms).performClick();
        Intent sms = shadowOf(host.get()).getNextStartedActivity();
        assertEquals(Intent.ACTION_SENDTO, sms.getAction());
        assertEquals("+8801711111111;+8801811111111", sms.getData().getSchemeSpecificPart());
        assertEquals("I'm safe now.", sms.getStringExtra("sms_body"));
    }

    @Test
    public void exampleTextsAreNotTakenForRealDetails() {
        assertEquals("", UserProfile.real("Full Name"));
        assertEquals("", UserProfile.real("+1234567890"));
        assertEquals("", UserProfile.real(null));
        assertEquals("Anika", UserProfile.real(" Anika "));
    }

    @Test
    public void deletingEverythingIsConfirmedFirst() {
        open(new DeleteAccountFragment()).findViewById(R.id.btn_delete).performClick();
        AlertDialog question = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(question.isShowing());
        question.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(question.isShowing());
        assertNull(shadowOf(host.get()).getNextStartedActivity());
    }

    @Test
    public void theGuideForThisPhoneIsMarkedAsDone() {
        ShadowBuild.setBrand("Redmi");
        View screen = open(new PhoneGuideFragment());
        assertTrue(textOf(screen, R.id.tv_guide_intro).startsWith("Redmi phones"));
        assertEquals(3, ((ViewGroup) screen.findViewById(R.id.list_guide)).getChildCount());
        screen.findViewById(R.id.btn_guide_done).performClick();
        assertTrue(PhoneMaker.isDone(app));
        assertTrue(host.get().isFinishing());
    }

    @Test
    public void locationInTheBackgroundIsExplainedBeforeAndroidAsks() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION);
        setupButton(open(new SetupFragment()), R.string.setup_background).performClick();
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        String text = ((TextView) dialog.findViewById(android.R.id.message)).getText().toString();
        assertTrue(text, text.contains("collects location data") && text.contains("even when the app is closed"));
        assertNull("not asked yet", shadowOf(host.get()).getLastRequestedPermission());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(Manifest.permission.ACCESS_BACKGROUND_LOCATION,
                shadowOf(host.get()).getLastRequestedPermission().requestedPermissions[0]);
    }

    // --- helpers ---

    /** One contact, and everything allowed that an SOS needs. */
    private void beReady() {
        shadowOf(app.getPackageManager()).setSystemFeature(PackageManager.FEATURE_TELEPHONY, true);
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS);
        store.setContacts(Collections.singletonList(new Contact("Ma", "+8801711111111")));
    }

    private void beIn(String country) {
        shadowOf(app.getSystemService(TelephonyManager.class)).setNetworkCountryIso(country);
    }

    private ActivityController<Host> host;
    private final List<ActivityController<Host>> hosts = new ArrayList<>();

    /** A screen reader must find every text, and a name for every button without one. */
    private static void checkForScreenReader(View view) {
        int importance = view.getImportantForAccessibility();
        if (view.getVisibility() != View.VISIBLE
                || importance == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS) return;
        boolean isText = view instanceof TextView && ((TextView) view).length() > 0;
        if (isText && view.getId() != R.id.tv_contact_initial) { // Only the first letter of the name next to it.
            assertNotEquals(view.toString(), View.IMPORTANT_FOR_ACCESSIBILITY_NO, importance);
        }
        if (view instanceof ImageView && view.isClickable()) assertNotNull(view.toString(), view.getContentDescription());
        if (view instanceof ViewGroup && !(view instanceof TextInputLayout)) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                checkForScreenReader(((ViewGroup) view).getChildAt(i));
            }
        }
    }

    private View open(Fragment fragment) {
        host = Robolectric.buildActivity(Host.class).setup();
        hosts.add(host);
        host.get().getSupportFragmentManager().beginTransaction().add(android.R.id.content, fragment).commitNow();
        shadowOf(Looper.getMainLooper()).idle();
        checkForScreenReader(fragment.requireView());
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

    private static String textOf(android.app.Activity activity, int id) {
        return ((TextView) activity.findViewById(id)).getText().toString();
    }

    private static String textOf(View root, int id) {
        return ((TextView) root.findViewById(id)).getText().toString();
    }

    private static String valueOf(View screen, int row) {
        return textOf(screen.findViewById(row), R.id.tv_setting_value);
    }

    private static View setupButton(View screen, int title) {
        ViewGroup groups = screen.findViewById(R.id.list_setup);
        for (int g = 0; g < groups.getChildCount(); g++) {
            ViewGroup list = groups.getChildAt(g).findViewById(R.id.list_setup_group);
            for (int i = 0; i < list.getChildCount(); i++) {
                TextView text = list.getChildAt(i).findViewById(R.id.tv_setup_title);
                if (screen.getContext().getString(title).contentEquals(text.getText())) {
                    return list.getChildAt(i).findViewById(R.id.btn_setup_allow);
                }
            }
        }
        throw new AssertionError("not in the list");
    }
}
