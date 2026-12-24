package com.example.safetyapp.sos;

/** A position fix. Has no Android types, so the SOS engine can be unit-tested. */
public final class SosLocation {

    private static final double EARTH_RADIUS_METERS = 6371000;
    /** An older fix is only the "last known" position. */
    private static final long FRESH_MS = 2 * 60_000;

    public final double latitude;
    public final double longitude;
    public final float accuracyMeters;
    /** When the fix was taken, on this phone's clock. */
    public final long timeMs;

    public SosLocation(double latitude, double longitude, float accuracyMeters, long timeMs) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracyMeters = accuracyMeters;
        this.timeMs = timeMs;
    }

    boolean isFresh(long now) {
        return now - timeMs <= FRESH_MS;
    }

    double distanceTo(SosLocation other) {
        double lat1 = Math.toRadians(latitude);
        double lat2 = Math.toRadians(other.latitude);
        double sinLat = Math.sin((lat2 - lat1) / 2);
        double sinLon = Math.sin(Math.toRadians(other.longitude - longitude) / 2);
        double a = sinLat * sinLat + Math.cos(lat1) * Math.cos(lat2) * sinLon * sinLon;
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    /** A rough fix is better than none, but must not replace a recent precise one. */
    boolean shouldReplace(SosLocation current) {
        if (current == null) return true;
        if (timeMs < current.timeMs) return false;
        return accuracyMeters <= Math.max(50f, current.accuracyMeters * 2)
                || timeMs - current.timeMs > 60_000;
    }
}
