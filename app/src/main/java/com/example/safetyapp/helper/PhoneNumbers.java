package com.example.safetyapp.helper;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.telephony.PhoneNumberUtils;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.example.safetyapp.R;

/** Turns what people type into a number that works for both SMS and WhatsApp, and calls numbers. */
public final class PhoneNumbers {

    private static final int MIN_DIGITS = 6;
    /** 15, and the digits to dial before a number abroad. */
    private static final int MAX_DIGITS = 20;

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
        String country = Country.home(context);
        String international = PhoneNumberUtils.formatNumberToE164(number, country);
        if (international != null) return international;
        // Older phones do not know every current prefix, such as 013 and 014.
        if (country.equals("BD") && number.matches("01\\d{9}")) return "+88" + number;
        int digits = number.replace("+", "").length();
        return digits >= MIN_DIGITS && digits <= MAX_DIGITS ? number : null;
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

    /** Whether the number belongs to this country. It has to start with its country code. */
    public static boolean isFrom(String country, String number) {
        // Country codes have one to three digits. Without the right one, the rest is a local number.
        for (int digits = 1; digits <= 3 && digits + 1 < number.length(); digits++) {
            String rest = number.substring(1 + digits);
            if (number.equals(PhoneNumberUtils.formatNumberToE164(rest, country))) return true;
        }
        return false;
    }

    /** Easier to read, such as "+44 7911 123456". */
    public static String pretty(Context context, String number) {
        String formatted = PhoneNumberUtils.formatNumber(number, Country.home(context));
        return formatted == null ? number : formatted;
    }

    /** Opens the phone app with the number filled in. Tablets may not have one. */
    public static void dial(Context context, String number) {
        try {
            context.startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.no_phone_app, Toast.LENGTH_LONG).show();
        }
    }
}
