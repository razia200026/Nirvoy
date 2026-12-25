package com.example.safetyapp.sos;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.safetyapp.Contact;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** The phone's own copy of what an SOS needs, so an SOS never has to wait for the internet. */
public final class SosStore {

    private static final String TAG = "SosStore";
    private static final String FILE = "sos_store";
    private static final String UID = "uid";
    private static final String USER_NAME = "user_name";
    private static final String MESSAGE = "message";
    private static final String COUNTDOWN = "countdown_seconds";
    private static final String CONTACTS = "contacts";
    private static final String MOBILE = "mobile";
    private static final String PIN = "pin";
    private static final String TESTED = "tested_";
    private static final String LAST_LOCATION = "last_location";
    private static final String ACTIVE_SOS = "active_sos";
    private static final String ACTIVE_SOS_SEEN = "active_sos_seen";
    private static final String ACTIVE_SHARE_ID = "active_share_id";
    private static final String LIVE_PAGE = "live_page_";
    private static final String NEXT_LIVE_PLACE = "next_live_place";

    /** An SOS interrupted longer ago than this is over, for example after the battery ran out. */
    private static final long MAX_INTERRUPTION_MS = 30 * 60_000;
    private static final long SEEN_INTERVAL_MS = 60_000;
    /** So many live pages can a user have on the server, see database.rules.json. */
    static final int LIVE_PLACES = 10;

    private static SosStore instance;

    private final SharedPreferences prefs;
    private final MutableLiveData<SosProfile> profileLive;

    public static synchronized SosStore get(Context context) {
        if (instance == null) instance = new SosStore(context.getApplicationContext());
        return instance;
    }

    private SosStore(Context context) {
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        profileLive = new MutableLiveData<>(profile());
    }

    public boolean hasUser() {
        return prefs.contains(UID);
    }

    /** One account's contacts must never be alerted for another, so a new user starts empty. */
    public void setUser(String uid) {
        if (!uid.equals(prefs.getString(UID, null))) saveProfile(prefs.edit().clear().putString(UID, uid));
    }

    public void clear() {
        saveProfile(prefs.edit().clear());
    }

    public SosProfile profile() {
        return new SosProfile(userName(), message(), contacts(), countdownSeconds());
    }

    /** For screens that show any of it. It can also change on another phone. */
    public LiveData<SosProfile> profileLive() {
        return profileLive;
    }

    private void saveProfile(SharedPreferences.Editor change) {
        change.apply();
        profileLive.setValue(profile());
    }

    /** Empty if unknown. */
    public String userName() {
        return prefs.getString(USER_NAME, "");
    }

    public void setUserName(String name) {
        saveProfile(prefs.edit().putString(USER_NAME, name));
    }

    /** The user's own number, for the live page. Empty if unknown. */
    public String mobile() {
        return prefs.getString(MOBILE, "");
    }

    public void setMobile(String mobile) {
        prefs.edit().putString(MOBILE, mobile).apply();
    }

    /** Empty if the user has not written one. */
    public String message() {
        return prefs.getString(MESSAGE, "");
    }

    public void setMessage(String message) {
        saveProfile(prefs.edit().putString(MESSAGE, message));
    }

    public int countdownSeconds() {
        return prefs.getInt(COUNTDOWN, SosProfile.DEFAULT_COUNTDOWN_SECONDS);
    }

    public void setCountdownSeconds(int seconds) {
        saveProfile(prefs.edit().putInt(COUNTDOWN, seconds));
    }

    public List<Contact> contacts() {
        try {
            return contactsFrom(new JSONArray(prefs.getString(CONTACTS, "[]")));
        } catch (JSONException e) {
            Log.e(TAG, "Stored contacts are unreadable", e);
            return new ArrayList<>();
        }
    }

    /** False after a login, until the contacts of this account have arrived from the server. */
    public boolean knowsContacts() {
        return prefs.contains(CONTACTS);
    }

    public void setContacts(List<Contact> contacts) {
        try {
            saveProfile(prefs.edit().putString(CONTACTS, toJson(contacts).toString()));
        } catch (JSONException e) {
            Log.e(TAG, "Could not store contacts", e);
        }
    }

    /** When this number last got a test message, or 0. */
    public long testedAt(String phone) {
        return prefs.getLong(TESTED + phone, 0);
    }

    public void setTestedAt(String phone, long time) {
        prefs.edit().putLong(TESTED + phone, time).apply();
    }

    @Nullable
    String pinHash() {
        return prefs.getString(PIN, null);
    }

    void setPinHash(@Nullable String hash) {
        prefs.edit().putString(PIN, hash).apply();
    }

    /** Null if no position has ever been seen. */
    SosLocation lastLocation() {
        try {
            JSONObject json = new JSONObject(prefs.getString(LAST_LOCATION, ""));
            return new SosLocation(json.getDouble("lat"), json.getDouble("lon"),
                    (float) json.getDouble("accuracy"), json.getLong("time"));
        } catch (JSONException e) {
            return null;
        }
    }

