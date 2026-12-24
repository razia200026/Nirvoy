package com.example.safetyapp;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;

public class ShakeDetector implements SensorEventListener {
    private static final float SHAKE_THRESHOLD_GRAVITY = 2.7F;
    private static final int SHAKE_SLOP_TIME_MS = 500;
    private static final int SHAKE_COUNT_RESET_TIME_MS = 3000;

    private final OnShakeListener listener;
    private long mShakeTimestamp = -SHAKE_COUNT_RESET_TIME_MS;
    private int mShakeCount;

    private int REQUIRED_SHAKE_COUNT = 3; // default

    public interface OnShakeListener {
        void onShake();
    }

    public ShakeDetector(OnShakeListener listener) {
        this.listener = listener;
    }

    public void setRequiredShakeCount(int count) {
        if (count > 0) {
            this.REQUIRED_SHAKE_COUNT = count;
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float x = event.values[0];
        float y = event.values[1];
        float z = event.values[2];

        float gX = x / SensorManager.GRAVITY_EARTH;
        float gY = y / SensorManager.GRAVITY_EARTH;
        float gZ = z / SensorManager.GRAVITY_EARTH;

        onForce((float) Math.sqrt(gX * gX + gY * gY + gZ * gZ), SystemClock.elapsedRealtime());
    }

    // Split out so the counting can be unit-tested without a sensor.
    void onForce(float gForce, long now) {
        if (gForce > SHAKE_THRESHOLD_GRAVITY) {
            if (mShakeTimestamp + SHAKE_SLOP_TIME_MS > now) {
                return;
            }

            if (mShakeTimestamp + SHAKE_COUNT_RESET_TIME_MS < now) {
                mShakeCount = 0;
            }

            mShakeTimestamp = now;
            mShakeCount++;

            if (mShakeCount >= REQUIRED_SHAKE_COUNT) {
                mShakeCount = 0;
                listener.onShake();
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Not used
    }
}
