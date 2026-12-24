package com.example.safetyapp.helper;

import android.content.Context;
import android.location.LocationManager;

import androidx.core.location.LocationManagerCompat;

/** Tells whether location is switched on for the whole phone. */
public final class LocationServiceChecker {

    private LocationServiceChecker() {
    }

    public static boolean isLocationServiceEnabled(Context context) {
        LocationManager manager = context.getSystemService(LocationManager.class);
        return manager != null && LocationManagerCompat.isLocationEnabled(manager);
    }
}
