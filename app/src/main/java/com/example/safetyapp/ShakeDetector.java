package com.example.safetyapp;

import android.hardware.SensorManager;

public class ShakeDetector {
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

    /**
     * @param values   from the motion sensor
     * @param happened when, in milliseconds. Only the time between two movements matters.
     */
    public void onMovement(float[] values, long happened) {
        float gX = values[0] / SensorManager.GRAVITY_EARTH;
        float gY = values[1] / SensorManager.GRAVITY_EARTH;
        float gZ = values[2] / SensorManager.GRAVITY_EARTH;

        onForce((float) Math.sqrt(gX * gX + gY * gY + gZ * gZ), happened);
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
}
