package com.example.safetyapp.account;

import android.app.Activity;
import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import com.example.safetyapp.R;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.function.Consumer;

/** Lets the user choose one of the Google accounts on this phone. */
final class GoogleLogin {

    private static final String TAG = "GoogleLogin";

    private GoogleLogin() {
    }

    /** Neither is called if the user closes the choice. */
    static void choose(Activity activity, Consumer<AuthCredential> onChosen, Consumer<Exception> onFailure) {
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(new GetSignInWithGoogleOption.Builder(
                        activity.getString(R.string.default_web_client_id)).build())
                .build();
        CredentialManager.create(activity).getCredentialAsync(activity, request, null,
                ContextCompat.getMainExecutor(activity),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse answer) {
                        try {
                            String token = GoogleIdTokenCredential.createFrom(answer.getCredential().getData()).getIdToken();
                            onChosen.accept(GoogleAuthProvider.getCredential(token, null));
                        } catch (RuntimeException e) { // Not a Google account after all.
                            onFailure.accept(e);
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (!(e instanceof GetCredentialCancellationException)) onFailure.accept(e);
                    }
                });
    }

    /** Otherwise the next login might take the same account without asking. */
    static void forget(Context context) {
        CredentialManager.create(context).clearCredentialStateAsync(new ClearCredentialStateRequest(), null,
                ContextCompat.getMainExecutor(context),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void done) {
                    }

                    @Override
                    public void onError(@NonNull ClearCredentialException e) {
                        Log.w(TAG, "The last Google account is still remembered", e);
                    }
                });
    }
}
