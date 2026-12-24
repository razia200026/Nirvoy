package com.example.safetyapp.sos;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.safetyapp.helper.Country;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Puts a position into words, such as "Road 9, Dhaka". The user can read that out to the police, and
 * it helps contacts whose phone cannot open a map. Needs internet.
 */
final class AddressFinder {

    interface Listener {
        /** @param address null if none was found */
        void onAddress(SosLocation place, @Nullable String address);
    }

    private static final String TAG = "AddressFinder";
    private static final double SAME_PLACE_METERS = 50;
    /** The user may be in a car, and the service behind this only answers so many questions. */
    private static final long MIN_INTERVAL_MS = 15_000;
    private static final int MAX_LENGTH = 100;
    /** Google puts such a code, like "RC47+X5", where there is no street name. Nobody can use it. */
    private static final String PLUS_CODE = "^[2-9CFGHJMPQRVWX]{4,8}\\+[2-9CFGHJMPQRVWX]{2,3},? +(?=.)";

    private final Context context;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SosLocation found;
    private long askedAt;
    private boolean busy;

    AddressFinder(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    /** Call with every position. Asks again only after the user has moved. */
    void find(SosLocation place) {
        boolean isKnown = found != null && found.distanceTo(place) < SAME_PLACE_METERS;
        long now = SystemClock.elapsedRealtime();
        if (busy || isKnown || askedAt != 0 && now - askedAt < MIN_INTERVAL_MS) return;
        if (!Geocoder.isPresent()) {
            listener.onAddress(place, null);
            return;
        }
        busy = true;
        askedAt = now;
        // Not AppLanguage: people around the user read an address best the way the phone would write it.
        Locale language = ContextCompat.getContextForLanguage(context).getResources()
                .getConfiguration().getLocales().get(0);
        Geocoder geocoder = new Geocoder(context, language);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(place.latitude, place.longitude, 1, new Geocoder.GeocodeListener() {
                @Override
                public void onGeocode(List<Address> addresses) {
                    handler.post(() -> answer(place, addresses));
                }

                @Override
                public void onError(@Nullable String message) {
                    handler.post(() -> answer(place, Collections.emptyList()));
                }
            });
        } else {
            new Thread(() -> {
                List<Address> addresses = ask(geocoder, place);
                handler.post(() -> answer(place, addresses));
            }).start();
        }
    }

    @SuppressWarnings("deprecation") // The only way before Android 13.
    private static List<Address> ask(Geocoder geocoder, SosLocation place) {
        try {
            List<Address> addresses = geocoder.getFromLocation(place.latitude, place.longitude, 1);
            return addresses == null ? Collections.emptyList() : addresses;
        } catch (IOException | IllegalArgumentException e) {
            Log.w(TAG, "No address", e);
            return Collections.emptyList();
        }
    }

    private void answer(SosLocation place, List<Address> addresses) {
        busy = false;
        String line = addresses.isEmpty() ? null : addresses.get(0).getAddressLine(0);
        if (line != null) {
            found = place;
            boolean isAtHome = Country.home(context).equals(addresses.get(0).getCountryCode());
            line = shorten(line, isAtHome ? addresses.get(0).getCountryName() : null);
        }
        listener.onAddress(place, line);
    }

    /** Short enough for an SMS. @param country left out, unless it is null */
    static String shorten(String line, @Nullable String country) {
        String address = line.replaceFirst(PLUS_CODE, "").trim();
        if (country != null && address.endsWith(", " + country)) {
            address = address.substring(0, address.length() - country.length() - 2);
        }
        while (address.length() > MAX_LENGTH && address.contains(",")) {
            address = address.substring(0, address.lastIndexOf(',')).trim();
        }
        return address.length() > MAX_LENGTH ? address.substring(0, MAX_LENGTH) : address;
    }
}
