package com.example.safetyapp.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Looper;
import android.os.SystemClock;
import android.telecom.TelecomManager;
import android.telephony.SmsManager;
import android.telephony.TelephonyManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;
import com.example.safetyapp.ScreenActivity;
import com.example.safetyapp.sos.SosState.Delivery;
import com.example.safetyapp.sos.SosState.Phase;
import com.example.safetyapp.ui.Screen;
import com.example.safetyapp.voice.CallLanguage;
import com.example.safetyapp.voice.VoiceSos;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowPowerManager;
import org.robolectric.shadows.ShadowSensor;
import org.robolectric.shadows.ShadowSmsManager;
import org.robolectric.shadows.ShadowSubscriptionManager;
import org.robolectric.shadows.ShadowTelecomManager;
import org.robolectric.shadows.ShadowToneGenerator;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Runs the real service and screen. A plain Application is used, so nothing talks to Firebase. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class SosServiceTest {

    private static final int SIM = 1;

    private Application app;
    private SosStore store;
    private ServiceController<SosService> service;
    private final List<ActivityController<SosActivity>> screens = new ArrayList<>();

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.POST_NOTIFICATIONS);
        ShadowSubscriptionManager.setDefaultSmsSubscriptionId(SIM);
        Notifications.createChannels(app);
        store = SosStore.get(app);
        store.clear();
        store.setUser("user-1");
        store.setUserName("Anika");
        store.setMessage("Save me");
        store.setContacts(Collections.singletonList(new Contact("Ma", "+8801711111111")));
        smsManager().reset();
        SmsGateway.limit = new SmsLimit();
        ShadowChoreographer.setPaused(true); // Animations must not make the clock run faster.
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
    }

    @After
    public void tearDown() {
        for (ActivityController<SosActivity> screen : screens) screen.pause().stop().destroy();
        if (service != null) {
            deliver("cancel");
            deliver("stop");
            service.destroy();
        }
        store.clear();
    }

    @Test
    public void waitsInTheBackgroundWithItsOwnNotification() {
        deliver("refresh");
        assertEquals(Notifications.GUARD, shadowOf(service.get()).getLastForegroundNotificationId());
        assertFalse(shadowOf(service.get()).isStoppedBySelf());
    }

    @Test
    public void staysOnForVoiceSosAlone() {
        app.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE).edit()
                .putInt(SosService.SETTING_SHAKES, 0).putInt(SosService.SETTING_PRESSES, 0).commit();
        VoiceSos.turnOn(app, CallLanguage.ENGLISH);
        deliver("refresh");
        assertFalse(shadowOf(service.get()).isStoppedBySelf());
        assertEquals("Call for help loudly, two times, to send an SOS", shadowOf(service.get())
                .getLastForegroundNotification().extras.getString(Notification.EXTRA_TEXT));
        VoiceSos.turnOff(app);
        deliver("refresh");
        assertTrue(shadowOf(service.get()).isStoppedBySelf());
    }

    @Test
    public void saysSoWhenAnSosCouldNotReachAnyone() {
        shadowOf(app).denyPermissions(Manifest.permission.SEND_SMS);
        deliver("refresh");
        Notification notification = shadowOf(service.get()).getLastForegroundNotification();
        assertEquals(app.getString(R.string.guard_no_sms),
                String.valueOf(notification.extras.getCharSequence(Notification.EXTRA_TEXT)));
        assertEquals(Screen.SETUP.name(), shadowOf(notification.contentIntent).getSavedIntent()
                .getStringExtra(ScreenActivity.EXTRA_SCREEN));
    }

    @Test
    public void countdownIsSilentUnlessTheUserWantsABeep() {
        ShadowToneGenerator.reset();
        trigger();
        wait(3_000);
        assertEquals(0, ShadowToneGenerator.getPlayedTones().size());

        app.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE).edit().putBoolean("sound", true).commit();
        wait(2_000);
        assertEquals(2, ShadowToneGenerator.getPlayedTones().size());
    }

    @Test
    public void stopsWhenEveryTriggerIsOff() {
        app.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE).edit()
                .putInt(SosService.SETTING_SHAKES, 0).putInt(SosService.SETTING_PRESSES, 0).commit();
        deliver("refresh");
        assertTrue(shadowOf(service.get()).isStoppedBySelf());
    }

    @Test
    public void thePhoneMaySleepUntilAnSosStarts() {
        TriggerSensorsTest.addWaking(app, 3000);
        deliver("refresh");
        assertFalse(ShadowPowerManager.getLatestWakeLock().isHeld());
        trigger();
        assertTrue(ShadowPowerManager.getLatestWakeLock().isHeld());
        deliver("cancel");
        assertFalse(ShadowPowerManager.getLatestWakeLock().isHeld());
    }

    @Test
    public void onOtherPhonesShakingKeepsThePhoneAwake() {
        shadowOf(app.getSystemService(SensorManager.class))
                .addSensor(ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER));
        deliver("refresh");
        assertTrue(ShadowPowerManager.getLatestWakeLock().isHeld());
        app.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE).edit()
                .putInt(SosService.SETTING_SHAKES, 0).commit();
        deliver("refresh");
        assertFalse(ShadowPowerManager.getLatestWakeLock().isHeld());
    }

    @Test
    public void stopsAfterLogout() {
        deliver("refresh");
        store.clear();
        deliver("refresh");
        assertTrue(shadowOf(service.get()).isStoppedBySelf());
    }

    @Test
    public void pressingThePowerButtonQuicklyStartsTheCountdown() {
        deliver("refresh");
        for (int i = 0; i < 3; i++) {
            app.sendBroadcast(new Intent(i % 2 == 0 ? Intent.ACTION_SCREEN_OFF : Intent.ACTION_SCREEN_ON));
            wait(300);
        }
        assertEquals(Phase.COUNTDOWN, state().phase);
        assertEquals(SosTrigger.POWER_BUTTON, state().trigger);
    }

    @Test
    public void countdownShowsItselfOverTheLockScreen() {
        trigger();
        Notification notification = shadowOf(service.get()).getLastForegroundNotification();
        assertEquals(Notifications.SOS, shadowOf(service.get()).getLastForegroundNotificationId());
        assertNotNull(notification.fullScreenIntent);
        assertEquals("cancel and send now", 2, notification.actions.length);
        assertEquals(SosActivity.class.getName(),
                shadowOf(app).getNextStartedActivity().getComponent().getClassName());
    }

    @Test
    public void sendsTheAlertAndReportsWhatHappened() {
        trigger();
        wait(9_500);
        assertNull(smsManager().getLastSentMultipartTextMessageParams());
        wait(1_000);

        ShadowSmsManager.TextMultipartParams sms = smsManager().getLastSentMultipartTextMessageParams();
        assertEquals("+8801711111111", sms.getDestinationAddress());
        assertTrue(sms.getParts().get(0).startsWith("EMERGENCY from Anika: Save me"));
        assertEquals(Delivery.SENDING, state().people.get(0).delivery);

        answer(sms, Activity.RESULT_OK);
        assertEquals(Delivery.SENT, state().people.get(0).delivery);
        assertEquals("1 of 1 contacts alerted", notificationText());
    }

    @Test
    public void phoneWithoutSimKeepsTryingInsteadOfCrashing() {
        ShadowSubscriptionManager.setDefaultSmsSubscriptionId(-1);
        trigger();
        wait(10_500);
        assertEquals(Phase.ACTIVE, state().phase);
        assertEquals(Delivery.RETRYING, state().people.get(0).delivery);
    }

    @Test
    public void failedSmsIsSentAgain() {
        trigger();
        wait(10_500);
        ShadowSmsManager.TextMultipartParams first = smsManager().getLastSentMultipartTextMessageParams();
        smsManager().reset();
        answer(first, SmsManager.RESULT_ERROR_GENERIC_FAILURE);
        assertEquals(Delivery.RETRYING, state().people.get(0).delivery);

        shadowOf(app.getSystemService(TelephonyManager.class)).setNetworkOperator("47001");
        wait(10_500);
        assertNotNull(smsManager().getLastSentMultipartTextMessageParams());
    }

    @Test
    public void missingSmsPermissionIsReportedAndFixable() {
        shadowOf(app).denyPermissions(Manifest.permission.SEND_SMS);
        trigger();
        wait(10_500);
        assertNull(smsManager().getLastSentMultipartTextMessageParams());
        assertEquals(app.getString(R.string.sos_needs_sms_permission), notificationText());

        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS);
        deliver("refresh");
        assertNotNull(smsManager().getLastSentMultipartTextMessageParams());
    }

    @Test
    public void cancelReturnsToWaiting() {
        trigger();
        wait(3_000);
        deliver("cancel");
        wait(60_000);
        assertEquals(Phase.IDLE, state().phase);
        assertNull(smsManager().getLastSentMultipartTextMessageParams());
        assertEquals(Notifications.GUARD, shadowOf(service.get()).getLastForegroundNotificationId());
    }

    @Test
    public void sosGoesOnAfterAndroidKilledTheApp() {
        trigger();
        wait(4_000);
        service.destroy(); // Nothing was cancelled, so the stored SOS is still open.
        assertNotNull(store.activeSos(System.currentTimeMillis()));

        service = Robolectric.buildService(SosService.class).create();
        service.get().onStartCommand(null, 0, 1); // How Android restarts it.
        assertEquals(Phase.COUNTDOWN, state().phase);
        wait(10_500);
        assertNotNull(smsManager().getLastSentMultipartTextMessageParams());
    }

    @Test
    public void sosInterruptedLongAgoIsNotResumed() {
        trigger();
        long now = System.currentTimeMillis();
        assertNotNull(store.activeSos(now + 29 * 60_000));
        assertNull(store.activeSos(now + 31 * 60_000));
    }

    @Test
    public void screenFollowsTheSos() {
        trigger();
        SosActivity activity = openScreen();
        assertEquals("10", textOf(activity, R.id.tv_sos_countdown));
        assertEquals("Ma will get an SMS with your location", textOf(activity, R.id.tv_countdown_people));
        assertEquals(View.GONE, activity.findViewById(R.id.scroll_sos).getVisibility());

        activity.getOnBackPressedDispatcher().onBackPressed();
        assertFalse("leaving must not look like cancelling", activity.isFinishing());

        wait(10_500);
        assertEquals(View.VISIBLE, activity.findViewById(R.id.scroll_sos).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.group_countdown).getVisibility());
        assertEquals("Alerting Ma…", textOf(activity, R.id.tv_sos_title));
        assertEquals("Ma", textOf(activity, R.id.tv_person_name));
        assertEquals("Sending…", textOf(activity, R.id.tv_person_delivery));

        answer(smsManager().getLastSentMultipartTextMessageParams(), Activity.RESULT_OK);
        assertEquals("Sent", textOf(activity, R.id.tv_person_delivery));
        assertEquals("SOS sent to Ma", textOf(activity, R.id.tv_sos_title));

        deliver("stop");
        assertTrue(activity.isFinishing());
    }

    @Test
    public void theScreenOffersTheEmergencyNumberOfTheCountry() {
        beIn("us");
        trigger();
        wait(10_500);
        SosActivity activity = openScreen();
        assertEquals("Call 911", textOf(activity, R.id.btn_sos_call));
        assertEquals(View.GONE, activity.findViewById(R.id.btn_sos_ambulance).getVisibility());
        activity.findViewById(R.id.btn_sos_call).performClick();
        assertEquals("911", numberOf(nextActivity(Intent.ACTION_DIAL)));
        assertNotNull("the app's own calls must not get in the way", nextService("stop_calls"));

        beIn("jp");
        activity = openScreen();
        assertEquals("Police: 110", textOf(activity, R.id.btn_sos_call));
        assertEquals("Ambulance: 119", textOf(activity, R.id.btn_sos_ambulance));
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land")
    public void onItsSideThePhoneStillShowsTheWholeCountdown() {
        trigger();
        SosActivity activity = openScreen();
        View root = activity.findViewById(R.id.sos_root);
        for (int i = 0; i < 2; i++) { // The ring gets its size after the first time.
            root.requestLayout();
            root.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 640, 300);
            wait(100);
        }
        View frame = activity.findViewById(R.id.frame_countdown);
        View ring = activity.findViewById(R.id.progress_countdown);
        assertTrue("the ring fits into its frame", ring.getHeight() > 60 && ring.getHeight() <= frame.getHeight());
        View cancel = activity.findViewById(R.id.btn_sos_cancel);
        View now = activity.findViewById(R.id.btn_sos_send_now);
        assertEquals("next to each other", cancel.getTop(), now.getTop());
        assertEquals(cancel.getWidth(), now.getWidth(), 1);
        assertEquals(cancel.getHeight(), now.getHeight());
    }

    @Test
    public void theScreenSaysWhereTheUserIs() {
        store.setLastLocation(new SosLocation(23.81032, 90.41253, 18, System.currentTimeMillis()));
        trigger();
        wait(10_500);
        SosActivity activity = openScreen();
        assertEquals("without an address, its numbers can be read out", "23.81032, 90.41253",
                textOf(activity, R.id.tv_sos_address));
        assertTrue(textOf(activity, R.id.tv_sos_location).startsWith("Within 18 m, at "));
    }

    @Test
    public void contactsAreCalledUntilTheUserHasHadEnough() {
        shadowOf(app.getPackageManager()).setSystemFeature(PackageManager.FEATURE_TELEPHONY, true);
        shadowOf(app).grantPermissions(PhoneCalls.PERMISSIONS);
        shadowOf(app.getSystemService(TelephonyManager.class)).setNetworkOperator("47001"); // There is a network.
        trigger();
        wait(10_500);
        SosActivity activity = openScreen();
        assertEquals("Calling Ma in 15 seconds", textOf(activity, R.id.tv_sos_calls));
        wait(15_000);
        assertEquals("+8801711111111", telecom().getOnlyOutgoingCall().address.getSchemeSpecificPart());
        assertEquals("Calling Ma…", textOf(activity, R.id.tv_sos_calls));
        assertTrue(textOf(activity, R.id.tv_person_delivery).endsWith("called once"));

        activity.findViewById(R.id.btn_sos_calls).performClick();
        assertNotNull(nextService("stop_calls"));
        deliver("stop_calls");
        assertEquals("Your contacts are not being called", textOf(activity, R.id.tv_sos_calls));
        wait(60_000);
        assertEquals(1, telecom().getAllOutgoingCalls().size());
        deliver("call");
        wait(1_100);
        assertEquals(2, telecom().getAllOutgoingCalls().size());
    }

    @Test
    public void withoutPermissionNobodyIsCalled() {
        shadowOf(app.getPackageManager()).setSystemFeature(PackageManager.FEATURE_TELEPHONY, true);
        trigger();
        wait(60_000);
        assertTrue(telecom().getAllOutgoingCalls().isEmpty());
        SosActivity activity = openScreen();
        assertEquals(View.GONE, activity.findViewById(R.id.group_calls).getVisibility());
        activity.findViewById(R.id.btn_person_call).performClick();
        assertEquals("the phone app opens instead", "+8801711111111", numberOf(nextActivity(Intent.ACTION_DIAL)));
    }

    @Test
    public void everyoneAlertedHearsThatItIsOver() {
        trigger();
        wait(10_500);
        answer(smsManager().getLastSentMultipartTextMessageParams(), Activity.RESULT_OK);
        smsManager().reset();
        SosActivity activity = openScreen();
        activity.findViewById(R.id.btn_sos_stop).performClick();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        wait(100);
        assertNotNull(nextService("stop_safe"));

        deliver("stop_safe");
        assertEquals(Phase.IDLE, state().phase);
        ShadowSmsManager.TextMultipartParams sms = smsManager().getLastSentMultipartTextMessageParams();
        assertEquals("+8801711111111", sms.getDestinationAddress());
        assertEquals("Anika is safe now. The SOS is over.", sms.getParts().get(0));
    }

    @Test
    public void theAllClearWaitsForAndroidsLimit() {
        endWithRoomForOne();
        assertEquals("+8801711111111", smsManager().getLastSentMultipartTextMessageParams().getDestinationAddress());
        smsManager().reset();
        wait((int) SmsLimit.PERIOD_MS - 1000);
        assertNull(smsManager().getLastSentMultipartTextMessageParams());
        assertTrue("the phone must not fall asleep over it", ShadowPowerManager.getLatestWakeLock().isHeld());
        wait(2000);
        ShadowSmsManager.TextMultipartParams sms = smsManager().getLastSentMultipartTextMessageParams();
        assertEquals("+8801722222222", sms.getDestinationAddress());
        assertEquals("Anika is safe now. The SOS is over.", sms.getParts().get(0));
    }

    @Test
    public void theAllClearIsNotSentOnceAnotherSosIsRunning() {
        endWithRoomForOne();
        SmsGateway.limit = new SmsLimit(); // So that the new alert goes out at once, long before the rest
        trigger();
        deliver("send_now");
        assertEquals(Phase.ACTIVE, state().phase);
        assertTrue(smsManager().getLastSentMultipartTextMessageParams().getParts().get(0).startsWith("EMERGENCY"));
        for (int token = 3; token <= 4; token++) service.get().onSmsSent(token);
        for (int second = 0; second < 70; second++) {
            smsManager().reset();
            wait(1000);
            ShadowSmsManager.TextMultipartParams sms = smsManager().getLastSentMultipartTextMessageParams();
            if (sms != null) assertFalse(sms.getParts().get(0), sms.getParts().get(0).contains("safe"));
        }
    }

    /** Two people were alerted, and Android lets only one more SMS through for now. */
    private void endWithRoomForOne() {
        store.setContacts(List.of(new Contact("Ma", "+8801711111111"), new Contact("Baba", "+8801722222222")));
        trigger();
        wait(10_500);
        SmsManager both = app.getSystemService(SmsManager.class).createForSubscriptionId(SIM);
        assertNotNull(shadowOf(both).getLastSentMultipartTextMessageParams());
        for (int token = 1; token <= 2; token++) service.get().onSmsSent(token);
        SmsGateway.limit = new SmsLimit();
        SmsGateway.limit.add(SmsLimit.MAX - 1, SystemClock.elapsedRealtime());
        smsManager().reset();
        deliver("stop_safe");
    }

    @Test
    public void theSosCanEndWithoutAMessage() {
        trigger();
        wait(10_500);
        answer(smsManager().getLastSentMultipartTextMessageParams(), Activity.RESULT_OK);
        smsManager().reset();
        deliver("stop");
        assertEquals(Phase.IDLE, state().phase);
        assertNull(smsManager().getLastSentMultipartTextMessageParams());
    }

    @Test
    public void withoutContactsTheScreenSaysWhatToDo() {
        beIn("bd");
        store.setContacts(Collections.<Contact>emptyList());
        trigger();
        SosActivity activity = openScreen();
        assertTrue(textOf(activity, R.id.tv_countdown_people).contains("Call 999"));
        wait(10_500);
        assertEquals("SOS is running", textOf(activity, R.id.tv_sos_title));
        assertTrue(textOf(activity, R.id.tv_sos_subtitle).contains("Call 999"));
        assertEquals(0, ((ViewGroup) activity.findViewById(R.id.list_sos_people)).getChildCount());
    }

    @Test
    public void aRunningSosCanNeedThePin() {
        SosPin.set(app, "2468");
        assertEquals(SosPin.Check.WRONG, SosPin.check(app, "1111"));
        assertEquals(SosPin.Check.CORRECT, SosPin.check(app, "2468"));
        assertFalse("not stored as it is", store.pinHash().contains("2468"));

        trigger();
        wait(10_500);
        SosActivity activity = openScreen();
        activity.findViewById(R.id.btn_sos_stop).performClick();
        AlertDialog question = (AlertDialog) ShadowDialog.getLatestDialog();
        EditText pin = question.findViewById(R.id.et_pin);

        pin.setText("9999");
        question.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        wait(100);
        assertTrue(question.isShowing());
        assertEquals(Phase.ACTIVE, state().phase);

        pin.setText("2468");
        question.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        wait(100);
        AlertDialog how = (AlertDialog) ShadowDialog.getLatestDialog();
        how.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        wait(100);
        assertNotNull("the SOS is stopped", nextService("stop"));
        SosPin.set(app, null);
    }

    @Test
    public void guessingThePinIsSlowedDown() {
        SosPin.set(app, "2468");
        for (int i = 0; i < 4; i++) assertEquals(SosPin.Check.WRONG, SosPin.check(app, "000" + i));
        assertEquals(SosPin.Check.LOCKED, SosPin.check(app, "0004"));
        assertEquals("even the right one has to wait", SosPin.Check.LOCKED, SosPin.check(app, "2468"));
        wait(31_000);
        assertEquals(SosPin.Check.CORRECT, SosPin.check(app, "2468"));
    }

    // --- helpers ---

    private void trigger() {
        deliver(new Intent("trigger").putExtra("trigger", SosTrigger.SHAKE.name()));
    }

    private void deliver(String action) {
        deliver(new Intent(action));
    }

    private void deliver(Intent intent) {
        if (service == null) service = Robolectric.buildService(SosService.class).create();
        service.get().onStartCommand(intent, 0, 1);
        shadowOf(Looper.getMainLooper()).idle();
    }

    /** In small steps, because Android puts off other work until the screen has been drawn. */
    private static void wait(int ms) {
        for (int passed = 0; passed < ms; passed += 100) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));
        }
    }

    /** Plays the part of the modem, which reports the result of each SMS. */
    private void answer(ShadowSmsManager.TextMultipartParams sms, int result) {
        for (PendingIntent report : sms.getSentIntents()) {
            app.sendOrderedBroadcast(shadowOf(report).getSavedIntent(), null, null, null, result, null, null);
        }
        shadowOf(Looper.getMainLooper()).idle();
    }

    private SosActivity openScreen() {
        ActivityController<SosActivity> screen = Robolectric.buildActivity(SosActivity.class).setup();
        screens.add(screen);
        return screen.get();
    }

    private static String numberOf(Intent call) {
        return call.getData().getSchemeSpecificPart();
    }

    private void beIn(String country) {
        shadowOf(app.getSystemService(TelephonyManager.class)).setNetworkCountryIso(country);
    }

    private ShadowTelecomManager telecom() {
        return shadowOf(app.getSystemService(TelecomManager.class));
    }

    /** The next one with this action, or null. */
    private Intent nextService(String action) {
        Intent next = shadowOf(app).getNextStartedService();
        while (next != null && !action.equals(next.getAction())) next = shadowOf(app).getNextStartedService();
        return next;
    }

    private Intent nextActivity(String action) {
        Intent next = shadowOf(app).getNextStartedActivity();
        while (next != null && !action.equals(next.getAction())) next = shadowOf(app).getNextStartedActivity();
        return next;
    }

    private ShadowSmsManager smsManager() {
        return shadowOf(app.getSystemService(SmsManager.class).createForSubscriptionId(SIM));
    }

    private static SosState state() {
        return SosService.state().getValue();
    }

    private String notificationText() {
        return String.valueOf(shadowOf(app.getSystemService(NotificationManager.class))
                .getNotification(Notifications.SOS).extras.getCharSequence(Notification.EXTRA_TEXT));
    }

    private static String textOf(Activity activity, int id) {
        return ((TextView) activity.findViewById(id)).getText().toString();
    }
}
