package com.example.safetyapp.sos;

import android.content.Context;
import android.os.SystemClock;
import android.util.Base64;

import androidx.annotation.Nullable;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * The optional PIN that stops a running SOS. Kept only on this phone, as a salted hash. Logging out
 * removes it, which is the way back for someone who forgot it.
 */
public final class SosPin {

    public enum Check { CORRECT, WRONG, LOCKED }

    public static final int MIN_LENGTH = 4;
    private static final int MAX_FAILURES = 5;
    private static final long LOCK_MS = 30_000;

    private static int failures;
    private static long lockedUntil;

    private SosPin() {
    }

    public static boolean isSet(Context context) {
        return SosStore.get(context).pinHash() != null;
    }

    /** @param pin the new PIN, or null to remove it */
    public static void set(Context context, @Nullable String pin) {
        if (pin == null) {
            SosStore.get(context).setPinHash(null);
            return;
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        SosStore.get(context).setPinHash(encode(salt) + ":" + encode(hash(pin, salt)));
    }

    /** After several wrong attempts nothing is accepted for a while. */
    public static Check check(Context context, String pin) {
        if (SystemClock.elapsedRealtime() < lockedUntil) return Check.LOCKED;
        String[] stored = SosStore.get(context).pinHash().split(":");
        byte[] entered = hash(pin, Base64.decode(stored[0], Base64.NO_WRAP));
        if (MessageDigest.isEqual(entered, Base64.decode(stored[1], Base64.NO_WRAP))) {
            failures = 0;
            return Check.CORRECT;
        }
        if (++failures < MAX_FAILURES) return Check.WRONG;
        failures = 0;
        lockedUntil = SystemClock.elapsedRealtime() + LOCK_MS;
        return Check.LOCKED;
    }

    private static byte[] hash(String pin, byte[] salt) {
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
                    .generateSecret(new PBEKeySpec(pin.toCharArray(), salt, 10_000, 256)).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e); // Every Android version has this.
        }
    }

    private static String encode(byte[] bytes) {
        return Base64.encodeToString(bytes, Base64.NO_WRAP);
    }
}
