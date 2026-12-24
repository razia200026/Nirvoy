package com.example.safetyapp.sos;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.SystemClock;

import androidx.core.content.ContextCompat;

import com.example.safetyapp.ShakeDetector;

/** Listens for shakes and power-button presses, also while the screen is off. */
final class TriggerSensors {

    interface Listener {
        void onTriggered(SosTrigger trigger);
    }

    private final Context context;
    private final SensorManager sensorManager;
    private final ShakeDetector shakes;
    private final PowerPressDetector presses = new PowerPressDetector();
    private final BroadcastReceiver screenReceiver;
    private boolean listeningForShakes;
    private boolean listeningForPresses;

    TriggerSensors(Context context, Listener listener) {
        this.context = context;
        sensorManager = context.getSystemService(SensorManager.class);
        shakes = new ShakeDetector(() -> listener.onTriggered(SosTrigger.SHAKE));
        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent intent) {
                if (presses.onScreenToggled(SystemClock.elapsedRealtime())) {
                    listener.onTriggered(SosTrigger.POWER_BUTTON);
                }
            }
        };
    }

    /** A count of 0 turns that trigger off. */
    void apply(int shakeCount, int pressCount) {
        shakes.setRequiredShakeCount(shakeCount);
        if (shakeCount > 0 && !listeningForShakes) {
            Sensor accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            listeningForShakes = accelerometer != null
                    && sensorManager.registerListener(shakes, accelerometer, SensorManager.SENSOR_DELAY_UI);
        } else if (shakeCount == 0 && listeningForShakes) {
            sensorManager.unregisterListener(shakes);
            listeningForShakes = false;
        }

        presses.setRequiredPresses(pressCount);
        if (pressCount > 0 && !listeningForPresses) {
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            ContextCompat.registerReceiver(context, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
            listeningForPresses = true;
        } else if (pressCount == 0 && listeningForPresses) {
            context.unregisterReceiver(screenReceiver);
            listeningForPresses = false;
        }
    }

    /** The accelerometer goes quiet when the processor sleeps. */
    boolean needsProcessorAwake() {
        return listeningForShakes;
    }
}
