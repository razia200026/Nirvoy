package com.example.safetyapp.helper;

import android.content.Context;
import android.text.format.DateFormat;


import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Writes times the way the phone is set up, in the language of the app. */
public final class Times {

    private Times() {
    }

    /**
     * Such as "1:59 PM" or "13:59". An own pattern, because the standard one puts a special space
     * before "PM" on newer phones, and that would more than double the length of an SMS.
     */
    public static String clock(Context context, long timeMs) {
        String pattern = DateFormat.is24HourFormat(context) ? "HH:mm" : "h:mm a";
        return new SimpleDateFormat(pattern, AppLanguage.of(context)).format(new Date(timeMs));
    }

    /** Such as "Dec 24", with the year only if it is another one. */
    public static String date(Context context, long timeMs) {
        Calendar day = Calendar.getInstance();
        int thisYear = day.get(Calendar.YEAR);
        day.setTimeInMillis(timeMs);
        Locale language = AppLanguage.of(context);
        String pattern = DateFormat.getBestDateTimePattern(language, day.get(Calendar.YEAR) == thisYear ? "dMMM" : "dMMMy");
        return new SimpleDateFormat(pattern, language).format(day.getTime());
    }
}
