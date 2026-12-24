package com.example.safetyapp.sos;

import android.content.Context;
import android.os.BatteryManager;

/** The battery level, so that contacts know how long the phone may stay reachable. */
public final class Battery {

    private Battery() {
    }

    /** 0 to 100, or -1 if unknown. */
    public static int percent(Context context) {
        int percent = context.getSystemService(BatteryManager.class)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return percent >= 0 && percent <= 100 ? percent : -1;
    }
}
