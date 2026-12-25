package com.example.safetyapp.voice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.ActivityManager;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import com.example.safetyapp.sos.Notifications;
import com.example.safetyapp.sos.SosService;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowPowerManager;
import org.robolectric.shadows.ShadowService;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Runs the real service. The test takes the place of the listener, and says what was heard. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class VoiceServiceTest {

    private static final Intent TRIAL = new Intent(VoiceService.ACTION_TRIAL);
    private static final Intent REST = new Intent(VoiceService.ACTION_REST);

    private Application app;
    private ServiceController<VoiceService> service;
    private CallListener.Listener ear;
    private final List<CallLanguage> opened = new ArrayList<>();
    private final List<Object> shown = new ArrayList<>();
    private final VoiceTrial.Listener screen = new VoiceTrial.Listener() {
        @Override
        public void onState(VoiceState state) {
            shown.add(state);
        }

        @Override
        public void onCall(boolean isAlarm) {
            shown.add(isAlarm);
        }
    };

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        shadowOf(app).grantPermissions(android.Manifest.permission.RECORD_AUDIO,
                android.Manifest.permission.POST_NOTIFICATIONS);
        Notifications.createChannels(app);
        VoiceFiles.place = "http://127.0.0.1:1/"; // Nobody answers there.
        VoiceService.listeners = (context, language, listener) -> {
            opened.add(language);
            ear = listener;
            return new CallListener(() -> {
                throw new IOException("This one is not used");
            }, null, new SilentListener());
        };
        service = Robolectric.buildService(VoiceService.class).create();
    }

    private static final class SilentListener implements CallListener.Listener {
        @Override
        public void onState(VoiceState state) {
        }

        @Override
        public void onCall(long soundMs) {
        }
    }

    @After
    public void tearDown() {
        service.destroy();
        VoiceLoad.cancel();
        VoiceService.listeners = CallListener::new;
    }

    @Test
    public void theSecondCallStartsAnSos() {
        listen(CallLanguage.BANGLA, false);
        assertEquals(Collections.singletonList(CallLanguage.BANGLA), opened);
        ear.onState(VoiceState.LISTENING);
        ear.onCall(1_000);
        assertNull(nextSos());
        ear.onCall(2_500);
        assertEquals("VOICE", nextSos());
        ear.onCall(3_500);
        assertNull(nextSos());
    }

    @Test
    public void showsWhatItIsDoing() {
        listen(CallLanguage.ENGLISH, false);
        assertEquals(Notifications.VOICE, shadowOf(service.get()).getLastForegroundNotificationId());
        assertEquals("One moment…", shadowOf(service.get()).getLastForegroundNotification()
                .extras.getString(Notification.EXTRA_TEXT));
        ear.onState(VoiceState.LISTENING);
        assertEquals("Listening for your call", text(Notifications.VOICE));
        ear.onState(VoiceState.DEAF);
        assertEquals("Cannot hear anything", text(Notifications.VOICE));
        ear.onState(VoiceState.TOO_SLOW);
        assertEquals("This phone is too slow for Voice SOS", text(Notifications.VOICE));
    }

    @Test
    public void nothingIsSentWhileTheUserTriesItOut() {
        listen(CallLanguage.ENGLISH, false);
        ear.onState(VoiceState.LISTENING);
        ear.onCall(1_000);
        IBinder door = service.get().onBind(TRIAL);
        VoiceTrial trial = visit(door);
        ear.onCall(2_000);
        ear.onCall(3_000);
        ear.onCall(2_500); // Found late: the screen goes on saying that it works.
        ear.onCall(4_000);
        ear.onCall(5_000);
        idle();
        assertNull(nextSos());
        // The next attempt can follow at once.
        assertEquals(Arrays.asList(VoiceState.LISTENING, false, true, false, true), shown);

        trial.close();
        service.get().onUnbind(TRIAL);
        ear.onCall(20_000);
        ear.onCall(21_000);
        assertEquals("VOICE", nextSos());
        idle();
        assertEquals(5, shown.size());
    }

    @Test
    public void theScreenCanComeBack() {
        listen(CallLanguage.ENGLISH, false);
        VoiceTrial first = visit(service.get().onBind(TRIAL));
        first.close();
        assertTrue(service.get().onUnbind(TRIAL));
        service.get().onRebind(TRIAL);
        visit(service.get().onBind(TRIAL));
        ear.onState(VoiceState.LISTENING);
        idle();
        assertEquals(Arrays.asList(VoiceState.STARTING, VoiceState.STARTING, VoiceState.LISTENING), shown);
    }

    @Test
    public void givesTheMicrophoneToOthersAndTakesItBack() {
        listen(CallLanguage.ENGLISH, false);
        ear.onState(VoiceState.LISTENING);
        service.get().onBind(REST);
        assertEquals("Cannot hear anything", text(Notifications.VOICE));
        listen(CallLanguage.ENGLISH, false); // The app is opened again in the meantime.
        assertEquals(1, opened.size());
        service.get().onUnbind(REST);
        assertEquals(2, opened.size());
        service.get().onRebind(REST);
        service.get().onUnbind(REST);
        assertEquals(3, opened.size());
    }

    @Test
    public void keepsThePhoneAwakeOnlyWhileAndroidDoesNot() {
        listen(CallLanguage.ENGLISH, false);
        PowerManager.WakeLock awake = ShadowPowerManager.getLatestWakeLock();
        assertTrue(awake.isHeld());
        ear.onState(VoiceState.LISTENING);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(2));
        assertFalse(awake.isHeld()); // The recording keeps it awake now.
        ear.onState(VoiceState.DEAF);
        assertTrue(awake.isHeld()); // To try again.
    }

    @Test
    public void openingTheAppAgainChangesNothingUnlessThereIsAReason() {
        listen(CallLanguage.ENGLISH, false);
        ear.onState(VoiceState.LISTENING);
        listen(CallLanguage.ENGLISH, false);
        assertEquals(1, opened.size());
        listen(CallLanguage.BANGLA, false);
        ear.onState(VoiceState.DEAF);
        listen(CallLanguage.BANGLA, false); // Now that a screen is visible, there may be a microphone.
        assertEquals(Arrays.asList(CallLanguage.ENGLISH, CallLanguage.BANGLA, CallLanguage.BANGLA), opened);
    }

    @Test
    public void givesUpWhenTheEngineCrashesEveryTime() {
        for (int i = 0; i < 3; i++) {
            listen(CallLanguage.ENGLISH, false);
            service = Robolectric.buildService(VoiceService.class).create(); // The process is gone, without a goodbye.
        }
        VoiceTrial trial = visit(service.get().onBind(TRIAL));
        listen(CallLanguage.ENGLISH, false);
        idle();
        assertEquals(3, opened.size());
        assertEquals(VoiceState.BROKEN, shown.get(shown.size() - 1));
        assertTrue(shadowOf(service.get()).isStoppedBySelf());
        assertEquals("Voice SOS does not work on this phone", text(Notifications.VOICE));
        trial.onServiceDisconnected(null);
        assertEquals(VoiceState.BROKEN, shown.get(shown.size() - 1)); // The screen still shows why.

        service = Robolectric.buildService(VoiceService.class).create();
        listen(CallLanguage.ENGLISH, true); // The user has turned it off and on.
        assertEquals(4, opened.size());
    }

    @Test
    public void aStartDuringACallIsNotACrash() {
        for (int i = 0; i < 5; i++) {
            listen(CallLanguage.ENGLISH, false);
            ear.onState(VoiceState.DEAF);
        }
        assertEquals(5, opened.size());
    }

    @Test
    public void goesOnWithTheSavedLanguageWhenAndroidRestartsIt() {
        VoiceSos.setLanguage(app, CallLanguage.BANGLA);
        assertEquals(Service.START_STICKY, service.get().onStartCommand(null, 0, 1));
        assertEquals(Collections.singletonList(CallLanguage.BANGLA), opened);
    }

    @Test
    @Config(shadows = NoForeground.class)
    public void asksTheUserWhenAndroidRefusesTheMicrophone() {
        assertEquals(Service.START_NOT_STICKY, service.get().onStartCommand(null, 0, 1));
        assertTrue(opened.isEmpty());
        assertTrue(shadowOf(service.get()).isStoppedBySelf());
        assertEquals("Open Nirvoy to turn it back on", text(Notifications.VOICE_PAUSED));
    }

    /** As since Android 14, for a microphone in the background. */
    @Implements(Service.class)
    public static class NoForeground extends ShadowService {
        @Implementation
        protected void startForeground(int id, Notification notification, int type) {
            throw new SecurityException("Not in the background");
        }
    }

    // --- On, off, and what is still missing ---

    @Test
    public void startsOnlyWhenEverythingIsThere() {
        VoiceSos.start(app);
        assertNull(nextVoiceStart()); // Off.
        VoiceSos.turnOn(app, CallLanguage.BANGLA);
        assertNull(nextVoiceStart());
        assertFalse(VoiceSos.isReady(app));
        assertNotNull(VoiceLoad.current().getValue()); // The voice file is on its way.
        assertTrue(folder(CallLanguage.BANGLA).mkdirs());
        VoiceSos.start(app);
        assertEquals("BANGLA", nextVoiceStart().getStringExtra("language"));

        shadowOf(app).denyPermissions(android.Manifest.permission.RECORD_AUDIO);
        VoiceSos.start(app);
        assertNull(nextVoiceStart());
    }

    @Test
    public void saysWhenTheVoiceFileDoesNotArrive() throws Exception {
        VoiceSos.turnOn(app, CallLanguage.ENGLISH);
        for (long end = System.nanoTime() + 20_000_000_000L; VoiceLoad.current().getValue().problem == 0; Thread.sleep(20)) {
            assertTrue(System.nanoTime() < end);
            idle();
        }
        assertEquals(com.example.safetyapp.R.string.voice_no_internet, VoiceLoad.current().getValue().problem);
        assertEquals("Open Nirvoy to turn it back on", text(Notifications.VOICE_PAUSED)); // No screen is open.
        VoiceSos.turnOff(app);
        assertNull(VoiceLoad.current().getValue());
        assertNull(notification(Notifications.VOICE_PAUSED));
    }

    @Test
    public void tellsOnceWhenThePhoneHasStoppedIt() {
        VoiceSos.look(app);
        assertNull(notification(Notifications.VOICE_PAUSED)); // It is off.
        beOn();
        ActivityManager.RunningServiceInfo running = new ActivityManager.RunningServiceInfo();
        running.service = new ComponentName(app, VoiceService.class);
        shadowOf(app.getSystemService(ActivityManager.class)).setServices(Collections.singletonList(running));
        VoiceSos.look(app);
        assertNull(notification(Notifications.VOICE_PAUSED));

        shadowOf(app.getSystemService(ActivityManager.class)).setServices(Collections.emptyList());
        VoiceSos.look(app);
        assertEquals("Voice SOS is paused", notification(Notifications.VOICE_PAUSED).extras.getString(Notification.EXTRA_TITLE));
        app.getSystemService(NotificationManager.class).cancelAll();
        VoiceSos.look(app);
        assertNull(notification(Notifications.VOICE_PAUSED));
        VoiceSos.start(app);
        VoiceSos.look(app);
        assertNotNull(notification(Notifications.VOICE_PAUSED));
    }

    @Test
    public void afterARestartOfThePhoneOnlyTheUserCanBringTheMicrophoneBack() {
        beOn();
        VoiceSos.onPhoneStarted(app);
        assertNull(nextVoiceStart());
        assertEquals("Open Nirvoy to turn it back on", text(Notifications.VOICE_PAUSED));
        VoiceSos.start(app);
        assertNotNull(nextVoiceStart());
        assertNull(notification(Notifications.VOICE_PAUSED));
    }

    @Test
    @Config(sdk = 29)
    public void onOlderPhonesItComesBackByItself() {
        beOn();
        VoiceSos.onPhoneStarted(app);
        assertNotNull(nextVoiceStart());
    }

    private void beOn() {
        assertTrue(folder(CallLanguage.ENGLISH).mkdirs());
        VoiceSos.turnOn(app, CallLanguage.ENGLISH);
        assertNotNull(nextVoiceStart());
    }

    private File folder(CallLanguage language) {
        return VoiceFiles.folder(app, language);
    }

    private void listen(CallLanguage language, boolean isNew) {
        service.get().onStartCommand(VoiceService.listen(app, language, isNew), 0, 1);
    }

    /** As when the voice screen is opened. */
    private VoiceTrial visit(IBinder door) {
        shadowOf(app).setComponentNameAndServiceForBindService(new ComponentName(app, VoiceService.class), door);
        VoiceTrial trial = new VoiceTrial(app, screen);
        idle();
        return trial;
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private String nextSos() {
        for (Intent next; (next = shadowOf(app).getNextStartedService()) != null; ) {
            if (next.getComponent().getClassName().equals(SosService.class.getName())) return next.getStringExtra("trigger");
        }
        return null;
    }

    private Intent nextVoiceStart() {
        for (Intent next; (next = shadowOf(app).getNextStartedService()) != null; ) {
            if (next.getComponent().getClassName().equals(VoiceService.class.getName())) return next;
        }
        return null;
    }

    private String text(int id) {
        return notification(id).extras.getString(Notification.EXTRA_TEXT);
    }

    private Notification notification(int id) {
        return shadowOf((NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE)).getNotification(id);
    }
}
