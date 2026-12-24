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
import android.os.Looper;
import android.telephony.SmsManager;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;
import com.example.safetyapp.ScreenActivity;
import com.example.safetyapp.sos.SosState.Delivery;
import com.example.safetyapp.sos.SosState.Phase;
import com.example.safetyapp.ui.Screen;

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
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowSmsManager;
import org.robolectric.shadows.ShadowSubscriptionManager;
import org.robolectric.shadows.ShadowToneGenerator;

import java.time.Duration;
import java.util.Collections;

/** Runs the real service and screen. A plain Application is used, so nothing talks to Firebase. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class SosServiceTest {

    private static final int SIM = 1;

    private Application app;
    private SosStore store;
    private ServiceController<SosService> service;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.POST_NOTIFICATIONS);
        ShadowSubscriptionManager.setDefaultSmsSubscriptionId(SIM);
        Notifications.createChannels(app);
        store = SosStore.get(app);
        store.clear();
        store.setUser("user-1");
        store.setUserName("Munna");
        store.setMessage("Save me");
        store.setContacts(Collections.singletonList(new Contact("Ma", "+8801711111111")));
        smsManager().reset();
    }

    @After
    public void tearDown() {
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
        assertTrue(sms.getParts().get(0).startsWith("EMERGENCY from Munna: Save me"));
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

        shadowOf(app.getSystemService(android.telephony.TelephonyManager.class)).setNetworkOperator("47001");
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
        ActivityController<SosActivity> screen = Robolectric.buildActivity(SosActivity.class).setup();
        SosActivity activity = screen.get();
        assertEquals("10", textOf(activity, R.id.tv_sos_countdown));
        assertEquals("Alerting Ma", textOf(activity, R.id.tv_sos_subtitle));
        assertEquals(View.GONE, activity.findViewById(R.id.group_active).getVisibility());

        activity.getOnBackPressedDispatcher().onBackPressed();
        assertFalse("leaving must not look like cancelling", activity.isFinishing());

        wait(10_500);
        assertEquals(View.VISIBLE, activity.findViewById(R.id.group_active).getVisibility());
        assertEquals("SOS active", textOf(activity, R.id.tv_sos_title));
        assertEquals("Ma", textOf(activity, R.id.tv_person_name));
        assertEquals("Sending…", textOf(activity, R.id.tv_person_delivery));

        answer(smsManager().getLastSentMultipartTextMessageParams(), Activity.RESULT_OK);
        assertEquals("Sent", textOf(activity, R.id.tv_person_delivery));

        deliver("stop");
        assertTrue(activity.isFinishing());
        screen.pause().stop().destroy();
    }

    @Test
    public void aRunningSosCanNeedThePin() {
        SosPin.set(app, "2468");
        assertEquals(SosPin.Check.WRONG, SosPin.check(app, "1111"));
        assertEquals(SosPin.Check.CORRECT, SosPin.check(app, "2468"));
        assertFalse("not stored as it is", store.pinHash().contains("2468"));

        trigger();
        wait(10_500);
        SosActivity activity = Robolectric.buildActivity(SosActivity.class).setup().get();
        activity.findViewById(R.id.btn_sos_stop).performClick();
        AlertDialog question = (AlertDialog) ShadowDialog.getLatestDialog();
        EditText pin = question.findViewById(R.id.et_pin);

        pin.setText("9999");
        question.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(question.isShowing());
        assertEquals(Phase.ACTIVE, state().phase);

        pin.setText("2468");
        question.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        Intent stop = shadowOf(app).getNextStartedService();
        while (stop != null && !"stop".equals(stop.getAction())) stop = shadowOf(app).getNextStartedService();
        assertNotNull("the SOS is stopped", stop);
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

    private static void wait(int ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    /** Plays the part of the modem, which reports the result of each SMS. */
    private void answer(ShadowSmsManager.TextMultipartParams sms, int result) {
        for (PendingIntent report : sms.getSentIntents()) {
            app.sendOrderedBroadcast(shadowOf(report).getSavedIntent(), null, null, null, result, null, null);
        }
        shadowOf(Looper.getMainLooper()).idle();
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
