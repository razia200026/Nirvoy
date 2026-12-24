package com.example.safetyapp.sos;

import android.content.Context;

import androidx.core.app.NotificationManagerCompat;

import com.example.safetyapp.helper.LocationServiceChecker;

/** Whether an SOS would work right now or, if not, the most important thing to fix. */
public enum Readiness {
    READY, NO_CONTACTS, NO_SMS, NO_LOCATION, LOCATION_OFF, NO_NOTIFICATIONS;

    public static Readiness of(Context context) {
        if (SosStore.get(context).contacts().isEmpty()) return NO_CONTACTS;
        if (!SmsGateway.isAllowed(context)) return NO_SMS;
        if (!LocationFeed.isAllowed(context)) return NO_LOCATION;
        if (!LocationServiceChecker.isLocationServiceEnabled(context)) return LOCATION_OFF;
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return NO_NOTIFICATIONS;
        return READY;
    }
}
