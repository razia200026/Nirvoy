package com.example.safetyapp.account;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;

import androidx.credentials.exceptions.NoCredentialException;

import com.example.safetyapp.R;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class AuthErrorsTest {

    @Test
    public void usualMistakesAreExplained() {
        assertEquals("Wrong email or password", textOf(
                new FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "malformed or expired")));
        assertEquals("This is not an email address", textOf(
                new FirebaseAuthInvalidCredentialsException("ERROR_INVALID_EMAIL", "badly formatted")));
        assertEquals("There already is an account with this email", textOf(
                new FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", "in use")));
        assertEquals("No internet connection", textOf(new FirebaseNetworkException("timeout")));
        assertEquals("There is no Google account on this phone", textOf(new NoCredentialException("none")));
        assertEquals("Could not log in: something else", textOf(new Exception("something else")));
    }

    @Test
    public void aGuestIsToldApartFromSomeoneWithAnAccount() {
        assertTrue(AuthErrors.isTaken(new FirebaseAuthUserCollisionException("ERROR_CREDENTIAL_ALREADY_IN_USE", "in use")));
        assertFalse(AuthErrors.isTaken(new FirebaseAuthInvalidCredentialsException("ERROR_WRONG_PASSWORD", "wrong")));
        assertFalse(AuthErrors.isTaken(new Exception()));
    }

    private static String textOf(Exception e) {
        return AuthErrors.textOf(RuntimeEnvironment.getApplication(), e, R.string.login_failed);
    }
}
