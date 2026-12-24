package com.example.safetyapp.helper;

import android.content.Context;
import android.content.SharedPreferences;
import android.telephony.TelephonyManager;

import androidx.core.app.LocaleManagerCompat;
import androidx.core.os.LocaleListCompat;

import com.example.safetyapp.sos.SosService;

import java.util.Locale;

/**
 * Which country the phone is in, as a code such as "BD". Decides which emergency numbers to show and
 * how typed phone numbers are read. Needs no permission.
 */
public final class Country {

    private static final String SETTING = "country";

    private Country() {
    }

    /** Where the user is now, or the country chosen by hand. Empty if nothing tells. */
    public static String here(Context context) {
        String chosen = settings(context).getString(SETTING, "");
        return chosen.isEmpty() ? detected(context) : chosen;
    }

    /** The mobile network knows best, also on a journey. */
    public static String detected(Context context) {
        TelephonyManager telephony = context.getSystemService(TelephonyManager.class);
        return telephony == null ? region(context)
                : firstOf(telephony.getNetworkCountryIso(), telephony.getSimCountryIso(), region(context));
    }

    /** Where the numbers in the user's phone are from. The SIM stays the same on a journey. */
    public static String home(Context context) {
        TelephonyManager telephony = context.getSystemService(TelephonyManager.class);
        return telephony == null ? region(context)
                : firstOf(telephony.getSimCountryIso(), telephony.getNetworkCountryIso(), region(context));
    }

    public static boolean isChosen(Context context) {
        return settings(context).contains(SETTING);
    }

    /** @param country a code, or "" to follow the phone again */
    public static void choose(Context context, String country) {
        SharedPreferences.Editor change = settings(context).edit();
        if (country.isEmpty()) change.remove(SETTING).apply();
        else change.putString(SETTING, country).apply();
    }

    /** The name in the language of the app. */
    public static String nameOf(Context context, String country) {
        return new Locale("", country).getDisplayCountry(AppLanguage.of(context));
    }

    /** For lists, such as "🇧🇩  Bangladesh". */
    public static String withFlag(Context context, String country) {
        return flagOf(country) + "  " + nameOf(context, country);
    }

    /** The flag as text, which Android draws as a picture. */
    static String flagOf(String country) {
        if (country.length() != 2) return "\uD83C\uDF10"; // A globe
        StringBuilder flag = new StringBuilder();
        for (char letter : country.toCharArray()) flag.appendCodePoint(0x1F1E6 + letter - 'A');
        return flag.toString();
    }

    /** From the phone's own settings, not from the language chosen in the app. */
    private static String region(Context context) {
        LocaleListCompat languages = LocaleManagerCompat.getSystemLocales(context);
        return languages.isEmpty() ? "" : languages.get(0).getCountry();
    }

    private static String firstOf(String... codes) {
        for (String code : codes) if (code != null && !code.isEmpty()) return code.toUpperCase(Locale.US);
        return "";
    }

    private static SharedPreferences settings(Context context) {
        return context.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE);
    }
}
