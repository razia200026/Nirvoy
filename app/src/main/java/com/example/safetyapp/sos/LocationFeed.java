package com.example.safetyapp.sos;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

/** Position updates from Google Play services. Every fix is passed on, with its accuracy. */
public final class LocationFeed {

    public interface Listener {
        void onFix(SosLocation fix);
    }

    private static final String TAG = "LocationFeed";

    private final Context context;
    private final Listener listener;
    private final FusedLocationProviderClient client;
    private final LocationCallback callback = new LocationCallback() {
        @Override
        public void onLocationResult(@NonNull LocationResult result) {
            if (result.getLastLocation() != null) listener.onFix(convert(result.getLastLocation()));
        }
    };

    public LocationFeed(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        client = LocationServices.getFusedLocationProviderClient(context);
    }

    public static boolean isAllowed(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Call again to change the interval. Does nothing if location is not allowed. */
    @SuppressLint("MissingPermission") // Checked by isAllowed.
    public void start(long intervalMs) {
        if (!isAllowed(context)) return;
        LocationRequest request = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
                .setMinUpdateIntervalMillis(intervalMs / 2)
                .setWaitForAccurateLocation(false)
                .build();
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                .addOnFailureListener(e -> Log.e(TAG, "No position updates", e));
        client.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) listener.onFix(convert(location));
        });
    }

    public void stop() {
        client.removeLocationUpdates(callback);
    }

    /** Stores the position now, for an SOS that starts before a new fix is available. */
    @SuppressLint("MissingPermission") // Checked by isAllowed.
    public static void remember(Context context) {
        if (!isAllowed(context)) return;
        LocationServices.getFusedLocationProviderClient(context).getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location != null) SosStore.get(context).setLastLocation(convert(location));
                });
    }

    /** GPS has its own clock. The age of a fix is only reliable measured on the phone's. */
    private static SosLocation convert(Location location) {
        long ageMs = (SystemClock.elapsedRealtimeNanos() - location.getElapsedRealtimeNanos()) / 1_000_000;
        return new SosLocation(location.getLatitude(), location.getLongitude(), location.getAccuracy(),
                System.currentTimeMillis() - ageMs);
    }
}
