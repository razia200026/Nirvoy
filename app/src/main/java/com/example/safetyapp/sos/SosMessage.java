package com.example.safetyapp.sos;

import android.content.Context;
import android.content.res.Resources;

import androidx.annotation.Nullable;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;
import com.example.safetyapp.helper.AppLanguage;
import com.example.safetyapp.helper.EmergencyNumbers;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.helper.Times;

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
        SosLocation here = last == null ? new SosLocation(23.81032, 90.41253, 15, now) // An example
                : new SosLocation(last.latitude, last.longitude, last.accuracyMeters, now);
        SosProfile profile = new SosProfile(store.userName(), message, store.contacts(), 0);
        return new SosMessage(context).alert(profile, null, here, now, Battery.percent(context), null);
    }

    @Override
    public String alert(SosProfile profile, @Nullable Contact to, @Nullable SosLocation location, long now,
                        int batteryPercent, @Nullable String liveUrl) {
        Resources texts = texts();
        String message = profile.message.isEmpty() ? texts.getString(R.string.message_default) : profile.message;
        StringBuilder text = new StringBuilder(profile.userName.isEmpty()
                ? texts.getString(R.string.sms_emergency, message)
                : texts.getString(R.string.sms_emergency_from, profile.userName, message));
        text.append('\n').append(location == null ? texts.getString(R.string.sms_no_location)
                : describe(texts, location, now));
        if (liveUrl != null) text.append('\n').append(texts.getString(R.string.sms_live, liveUrl));
        if (batteryPercent >= 0) text.append('\n').append(texts.getString(R.string.sms_battery, batteryPercent));
        return text.append('\n').append(whatToDo(texts, to)).toString();
    }

    /** Someone who gets an SOS for the first time may not know how to help. */
    private String whatToDo(Resources texts, @Nullable Contact to) {
        EmergencyNumbers here = EmergencyNumbers.here(context);
        boolean isSameCountry = to == null || PhoneNumbers.isFrom(here.country, to.getPhone());
        return isSameCountry ? texts.getString(R.string.sms_call_me_or, here.main)
                : texts.getString(R.string.sms_call_me); // The emergency number does not work from abroad.
    }

    @Override
    public String update(SosProfile profile, @Nullable SosLocation location, @Nullable String address, long now,
                         @Nullable String liveUrl) {
        Resources texts = texts();
        StringBuilder text = new StringBuilder(profile.userName.isEmpty() ? texts.getString(R.string.sms_update)
                : texts.getString(R.string.sms_update_from, profile.userName));
        if (liveUrl != null) text.append('\n').append(texts.getString(R.string.sms_live_location, liveUrl));
        if (location != null) text.append('\n').append(describe(texts, location, now));
        if (address != null) text.append('\n').append(texts.getString(R.string.sms_address, address));
        return text.toString();
    }

    /** Tells everyone who got the alert that it is over. */
    public String safe(SosProfile profile) {
        return profile.userName.isEmpty() ? texts().getString(R.string.sms_safe)
                : texts().getString(R.string.sms_safe_from, profile.userName);
    }

    private Resources texts() {
        return AppLanguage.context(context).getResources();
    }

    private String describe(Resources texts, SosLocation location, long now) {
        // Always Locale.US: Bangla digits would break the link.
        String link = String.format(Locale.US, "https://maps.google.com/?q=%.5f,%.5f",
                location.latitude, location.longitude);
        if (!location.isFresh(now)) {
            return texts.getString(R.string.sms_last_location, ago(texts, now - location.timeMs), link);
        }
        return texts.getString(R.string.sms_location, link, distance(texts, location.accuracyMeters),
                Times.clock(context, location.timeMs));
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
