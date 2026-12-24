package com.example.safetyapp.helper;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.telephony.PhoneNumberUtils;
import android.telephony.TelephonyManager;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.example.safetyapp.R;

import java.util.Locale;

/** Turns what people type into a number that works for both SMS and WhatsApp, and calls numbers. */
public final class PhoneNumbers {

    private static final String DEFAULT_COUNTRY = "BD";
    private static final int MIN_DIGITS = 6;

    private PhoneNumbers() {
    }

    /** Returns the number in international form if possible, or null if it cannot be a phone number. */
    @Nullable
    public static String normalize(Context context, String typed) {
        StringBuilder cleaned = new StringBuilder();
        for (char c : typed.trim().toCharArray()) {
            if (Character.isDigit(c)) {
                cleaned.append(Character.digit(c, 10)); // Also turns Bangla digits into 0-9.
            } else if (c == '+' && cleaned.length() == 0) {
                cleaned.append(c);
            } else if (" -().".indexOf(c) < 0 && c != '\u00A0') {
                return null;
            }
        }
        String number = cleaned.toString();
        String country = countryOf(context);
        String international = PhoneNumberUtils.formatNumberToE164(number, country);
        if (international != null) return international;
        // Older phones do not know every current prefix, such as 013 and 014.
        if (country.equals("BD") && number.matches("01\\d{9}")) return "+88" + number;
        return number.replace("+", "").length() >= MIN_DIGITS ? number : null;
    }

    /**
     * Earlier versions put +880 in front of every number typed without a plus, even if it already
     * had a country code. No number in Bangladesh starts with 0 or 880 after +880, so those can be
     * told apart and corrected.
     */
    public static String repair(String stored) {
        String number = stored.replaceAll("[^+0-9]", "");
        if (number.startsWith("+880880")) return "+" + number.substring(4);
        if (!number.startsWith("+8800")) return stored;
        String rest = number.substring(5);
        // A mobile number typed as +880 01..., or else an international one typed as 00...
        return rest.matches("1[3-9]\\d{8}") ? "+880" + rest : "+" + rest;
    }

    /** Opens the phone app with the number filled in. Tablets may not have one. */
    public static void dial(Context context, String number) {
        try {
            context.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.no_phone_app, Toast.LENGTH_LONG).show();
        }
    }

    private static String countryOf(Context context) {
        TelephonyManager telephony = context.getSystemService(TelephonyManager.class);
        String country = telephony == null ? "" : telephony.getSimCountryIso();
        return country == null || country.isEmpty() ? DEFAULT_COUNTRY : country.toUpperCase(Locale.US);
    }
}
