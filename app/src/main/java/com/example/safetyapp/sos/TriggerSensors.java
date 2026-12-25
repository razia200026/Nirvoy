package com.example.safetyapp.sos;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.safetyapp.ShakeDetector;

import java.util.function.Consumer;

/** Listens for shakes and power-button presses, also while the screen is off. */
final class TriggerSensors {

    interface Listener {
        void onTriggered(SosTrigger trigger);

        /** The answer of {@link #needsProcessorAwake()} may be another one now. */
        void onNeedsChanged();
    }

    private static final String TAG = "TriggerSensors";
    /** Much longer than a sensor that wakes the phone may take, see {@link ShakeSensor#DELAY_SECONDS}. */
    static final long MAX_SILENCE_MS = 20_000;

    private final Context context;
    private final Listener listener;
    private final SensorManager sensorManager;
    private final ShakeDetector shakes;
    private final PowerPressDetector presses = new PowerPressDetector();
    private final SensorEventListener movements = listenerFor(this::onMovement);
    /** Does nothing itself. But while it listens too, Android hands over every movement at once. */
    private final SensorEventListener hurry = listenerFor(movement -> { });
    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent intent) {
            onScreenToggled(Intent.ACTION_SCREEN_ON.equals(intent.getAction()));
        }
    };
    /** Null while nobody waits for shakes. */
    @Nullable
    private Sensor sensor;
    private long lastMovementMs;
    private boolean isWatchingScreen;

    TriggerSensors(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        sensorManager = context.getSystemService(SensorManager.class);
        shakes = new ShakeDetector(() -> listener.onTriggered(SosTrigger.SHAKE));
    }

    /** A count of 0 turns that trigger off. */
    void apply(int shakeCount, int pressCount) {
        shakes.setRequiredShakeCount(shakeCount);
        if (shakeCount == 0) stopShakes();
        else if (sensor == null) startShakes();
        else if (isSilent()) replaceSensor();
        presses.setRequiredPresses(pressCount);
        watchScreen(sensor != null || pressCount > 0);
    }

    /** Most sensors go quiet when the phone sleeps. */
    boolean needsProcessorAwake() {
        return sensor != null && !sensor.isWakeUpSensor();
    }

    private void startShakes() {
        sensor = ShakeSensor.choose(context);
        if (sensor == null) return;
        boolean wakesPhone = sensor.isWakeUpSensor();
        if (sensorManager.registerListener(movements, sensor, ShakeSensor.PERIOD_US,
                wakesPhone ? ShakeSensor.DELAY_SECONDS * 1_000_000 : 0)) {
            lastMovementMs = SystemClock.elapsedRealtime();
            if (wakesPhone) setHurry(context.getSystemService(PowerManager.class).isInteractive());
        } else if (wakesPhone) {
            ShakeSensor.setUnfit(context);
            startShakes();
        } else {
            sensor = null;
        }
    }

    private void stopShakes() {
        sensorManager.unregisterListener(movements);
        setHurry(false);
        sensor = null;
    }

    private void setHurry(boolean isOn) {
        if (isOn) sensorManager.registerListener(hurry, sensor, ShakeSensor.PERIOD_US, 0);
        else sensorManager.unregisterListener(hurry);
    }

    private void onMovement(SensorEvent movement) {
        if (sensor == null) return;
        long now = SystemClock.elapsedRealtime();
        // Movements that were held back arrive together. What counts is when each of them happened.
        long happened = sensor.isWakeUpSensor() ? movement.timestamp / 1_000_000 : now;
        shakes.onMovement(movement.values, happened);
        if (isSilent() || Math.abs(now - happened) > MAX_SILENCE_MS) replaceSensor();
        lastMovementMs = now;
    }

    /** A sensor that wakes the phone hands over movements all the time, even if the phone lies still. */
    private boolean isSilent() {
        return sensor != null && sensor.isWakeUpSensor()
                && SystemClock.elapsedRealtime() - lastMovementMs > MAX_SILENCE_MS;
    }

    /** Some phones may promise that a sensor wakes them, and then it does not. Those have to stay awake. */
    private void replaceSensor() {
        Log.w(TAG, "The motion sensor does not wake this phone in time, so it has to stay awake");
        ShakeSensor.setUnfit(context);
        stopShakes();
        startShakes();
        listener.onNeedsChanged();
    }

    private void watchScreen(boolean isNeeded) {
        if (isNeeded == isWatchingScreen) return;
        isWatchingScreen = isNeeded;
        if (isNeeded) {
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            ContextCompat.registerReceiver(context, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
        } else {
            context.unregisterReceiver(screenReceiver);
        }
    }

    private void onScreenToggled(boolean isOn) {
        if (isSilent()) replaceSensor();
        if (sensor != null && sensor.isWakeUpSensor()) setHurry(isOn);
        if (presses.onScreenToggled(SystemClock.elapsedRealtime())) listener.onTriggered(SosTrigger.POWER_BUTTON);
    }

    private static SensorEventListener listenerFor(Consumer<SensorEvent> onMovement) {
        return new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                onMovement.accept(event);
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {
            }
        };
    }
}
