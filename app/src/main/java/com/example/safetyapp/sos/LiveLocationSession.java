package com.example.safetyapp.sos;

import android.content.Context;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

/** One live-location page on the web: creates it, keeps its position current, and closes it. */
public final class LiveLocationSession {

    public interface Listener {
        /** The page exists on the server, so its link can be sent. */
        void onLiveOpened(String url);

        void onLivePublished();

        void onLiveFailed();
    }

    private static final String TAG = "LiveLocationSession";
    private static final String SESSIONS = "LiveLocations";
    private static final String PAGE_URL = "https://safetyapp-2042f.web.app/track?id=";
    private static final long LIFETIME_MS = 24 * 60 * 60_000;

    private final String shareId;
    private final String uid;
    private final boolean isSos;
    private final Context context;
    private final Listener listener;
    private final DatabaseReference ref;
    private SosLocation latest;
    private boolean open;
    private boolean writing;
    /** A late answer from the server must not reach whatever is running by then. */
    private boolean closed;

    public LiveLocationSession(Context context, String shareId, String uid, boolean isSos, Listener listener) {
        this.context = context;
        this.shareId = shareId;
        this.uid = uid;
        this.isSos = isSos;
        this.listener = listener;
        ref = FirebaseDatabase.getInstance().getReference(SESSIONS).child(shareId);
    }

    /** Anyone who knows the ID can watch, so it must be impossible to guess. */
    public static String newId() {
        byte[] random = new byte[16];
        new SecureRandom().nextBytes(random);
        return Base64.encodeToString(random, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
    }

    public static String urlOf(String shareId) {
        return PAGE_URL + shareId;
    }

    /** Without internet this completes, and reports back, once there is a connection. */
    public void open() {
        Map<String, Object> session = new HashMap<>();
        session.put("userId", uid);
        session.put("startTime", ServerValue.TIMESTAMP);
        session.put("isActive", true);
        session.put("isSos", isSos);
        // For the page: these people already know both, they get the SMS from this number.
        SosStore store = SosStore.get(context);
        if (!store.userName().isEmpty()) session.put("name", store.userName());
        if (!store.mobile().isEmpty()) session.put("phone", store.mobile());
        ref.setValue(session).addOnSuccessListener(done -> {
            if (closed) return;
            open = true;
            listener.onLiveOpened(urlOf(shareId));
            if (latest != null) publish(latest);
        }).addOnFailureListener(e -> {
            Log.e(TAG, "Could not create the live page", e);
            if (!closed) listener.onLiveFailed();
        });
    }

    /** Only one write at a time: without internet, old positions would otherwise pile up. */
    public void publish(SosLocation location) {
        latest = location;
        if (!open || closed || writing) return;
        writing = true;
        Map<String, Object> position = new HashMap<>();
        position.put("latitude", location.latitude);
        position.put("longitude", location.longitude);
        position.put("accuracy", location.accuracyMeters);
        position.put("timestamp", location.timeMs);
        position.put("publishedAt", ServerValue.TIMESTAMP); // Right even if this phone's clock is not.
        int battery = Battery.percent(context);
        if (battery >= 0) position.put("battery", battery);
        ref.child("currentLocation").setValue(position).addOnCompleteListener(task -> {
            writing = false;
            if (closed) return;
            if (task.isSuccessful()) listener.onLivePublished();
            if (latest != location) publish(latest);
        });
    }

    public void close() {
        closed = true;
        Map<String, Object> end = new HashMap<>();
        end.put("isActive", false);
        end.put("endTime", ServerValue.TIMESTAMP);
        ref.updateChildren(end);
    }

    /** Links stop working after a day by themselves; this also removes the data from the server. */
    public static void deleteOld(String uid) {
        FirebaseDatabase.getInstance().getReference(SESSIONS).orderByChild("userId").equalTo(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot sessions) {
                        long limit = System.currentTimeMillis() - LIFETIME_MS;
                        for (DataSnapshot session : sessions.getChildren()) {
                            Object start = session.child("startTime").getValue();
                            if (start instanceof Long && (Long) start < limit) session.getRef().removeValue();
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Log.w(TAG, "Old sessions not deleted: " + error.getMessage());
                    }
                });
    }
}
