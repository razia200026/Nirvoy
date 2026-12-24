package com.example.safetyapp;

import android.content.Context;

import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.CommonStatusCodes;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthException;

/** Explains a failed login in the language of the app. Firebase itself only does so in English. */
final class AuthErrors {

    private AuthErrors() {
    }

    /** @param otherwise a text with room for Firebase's own message, for everything unusual */
    static String textOf(Context context, Exception e, int otherwise) {
        boolean isGoogleOffline = e instanceof ApiException
                && ((ApiException) e).getStatusCode() == CommonStatusCodes.NETWORK_ERROR;
        if (isGoogleOffline || e instanceof FirebaseNetworkException) return context.getString(R.string.auth_no_internet);
        if (e instanceof FirebaseTooManyRequestsException) return context.getString(R.string.auth_too_often);
        if (e instanceof FirebaseAuthException) {
            switch (((FirebaseAuthException) e).getErrorCode()) {
                case "ERROR_INVALID_EMAIL":
                    return context.getString(R.string.auth_not_an_email);
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return context.getString(R.string.auth_email_taken);
                case "ERROR_USER_NOT_FOUND":
                    return context.getString(R.string.auth_unknown);
            }
        }
        return context.getString(otherwise, e.getLocalizedMessage());
    }

    /** Only ask this after a login with a password: a refused Google account can have the same code. */
    static boolean isWrongPassword(Exception e) {
        if (!(e instanceof FirebaseAuthException)) return false;
        String code = ((FirebaseAuthException) e).getErrorCode();
        return code.equals("ERROR_WRONG_PASSWORD") || code.equals("ERROR_INVALID_CREDENTIAL");
    }
}
