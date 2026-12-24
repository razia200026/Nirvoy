package com.example.safetyapp.sos;

import android.content.Context;
import android.content.res.Resources;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.safetyapp.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Writes the SOS messages in the language of the app. The English texts use only basic SMS
 * characters: a single other one would cut each SMS from 160 to 70 characters.
 */
public final class SosMessage implements SosEngine.Texts {

    private final Context context;

    public SosMessage(Context context) {
        this.context = context;
    }

    /** How the first message would read with this text, as if the SOS were sent now. */
    public static String preview(Context context, String message) {
        SosStore store = SosStore.get(context);
        long now = System.currentTimeMillis();
        SosLocation last = store.lastLocation();
        SosLocation here = last == null ? new SosLocation(23.81032, 90.41253, 15, now) // Dhaka
                : new SosLocation(last.latitude, last.longitude, last.accuracyMeters, now);
        SosProfile profile = new SosProfile(store.userName(), message, store.contacts(), 0);
        return new SosMessage(context).alert(profile, here, now, Battery.percent(context), null);
    }

    @Override
    public String alert(SosProfile profile, @Nullable SosLocation location, long now, int batteryPercent,
                        @Nullable String liveUrl) {
        Resources texts = texts();
        String message = profile.message.isEmpty() ? texts.getString(R.string.message_default) : profile.message;
        StringBuilder text = new StringBuilder(profile.userName.isEmpty()
                ? texts.getString(R.string.sms_emergency, message)
                : texts.getString(R.string.sms_emergency_from, profile.userName, message));
        text.append('\n').append(location == null ? texts.getString(R.string.sms_no_location)
                : describe(texts, location, now));
        if (liveUrl != null) text.append('\n').append(texts.getString(R.string.sms_live, liveUrl));
        if (batteryPercent >= 0) text.append('\n').append(texts.getString(R.string.sms_battery, batteryPercent));
        return text.toString();
    }

    @Override
    public String update(SosProfile profile, @Nullable SosLocation location, long now, @Nullable String liveUrl) {
        Resources texts = texts();
        StringBuilder text = new StringBuilder(profile.userName.isEmpty() ? texts.getString(R.string.sms_update)
                : texts.getString(R.string.sms_update_from, profile.userName));
        if (liveUrl != null) text.append('\n').append(texts.getString(R.string.sms_live_location, liveUrl));
        if (location != null) text.append('\n').append(describe(texts, location, now));
        return text.toString();
    }

    /** Before Android 13, only screens follow the language chosen in the app by themselves. */
    private Resources texts() {
        return ContextCompat.getContextForLanguage(context).getResources();
    }

    private static String describe(Resources texts, SosLocation location, long now) {
        // Always Locale.US: Bangla digits would break the link.
        String link = String.format(Locale.US, "https://maps.google.com/?q=%.5f,%.5f",
                location.latitude, location.longitude);
        if (!location.isFresh(now)) {
            return texts.getString(R.string.sms_last_location, ago(texts, now - location.timeMs), link);
        }
        // An own pattern: the standard one puts a special space before "PM" on newer phones.
        String time = new SimpleDateFormat("h:mm a", texts.getConfiguration().getLocales().get(0))
                .format(new Date(location.timeMs));
        return texts.getString(R.string.sms_location, link, distance(texts, location.accuracyMeters), time);
    }

    private static String distance(Resources texts, float meters) {
        return meters >= 1000 ? texts.getString(R.string.sms_kilometers, meters / 1000)
                : texts.getString(R.string.sms_meters, Math.max(5, Math.round(meters)));
    }

    private static String ago(Resources texts, long ms) {
        long minutes = ms / 60_000;
        if (minutes < 60) return texts.getString(R.string.sms_minutes, minutes);
        if (minutes < 48 * 60) return texts.getString(R.string.sms_hours, minutes / 60);
        return texts.getString(R.string.sms_days, minutes / (24 * 60));
    }
}
