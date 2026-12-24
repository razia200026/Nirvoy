package com.example.safetyapp.helper;

import android.content.Context;
import android.icu.text.ListFormatter;
import android.os.Build;
import android.text.TextUtils;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;

import java.util.ArrayList;
import java.util.List;

/** Writes the names of several people the way a sentence would: "Ma, Rahim and Sharmin". */
public final class Names {

    private static final int MOST = 3;

    private Names() {
    }

    /** Longer lists end with "and 4 others". */
    public static String join(Context context, List<String> names) {
        List<String> parts = names;
        if (names.size() > MOST) {
            int others = names.size() - MOST + 1;
            parts = new ArrayList<>(names.subList(0, MOST - 1));
            parts.add(context.getResources().getQuantityString(R.plurals.other_people, others, others));
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return TextUtils.join(", ", parts);
        return ListFormatter.getInstance(context.getResources().getConfiguration().getLocales().get(0)).format(parts);
    }

    public static List<String> of(List<Contact> contacts) {
        List<String> names = new ArrayList<>();
        for (Contact contact : contacts) names.add(contact.getName());
        return names;
    }

    /** The first letter, which stands for a person where there is no photo. */
    public static String initial(String name) {
        return name.isEmpty() ? "" : name.substring(0, name.offsetByCodePoints(0, 1));
    }
}
