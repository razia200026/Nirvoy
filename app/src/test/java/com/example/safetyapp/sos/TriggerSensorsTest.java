package com.example.safetyapp.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.SensorEventBuilder;
import org.robolectric.shadows.ShadowSensor;
import org.robolectric.shadows.ShadowSensorManager;
import org.robolectric.shadows.ShadowSystemClock;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Phones with and without a motion sensor that wakes them. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, shadows = TriggerSensorsTest.Sensors.class)
public class TriggerSensorsTest {

    /** Also remembers how long movements may be held back. */
    @Implements(SensorManager.class)
    public static class Sensors extends ShadowSensorManager {
        final List<Integer> delays = new ArrayList<>();
        boolean refusesWaking;

        @Override
        @Implementation
        protected boolean registerListener(SensorEventListener listener, Sensor sensor, int periodUs, int delayUs) {
            if (refusesWaking && sensor.isWakeUpSensor()) return false;
            delays.add(delayUs);
            return super.registerListener(listener, sensor, periodUs, delayUs);
        }
    }

    private static final int DELAY_US = ShakeSensor.DELAY_SECONDS * 1_000_000;

    private final List<SosTrigger> triggers = new ArrayList<>();
    private int changes;
    private Application app;
    private Sensors sensors;
    private Sensor usual;
    private TriggerSensors tested;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        sensors = (Sensors) shadowOf(app.getSystemService(SensorManager.class));
        usual = ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER);
        sensors.addSensor(usual);
        tested = create();
    }

    @After
    public void tearDown() {
        tested.apply(0, 0);
        SosStore.get(app).clear();
        app.getSharedPreferences(SosService.THIS_PHONE, Context.MODE_PRIVATE).edit().clear().commit();
        app.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE).edit().clear().commit();
    }

    // --- Which sensor ---

    @Test
    public void aSensorThatWakesThePhoneLetsItSleep() {
        Sensor waking = addWaking(3000);
        tested.apply(3, 0);
        assertFalse(tested.needsProcessorAwake());
        assertTrue(ShakeSensor.letsPhoneSleep(app));
        assertEquals(0, listenersOf(usual));
        assertEquals("one of them only for speed", 2, listenersOf(waking));
        assertEquals(List.of(DELAY_US, 0), sensors.delays);
    }

    @Test
    public void movementsMayOnlyComeLateWhileTheScreenIsOff() {
        shadowOf(app.getSystemService(PowerManager.class)).turnScreenOn(false);
        Sensor waking = addWaking(3000);
        tested.apply(3, 0);
        assertEquals(List.of(DELAY_US), sensors.delays);
        toggleScreen(true);
        assertEquals(List.of(DELAY_US, 0), sensors.delays);
        assertEquals(2, listenersOf(waking));
        toggleScreen(false);
        assertEquals(1, listenersOf(waking));
    }

    @Test
    public void otherPhonesHaveToStayAwake() {
        tested.apply(3, 0);
        assertTrue(tested.needsProcessorAwake());
        assertFalse(ShakeSensor.letsPhoneSleep(app));
        assertEquals(1, listenersOf(usual));
        assertEquals(List.of(0), sensors.delays);
        toggleScreen(false);
        toggleScreen(true);
        assertEquals(1, listenersOf(usual));
    }

    @Test
    public void aSensorWithoutRoomForThreeSecondsIsNotGoodEnough() {
        addWaking(40);
        assertFalse(ShakeSensor.letsPhoneSleep(app));
        tested.apply(3, 0);
        assertTrue(tested.needsProcessorAwake());
    }

    @Test
    public void nothingListensWhenShakingIsOff() {
        Sensor waking = addWaking(3000);
        tested.apply(3, 0);
        tested.apply(0, 0);
        assertEquals(0, listenersOf(waking));
        assertFalse(tested.needsProcessorAwake());
        tested.apply(0, 3);
        assertEquals(0, sensors.getListeners().size());
        for (int i = 0; i < 3; i++) toggleScreen(i % 2 == 1);
        assertEquals(List.of(SosTrigger.POWER_BUTTON), triggers);
    }

    @Test
    public void theScreenAloneNeverStartsAnSos() {
        addWaking(3000);
        tested.apply(3, 0);
        for (int i = 0; i < 9; i++) toggleScreen(i % 2 == 1);
        assertEquals(0, triggers.size());
    }

    // --- Shakes ---

    @Test
    public void shakesCountByTheirOwnTimeWhenTheyArriveTogether() {
        Sensor waking = addWaking(3000);
        tested.apply(3, 0);
        long start = SystemClock.elapsedRealtime();
        pass(2500);
        for (int ms = 0; ms <= 1800; ms += 100) move(waking, start + ms, ms % 600 == 0 && ms > 0 ? 4 : 1);
        assertEquals(List.of(SosTrigger.SHAKE), triggers);
    }

    @Test
    public void oneJoltThatArrivesLateIsNoSos() {
        Sensor waking = addWaking(3000);
        tested.apply(3, 0);
        long start = SystemClock.elapsedRealtime();
        pass(2500);
        for (int ms = 0; ms < 450; ms += 50) move(waking, start + ms, 4);
        assertEquals(0, triggers.size());
    }

    // --- Sensors that do not keep their promise ---

    @Test
    public void aSensorThatFallsSilentWhileThePhoneSleepsIsReplaced() {
        Sensor waking = addWaking(3000);
        tested.apply(3, 0);
        for (int i = 0; i < 20; i++) {
            pass(3000);
            move(waking, SystemClock.elapsedRealtime(), 1);
        }
        assertFalse(tested.needsProcessorAwake());
        assertEquals(0, changes);

        pass(TriggerSensors.MAX_SILENCE_MS + 1);
        move(waking, SystemClock.elapsedRealtime(), 1);
        assertTrue(tested.needsProcessorAwake());
        assertEquals("the service has to know", 1, changes);
        assertEquals(0, listenersOf(waking));
        assertEquals(1, listenersOf(usual));

        tested.apply(0, 0);
        tested = create();
        tested.apply(3, 0);
        assertTrue("it is not tried again", tested.needsProcessorAwake());
        assertFalse(ShakeSensor.letsPhoneSleep(app));
    }

    @Test
    public void aSensorThatNeverSaysAnythingIsReplacedToo() {
        addWaking(3000);
        tested.apply(3, 0);
        pass(TriggerSensors.MAX_SILENCE_MS);
        toggleScreen(false);
        assertFalse(tested.needsProcessorAwake());
        pass(1000);
        toggleScreen(true);
        assertTrue(tested.needsProcessorAwake());
        assertEquals(1, listenersOf(usual));
        for (int i = 0; i < 3; i++) {
            pass(600);
            move(usual, SystemClock.elapsedRealtime(), 4);
        }
        assertEquals(List.of(SosTrigger.SHAKE), triggers);
    }

    @Test
    public void aSensorWithAWrongClockIsReplaced() {
        Sensor waking = addWaking(3000);
        tested.apply(3, 0);
        pass(1000);
        move(waking, 0, 1);
        assertFalse("only a second ago", tested.needsProcessorAwake());
        pass(15_000);
        move(waking, SystemClock.elapsedRealtime(), 1);
        pass(15_000);
        move(waking, 0, 1);
        assertTrue(tested.needsProcessorAwake());
    }

    @Test
    public void theUsualSensorNeedsNoClock() {
        tested.apply(3, 0);
        for (int i = 0; i < 3; i++) {
            pass(600);
            move(usual, 0, 4);
        }
        assertEquals(List.of(SosTrigger.SHAKE), triggers);
    }

    @Test
    public void aSensorThatCannotBeUsedIsReplacedAtOnce() {
        addWaking(3000);
        sensors.refusesWaking = true;
        tested.apply(3, 0);
        assertTrue(tested.needsProcessorAwake());
        assertEquals(1, listenersOf(usual));
    }

    // --- On or off at the start ---

    @Test
    public void shakingIsOnAtTheStartOnlyWhereThePhoneCanSleep() {
        ShakeSensor.decide(app);
        assertEquals(0, SosService.shakes(app));
        assertEquals(3, SosService.presses(app));
        addWaking(3000);
        ShakeSensor.decide(app);
        assertEquals("decided once", 0, SosService.shakes(app));

        app.getSharedPreferences(SosService.THIS_PHONE, Context.MODE_PRIVATE).edit().clear().commit();
        ShakeSensor.decide(app);
        assertEquals(3, SosService.shakes(app));
    }

    @Test
    public void whoUsesTheAppAlreadyKeepsShaking() {
        SosStore.get(app).setUser("user-1");
        ShakeSensor.decide(app);
        assertEquals(3, SosService.shakes(app));
    }

    @Test
    public void theChoiceOfTheUserCounts() {
        ShakeSensor.decide(app);
        app.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE).edit()
                .putInt(SosService.SETTING_SHAKES, 5).commit();
        assertEquals(5, SosService.shakes(app));
    }

    private TriggerSensors create() {
        return new TriggerSensors(app, new TriggerSensors.Listener() {
            @Override
            public void onTriggered(SosTrigger trigger) {
                triggers.add(trigger);
            }

            @Override
            public void onNeedsChanged() {
                changes++;
            }
        });
    }

    private Sensor addWaking(int room) {
        return addWaking(app, room);
    }

    /** Gives the phone a motion sensor that wakes it, with room for this many movements. */
    public static Sensor addWaking(Context context, int room) {
        Sensor waking = ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER);
        shadowOf(waking).setWakeUpFlag(true);
        ReflectionHelpers.setField(waking, "mFifoMaxEventCount", room);
        shadowOf(context.getSystemService(SensorManager.class)).addSensor(waking);
        return waking;
    }

    private int listenersOf(Sensor sensor) {
        int count = 0;
        for (SensorEventListener listener : sensors.getListeners()) if (sensors.hasListener(listener, sensor)) count++;
        return count;
    }

    private void toggleScreen(boolean isOn) {
        app.sendBroadcast(new Intent(isOn ? Intent.ACTION_SCREEN_ON : Intent.ACTION_SCREEN_OFF));
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void pass(long ms) {
        ShadowSystemClock.advanceBy(Duration.ofMillis(ms));
    }

    /** @param force as a multiple of gravity */
    private void move(Sensor sensor, long atMs, float force) {
        sensors.sendSensorEventToListeners(SensorEventBuilder.newBuilder().setSensor(sensor)
                .setTimestamp(atMs * 1_000_000).setValues(new float[]{force * SensorManager.GRAVITY_EARTH, 0, 0}).build(), sensor);
    }
}
