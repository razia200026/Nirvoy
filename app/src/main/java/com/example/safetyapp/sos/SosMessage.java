package com.example.safetyapp.sos;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Builds the SOS text messages. Our own words use only basic SMS characters, because one other
 * character cuts an SMS from 160 to 70 letters. Numbers use Locale.US: a Bangla phone would
 * otherwise write Bangla digits into the map link and break it.
 */
final class SosMessage {

    /** A fix older than this is described as "last known". */
    static final long FRESH_MS = 2 * 60_000;

    private SosMessage() {
    }

    /** The first message. {@code location} and {@code liveUrl} may be null, battery may be -1. */
    static String alert(String userName, String message, SosLocation location, long now,
                        int batteryPercent, String liveUrl) {
        StringBuilder text = new StringBuilder("EMERGENCY");
        if (!userName.isEmpty()) text.append(" from ").append(userName);
        text.append(": ").append(message);
        text.append('\n').append(location == null ? "Location not found yet." : describe(location, now));
        if (liveUrl != null) text.append("\nLive: ").append(liveUrl);
        if (batteryPercent >= 0) text.append("\nBattery ").append(batteryPercent).append('%');
        return text.toString();
    }

    /** A follow-up with the live link, a new position, or both. */
    static String update(String userName, SosLocation location, long now, String liveUrl) {
        StringBuilder text = new StringBuilder(userName.isEmpty() ? "SOS update" : "SOS update from " + userName);
        if (liveUrl != null) text.append("\nLive location: ").append(liveUrl);
        if (location != null) text.append('\n').append(describe(location, now));
        return text.toString();
    }

    private static String describe(SosLocation location, long now) {
        String link = String.format(Locale.US, "https://maps.google.com/?q=%.5f,%.5f",
                location.latitude, location.longitude);
        long age = now - location.timeMs;
        if (age > FRESH_MS) return "Last known location (" + ago(age) + " ago): " + link;
        String time = new SimpleDateFormat("h:mm a", Locale.US).format(new Date(location.timeMs));
        return "Location: " + link + " (within " + meters(location.accuracyMeters) + ", " + time + ")";
    }

    private static String meters(float meters) {
        if (meters >= 1000) return String.format(Locale.US, "%.1f km", meters / 1000);
        return Math.max(5, Math.round(meters)) + " m";
    }

    private static String ago(long ms) {
        long minutes = ms / 60_000;
        if (minutes < 60) return minutes + " min";
        if (minutes < 48 * 60) return minutes / 60 + " h";
        return minutes / (24 * 60) + " days";
    }
}
