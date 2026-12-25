package com.example.safetyapp.sos;

import android.content.Context;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.Nullable;

import com.example.safetyapp.helper.EmergencyNumbers;
import com.google.android.gms.tasks.Task;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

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
    private static final String PLACES = "LivePages";
    private static final String PAGE_URL = "https://nirvoy-app.web.app/track?id=";
    private static final long LIFETIME_MS = 24 * 60 * 60_000;
    /** The server refuses texts that are too long, and with them the whole page. */
    private static final int MAX_TEXT = 300;

    private final String shareId;
    private final String uid;
    private final boolean isSos;
    private final Context context;
    private final Listener listener;
    private final DatabaseReference ref;
    private SosLocation latest;
    private String address;
    private SosLocation addressPlace;
    /** There is something the page does not show yet. */
    private boolean changed;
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
        SosStore store = SosStore.get(context);
        int place = store.livePlaceFor(shareId);
        openIn(place, store.livePageIn(place), this::openInAnotherPlace);
    }

    /**
     * Each user has ten places for live pages, so that nobody can fill the server with them.
     *
     * @param before the page that was in this place. It has to go in the same step, see database.rules.json.
     */
    private void openIn(int place, @Nullable String before, Runnable onRefused) {
        Map<String, Object> changes = new HashMap<>();
        if (before != null) changes.put(SESSIONS + "/" + before, null);
        changes.put(SESSIONS + "/" + shareId, session(place)); // Last, in case it is the same page.
        changes.put(pathOf(uid, place), shareId);
        SosStore.get(context).setLivePage(place, shareId);
        FirebaseDatabase.getInstance().getReference().updateChildren(changes).addOnSuccessListener(done -> {
            if (closed) return;
            open = true;
            listener.onLiveOpened(urlOf(shareId));
            write();
        }).addOnFailureListener(e -> {
            Log.w(TAG, "Could not create the live page in place " + place, e);
            if (!closed) onRefused.run();
        });
    }

    /** This phone does not know which places are taken if the account was used elsewhere, too. */
    private void openInAnotherPlace() {
        sessionsOf(uid).addOnSuccessListener(sessions -> {
            String[] pages = new String[SosStore.LIVE_PLACES];
            long[] starts = new long[SosStore.LIVE_PLACES];
            for (DataSnapshot session : sessions.getChildren()) {
                for (int place = 0; place < pages.length; place++) {
                    if (!nameOf(place).equals(session.child("place").getValue())) continue;
                    pages[place] = session.getKey();
                    starts[place] = startOf(session);
                }
            }
            int place = choosePlace(starts);
            if (!closed) openIn(place, pages[place], listener::onLiveFailed);
        }).addOnFailureListener(e -> {
            if (!closed) listener.onLiveFailed();
        });
    }

    /** @param starts when the page in each place was opened, 0 if there is none */
    static int choosePlace(long[] starts) {
        int oldest = 0;
        for (int place = 1; place < starts.length; place++) if (starts[place] < starts[oldest]) oldest = place;
        return oldest;
    }

    private static String pathOf(String uid, int place) {
        return PLACES + "/" + uid + "/" + nameOf(place);
    }

    private static String nameOf(int place) {
        return "p" + place;
    }

    private Map<String, Object> session(int place) {
        Map<String, Object> session = new HashMap<>();
        session.put("userId", uid);
        session.put("startTime", ServerValue.TIMESTAMP);
        session.put("isActive", true);
        session.put("isSos", isSos);
        session.put("place", nameOf(place));
        // For the page: these people already know both, they get the SMS from this number.
        SosStore store = SosStore.get(context);
        if (!store.userName().isEmpty()) session.put("name", cut(store.userName()));
        if (!store.mobile().isEmpty()) session.put("phone", cut(store.mobile()));
        EmergencyNumbers numbers = EmergencyNumbers.here(context);
        session.put("country", numbers.country);
        session.put("emergencyNumber", numbers.main);
        return session;
    }

    private static String cut(String text) {
        return text.length() <= MAX_TEXT ? text : text.substring(0, MAX_TEXT);
    }

    /** Also works before open(). Ignores an old position: the page would show it as a new one. */
    public void publish(SosLocation location) {
        if (!location.isFresh(System.currentTimeMillis())) return;
        latest = location;
        changed = true;
        write();
    }

    /** @param words null if there is no address for this place */
    public void setAddress(@Nullable SosLocation place, @Nullable String words) {
        if (words == null) return;
        address = words;
        addressPlace = place;
        changed = latest != null;
        write();
    }

    /** Only one at a time: without internet, old positions would otherwise pile up. */
    private void write() {
        if (!changed || !open || closed || writing) return;
        writing = true;
        changed = false;
        Map<String, Object> position = new HashMap<>();
        position.put("latitude", latest.latitude);
        position.put("longitude", latest.longitude);
        position.put("accuracy", latest.accuracyMeters);
        position.put("timestamp", latest.timeMs);
        position.put("publishedAt", ServerValue.TIMESTAMP); // Right even if this phone's clock is not.
        if (address != null && latest.distanceTo(addressPlace) <= SosEngine.ADDRESS_VALID_METERS) {
            position.put("address", cut(address));
        }
        int battery = Battery.percent(context);
        if (battery >= 0) position.put("battery", battery);
        ref.child("currentLocation").setValue(position).addOnCompleteListener(task -> {
            writing = false;
            if (closed) return;
            if (task.isSuccessful()) listener.onLivePublished();
            write();
        });
    }

    /** @param isSafe the user has said so. Otherwise the page only says that it has ended. */
    public void close(boolean isSafe) {
        closed = true;
        Map<String, Object> end = new HashMap<>();
        end.put("isActive", false);
        end.put("endTime", ServerValue.TIMESTAMP);
        if (isSafe) end.put("isSafe", true);
        ref.updateChildren(end);
    }

    /** Links stop working after a day by themselves; this also removes the data from the server. */
    public static void deleteOld(String uid) {
        long limit = System.currentTimeMillis() - LIFETIME_MS;
        delete(uid, limit, new HashMap<>()).addOnFailureListener(e -> Log.w(TAG, "Old sessions not deleted", e));
    }

    /** For a user who wants to be forgotten. */
    public static Task<Void> deleteAll(String uid) {
        Map<String, Object> places = new HashMap<>();
        for (int place = 0; place < SosStore.LIVE_PLACES; place++) places.put(pathOf(uid, place), null);
        return delete(uid, Long.MAX_VALUE, places);
    }

    /** @param changes what should happen in the same step */
    private static Task<Void> delete(String uid, long startedBefore, Map<String, Object> changes) {
        return sessionsOf(uid).onSuccessTask(sessions -> {
            for (DataSnapshot session : sessions.getChildren()) {
                if (startOf(session) < startedBefore) changes.put(SESSIONS + "/" + session.getKey(), null);
            }
            return FirebaseDatabase.getInstance().getReference().updateChildren(changes);
        });
    }

    private static Task<DataSnapshot> sessionsOf(String uid) {
        return FirebaseDatabase.getInstance().getReference(SESSIONS).orderByChild("userId").equalTo(uid).get();
    }

    private static long startOf(DataSnapshot session) {
        Object start = session.child("startTime").getValue();
        return start instanceof Long ? (Long) start : 0;
    }
}
