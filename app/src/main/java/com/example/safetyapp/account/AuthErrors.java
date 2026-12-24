package com.example.safetyapp.account;

import android.content.Context;

import androidx.credentials.exceptions.GetCredentialProviderConfigurationException;
import androidx.credentials.exceptions.NoCredentialException;

import com.example.safetyapp.R;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthException;

/** Explains a failed login in the language of the app. Firebase itself only does so in English. */
final class AuthErrors {

    private AuthErrors() {
    }

    /** @param otherwise a text with room for the original message, for everything unusual */
    static String textOf(Context context, Exception e, int otherwise) {
        if (e instanceof FirebaseNetworkException) return context.getString(R.string.auth_no_internet);
        if (e instanceof FirebaseTooManyRequestsException) return context.getString(R.string.auth_too_often);
        if (e instanceof NoCredentialException) return context.getString(R.string.auth_no_google_account);
        if (e instanceof GetCredentialProviderConfigurationException) {
            return context.getString(R.string.auth_no_google);
        }
        if (isTaken(e)) return context.getString(R.string.auth_email_taken);
        if (isWrongPassword(e)) return context.getString(R.string.auth_wrong);
        if (e instanceof FirebaseAuthException) {
            switch (((FirebaseAuthException) e).getErrorCode()) {
                case "ERROR_INVALID_EMAIL":
                    return context.getString(R.string.auth_not_an_email);
                case "ERROR_USER_NOT_FOUND":
                    return context.getString(R.string.auth_unknown);
                case "ERROR_USER_MISMATCH":
                    return context.getString(R.string.auth_other_account);
            }
        }
        return context.getString(otherwise, e.getLocalizedMessage());
    }

    /** Somebody has signed up with this email or Google account before, most likely the user. */
    static boolean isTaken(Exception e) {
        if (!(e instanceof FirebaseAuthException)) return false;
        String code = ((FirebaseAuthException) e).getErrorCode();
        return code.equals("ERROR_EMAIL_ALREADY_IN_USE") || code.equals("ERROR_CREDENTIAL_ALREADY_IN_USE");
    }

    private static boolean isWrongPassword(Exception e) {
        if (!(e instanceof FirebaseAuthException)) return false;
        String code = ((FirebaseAuthException) e).getErrorCode();
        return code.equals("ERROR_WRONG_PASSWORD") || code.equals("ERROR_INVALID_CREDENTIAL");
    }
}
