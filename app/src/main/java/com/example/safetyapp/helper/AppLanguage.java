package com.example.safetyapp.helper;

import android.content.Context;
import android.content.res.Configuration;

import androidx.core.app.LocaleManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.os.LocaleListCompat;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The language of the app. On a phone in a language the app does not have, Android shows the English
 * texts, but keeps numbers, dates and the direction of the layout in the phone's language. In an SMS,
 * a single Arabic digit would more than double its length. So there, the whole app is in English.
 */
public final class AppLanguage {

    /** As in xml/locales_config and in the build file. */
    static final List<String> AVAILABLE = Arrays.asList("en", "bn");

    private AppLanguage() {
    }

    /**
     * For texts outside of screens. Before Android 13, only screens follow the language chosen in the
     * app by themselves.
     */
    public static Context context(Context context) {
        return orEnglish(ContextCompat.getContextForLanguage(context));
    }

    public static Locale of(Context context) {
        return localeOf(context(context));
    }

    /** @return the same context, unless its language is one the app does not have */
    public static Context orEnglish(Context context) {
        if (isAvailable(localeOf(context))) return context;
        Configuration change = new Configuration();
        change.fontScale = 0; // Not changed. Old Android versions have 1 here, and would ignore large text.
        change.setLocale(Locale.ENGLISH);
        return context.createConfigurationContext(change);
    }

    /** Whether the app can follow the phone, which can be set to several languages. */
    public static boolean isOnPhone(Context context) {
        LocaleListCompat languages = LocaleManagerCompat.getSystemLocales(context);
        for (int i = 0; i < languages.size(); i++) if (isAvailable(languages.get(i))) return true;
        return false;
    }

    private static boolean isAvailable(Locale locale) {
        return AVAILABLE.contains(locale.getLanguage());
    }

    private static Locale localeOf(Context context) {
        return context.getResources().getConfiguration().getLocales().get(0);
    }
}
