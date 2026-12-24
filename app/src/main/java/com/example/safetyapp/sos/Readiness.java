package com.example.safetyapp.sos;

import android.content.Context;
import android.provider.Settings;
import android.telephony.TelephonyManager;

import androidx.core.app.NotificationManagerCompat;

import com.example.safetyapp.helper.LocationServiceChecker;

/** Whether an SOS would work right now or, if not, the most important thing to fix. */
public enum Readiness {
    READY, NO_CONTACTS, NO_SMS, NO_LOCATION, LOCATION_OFF, NO_NOTIFICATIONS, NO_SIM, FLIGHT_MODE;

    public static Readiness of(Context context) {
        if (SosStore.get(context).contacts().isEmpty()) return NO_CONTACTS;
        if (!SmsGateway.isAllowed(context)) return NO_SMS;
        if (!LocationFeed.isAllowed(context)) return NO_LOCATION;
        if (!LocationServiceChecker.isLocationServiceEnabled(context)) return LOCATION_OFF;
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return NO_NOTIFICATIONS;
        if (!hasSim(context)) return NO_SIM;
        if (isInFlightMode(context)) return FLIGHT_MODE;
        return READY;
    }

    /** Whether the page with the permissions is the place to fix it. */
    public boolean isAboutPermissions() {
        return this == NO_SMS || this == NO_LOCATION || this == LOCATION_OFF || this == NO_NOTIFICATIONS;
    }

    /** With two slots, one card is enough. */
    private static boolean hasSim(Context context) {
        return PhoneCalls.isPossible(context) && context.getSystemService(TelephonyManager.class).getSimState()
                != TelephonyManager.SIM_STATE_ABSENT;
    }

    private static boolean isInFlightMode(Context context) {
        return Settings.Global.getInt(context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
    }
}
