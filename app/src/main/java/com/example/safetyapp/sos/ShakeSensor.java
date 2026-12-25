package com.example.safetyapp.sos;

import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorManager;

import androidx.annotation.Nullable;

/**
 * Which motion sensor notices shakes. On many phones, one of them collects the movements while the phone sleeps,
 * and wakes it every few seconds to hand them over. On the others, the phone has to stay awake the whole day.
 * That uses battery, so there, shaking is off until the user turns it on.
 */
public final class ShakeSensor {

    /** With the screen off, a shake may be noticed this much later. Less would wake the phone more often. */
    public static final int DELAY_SECONDS = 3;
    /** Often enough for shakes, the same as SENSOR_DELAY_UI. */
    static final int PERIOD_US = 66_667;

    private static final String IS_UNFIT = "shake_sensor_is_unfit";
    private static final String IS_ON_BY_DEFAULT = "shakes_are_on_by_default";

    private ShakeSensor() {
    }

    /** Whether the phone can sleep while it waits for shakes. */
    public static boolean letsPhoneSleep(Context context) {
        return waking(context) != null;
    }

    /**
     * Decides whether shaking is on until the user says otherwise. Only once per phone, and always yes where the
     * app was already in use, because it was on for everybody then. It must never stop working without a word.
     */
    public static void decide(Context context) {
        SharedPreferences notes = notes(context);
        if (notes.contains(IS_ON_BY_DEFAULT)) return;
        boolean isOn = SosStore.get(context).hasUser() || letsPhoneSleep(context);
        notes.edit().putBoolean(IS_ON_BY_DEFAULT, isOn).apply();
    }

    static boolean isOnByDefault(Context context) {
        return notes(context).getBoolean(IS_ON_BY_DEFAULT, true);
    }

    /** Null if this phone has no motion sensor. */
    @Nullable
    static Sensor choose(Context context) {
        Sensor waking = waking(context);
        return waking != null ? waking : sensors(context).getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
    }

    /** The sensor has turned out not to wake the phone. */
    static void setUnfit(Context context) {
        notes(context).edit().putBoolean(IS_UNFIT, true).apply();
    }

    @Nullable
    private static Sensor waking(Context context) {
        Sensor sensor = sensors(context).getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true);
        if (sensor == null || notes(context).getBoolean(IS_UNFIT, false)) return null;
        // Without enough room for the movements, it would wake the phone all the time.
        return sensor.getFifoMaxEventCount() >= DELAY_SECONDS * 1_000_000 / PERIOD_US ? sensor : null;
    }

    private static SensorManager sensors(Context context) {
        return context.getSystemService(SensorManager.class);
    }

    private static SharedPreferences notes(Context context) {
        return context.getSharedPreferences(SosService.THIS_PHONE, Context.MODE_PRIVATE);
    }
}
