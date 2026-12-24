package com.example.safetyapp.account;

import android.content.Context;

import androidx.annotation.Nullable;

import com.example.safetyapp.sos.SosStore;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The user's own details. They are stored in the account, and what an SOS needs on the phone too. */
public final class UserProfile {

    /** Example texts that earlier versions could store as if the user had typed them. */
    private static final List<String> EXAMPLES =
            Arrays.asList("Full Name", "+1234567890", "email@example.com", "Your Address");

    private UserProfile() {
    }

    /**
     * Stores what is known. Without internet, Firebase sends it later.
     *
     * @param name   null or empty to leave it as it is, like the mobile number
     */
    public static Task<Void> save(Context context, FirebaseUser user, @Nullable String name, @Nullable String mobile) {
        SosStore store = SosStore.get(context);
        store.setUser(user.getUid());
        Map<String, Object> details = new HashMap<>();
        if (user.getEmail() != null) details.put("email", user.getEmail());
        if (!real(name).isEmpty()) {
            details.put("name", real(name));
            store.setUserName(real(name));
        }
        if (!real(mobile).isEmpty()) {
            details.put("mobile", real(mobile));
            store.setMobile(real(mobile));
        }
        return Account.data(user.getUid()).updateChildren(details);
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
