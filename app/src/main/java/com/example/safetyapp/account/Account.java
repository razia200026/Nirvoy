package com.example.safetyapp.account;

import android.content.Context;

import androidx.annotation.Nullable;

import com.example.safetyapp.sos.LiveLocationSession;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

/**
 * The account that contacts and settings belong to. People can start without signing up: they are
 * then a guest, with an account that only this phone can open. Signing up later keeps everything.
 */
public final class Account {

    private Account() {
    }

    @Nullable
    public static FirebaseUser current() {
        return FirebaseAuth.getInstance().getCurrentUser();
    }

    public static boolean isGuest() {
        FirebaseUser user = current();
        return user != null && user.isAnonymous();
    }

    /** Whether the user logs in with a password, and not with Google. */
    static boolean hasPassword() {
        FirebaseUser user = current();
        if (user == null) return false;
        for (UserInfo way : user.getProviderData()) {
            if (EmailAuthProvider.PROVIDER_ID.equals(way.getProviderId())) return true;
        }
        return false;
    }

    /** Where everything about this user is stored. Nobody else can read it. */
    public static DatabaseReference data(String uid) {
        return FirebaseDatabase.getInstance().getReference("Users").child(uid);
    }

    /** Logs in. For a guest, this turns the data on this phone into a real account. */
    static Task<AuthResult> open(AuthCredential credential) {
        return isGuest() ? current().linkWithCredential(credential)
                : FirebaseAuth.getInstance().signInWithCredential(credential);
    }

    /** Not for guests: nobody could ever get back to their data. */
    public static void logOut(Context context) {
        FirebaseAuth.getInstance().signOut();
        GoogleLogin.forget(context);
    }

    /**
     * Removes everything this app has stored about the user on the server, and then the account.
     * Needs internet, and a login that is only a few minutes old.
     */
    static Task<Void> delete(Context context) {
        FirebaseUser user = current();
        if (user == null) return Tasks.forResult(null);
        // Asks the server first. Otherwise, without internet, this would wait for a connection forever.
        return user.getIdToken(true)
                .onSuccessTask(token -> LiveLocationSession.deleteAll(user.getUid()))
                .onSuccessTask(done -> data(user.getUid()).removeValue())
                .onSuccessTask(done -> user.delete())
                .addOnSuccessListener(done -> logOut(context));
    }
}
