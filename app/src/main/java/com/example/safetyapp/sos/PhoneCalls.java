package com.example.safetyapp.sos;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.safetyapp.helper.PhoneNumbers;

import java.util.List;

/** Calls that start at once. Emergency numbers are not among them: Android reserves those for the dialer. */
public final class PhoneCalls {

    /** Android asks for both in one question. The second tells whether a call is still going on. */
    public static final String[] PERMISSIONS = {
            Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE};

    private static final String TAG = "PhoneCalls";

    private PhoneCalls() {
    }

    /** False on most tablets. */
    public static boolean isPossible(Context context) {
        return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
    }

    public static boolean isAllowed(Context context) {
        for (String permission : PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    /** For a tap on a contact. Without the permission, the dialer opens with the number filled in. */
    public static void callOrDial(Context context, String number) {
        if (isPossible(context) && isAllowed(context)) start(context, number);
        else PhoneNumbers.dial(context, number);
    }

    @SuppressLint("MissingPermission") // Without it nothing happens, except for the note in the log.
    static void start(Context context, String number) {
        try {
            TelecomManager telecom = context.getSystemService(TelecomManager.class);
            Bundle options = new Bundle();
            options.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simToUse(telecom));
            telecom.placeCall(Uri.fromParts(PhoneAccount.SCHEME_TEL, number, null), options);
        } catch (RuntimeException e) {
            Log.e(TAG, "The call could not be started", e);
        }
    }

    @SuppressLint("MissingPermission") // Checked by isAllowed.
    static boolean isActive(Context context) {
        TelecomManager telecom = context.getSystemService(TelecomManager.class);
        return telecom != null && isAllowed(context) && telecom.isInCall();
    }

    /** With two SIMs and "ask every time", Android would wait until the user has chosen one. */
    @SuppressLint("MissingPermission")
    @Nullable
    private static PhoneAccountHandle simToUse(TelecomManager telecom) {
        PhoneAccountHandle standard = telecom.getDefaultOutgoingPhoneAccount(PhoneAccount.SCHEME_TEL);
        if (standard != null) return standard;
        List<PhoneAccountHandle> sims = telecom.getCallCapablePhoneAccounts();
        return sims.isEmpty() ? null : sims.get(0);
    }
}