    void setLastLocation(SosLocation location) {
        try {
            prefs.edit().putString(LAST_LOCATION, new JSONObject()
                    .put("lat", location.latitude).put("lon", location.longitude)
                    .put("accuracy", location.accuracyMeters).put("time", location.timeMs)
                    .toString()).apply();
        } catch (JSONException e) {
            Log.e(TAG, "Could not store the position", e);
        }
    }

    /** The SOS that was running when Android killed the app, or null. */
    SosEngine.Saved activeSos(long now) {
        String stored = prefs.getString(ACTIVE_SOS, null);
        if (stored == null || now - prefs.getLong(ACTIVE_SOS_SEEN, 0) > MAX_INTERRUPTION_MS) return null;
        try {
            JSONObject json = new JSONObject(stored);
            List<Contact> contacts = contactsFrom(json.getJSONArray("contacts"));
            boolean[] alerted = new boolean[contacts.size()];
            boolean[] linked = new boolean[contacts.size()];
            for (int i = 0; i < alerted.length; i++) {
                alerted[i] = json.getJSONArray("alerted").getBoolean(i);
                linked[i] = json.getJSONArray("linked").getBoolean(i);
            }
            return new SosEngine.Saved(json.getLong("id"), SosTrigger.valueOf(json.getString("trigger")),
                    json.getBoolean("active"), json.getLong("deadline"),
                    new SosProfile(json.getString("name"), json.getString("message"), contacts,
                            json.getInt("countdown")),
                    alerted, linked, json.optInt("callsMade"), json.optBoolean("callsStopped"));
        } catch (JSONException | IllegalArgumentException e) {
            Log.e(TAG, "The interrupted SOS is unreadable", e);
            return null;
        }
    }

    /** Called on every change during an SOS, and with null when it ends. */
    void setActiveSos(SosEngine.Saved sos, long now) {
        if (sos == null) {
            prefs.edit().remove(ACTIVE_SOS).remove(ACTIVE_SOS_SEEN).remove(ACTIVE_SHARE_ID).apply();
            return;
        }
        try {
            JSONArray alerted = new JSONArray();
            JSONArray linked = new JSONArray();
            for (boolean b : sos.alerted) alerted.put(b);
            for (boolean b : sos.linked) linked.put(b);
            String json = new JSONObject()
                    .put("id", sos.id).put("trigger", sos.trigger.name())
                    .put("active", sos.active).put("deadline", sos.deadline)
                    .put("name", sos.profile.userName).put("message", sos.profile.message)
                    .put("countdown", sos.profile.countdownSeconds)
                    .put("contacts", toJson(sos.profile.contacts))
                    .put("alerted", alerted).put("linked", linked)
                    .put("callsMade", sos.callsMade).put("callsStopped", sos.callsStopped).toString();
            boolean isDue = now - prefs.getLong(ACTIVE_SOS_SEEN, 0) >= SEEN_INTERVAL_MS;
            if (isDue || !json.equals(prefs.getString(ACTIVE_SOS, null))) {
                prefs.edit().putString(ACTIVE_SOS, json).putLong(ACTIVE_SOS_SEEN, now).apply();
            }
        } catch (JSONException e) {
            Log.e(TAG, "Could not store the running SOS", e);
        }
    }

    String activeShareId() {
        return prefs.getString(ACTIVE_SHARE_ID, null);
    }

    void setActiveShareId(String shareId) {
        prefs.edit().putString(ACTIVE_SHARE_ID, shareId).apply();
    }

    /** The place on the server that this live page has already, or else the one used the longest time ago. */
    int livePlaceFor(String shareId) {
        for (int place = 0; place < LIVE_PLACES; place++) if (shareId.equals(livePageIn(place))) return place;
        return prefs.getInt(NEXT_LIVE_PLACE, 0);
    }

    /** Null if this phone has not put a page there. */
    @Nullable
    String livePageIn(int place) {
        return prefs.getString(LIVE_PAGE + place, null);
    }

    void setLivePage(int place, String shareId) {
        prefs.edit().putString(LIVE_PAGE + place, shareId)
                .putInt(NEXT_LIVE_PLACE, (place + 1) % LIVE_PLACES).apply();
    }

    private static JSONArray toJson(List<Contact> contacts) throws JSONException {
        JSONArray array = new JSONArray();
        for (Contact contact : contacts) {
            array.put(new JSONObject().put("id", contact.getId())
                    .put("name", contact.getName()).put("phone", contact.getPhone()));
        }
        return array;
    }

    private static List<Contact> contactsFrom(JSONArray array) throws JSONException {
        List<Contact> contacts = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject json = array.getJSONObject(i);
            Contact contact = new Contact(json.optString("name"), json.getString("phone"));
            contact.setId(json.optString("id"));
            contacts.add(contact);
        }
        return contacts;
    }
}
