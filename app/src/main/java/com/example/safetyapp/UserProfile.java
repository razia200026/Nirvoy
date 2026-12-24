package com.example.safetyapp;

import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.FirebaseDatabase;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The user's own details, stored under Users/{uid}. */
public final class UserProfile {

    /** Example texts that earlier versions could store as if the user had typed them. */
    private static final List<String> EXAMPLES =
            Arrays.asList("Full Name", "+1234567890", "email@example.com", "Your Address");

    private UserProfile() {
    }

    /** Creates the record of a new account. Without internet, Firebase sends it later. */
    public static void create(FirebaseUser user, @Nullable String name, @Nullable String mobile) {
        Map<String, Object> details = new HashMap<>();
        details.put("name", real(name));
        details.put("email", user.getEmail());
        details.put("mobile", real(mobile));
        FirebaseDatabase.getInstance().getReference("Users").child(user.getUid()).updateChildren(details);
    }

    /** Returns "" if the user has not filled this in. */
    public static String valueOf(DataSnapshot user, String key) {
        Object value = user.child(key).getValue();
        return real(value == null ? null : value.toString());
    }

    /** Returns "" for no value, and for the examples. */
    public static String real(@Nullable String value) {
        return value == null || EXAMPLES.contains(value.trim()) ? "" : value.trim();
    }
}
