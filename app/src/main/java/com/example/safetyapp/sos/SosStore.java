package com.example.safetyapp.sos;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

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
    private static final String LAST_LOCATION = "last_location";
    private static final String ACTIVE_SOS = "active_sos";
    private static final String ACTIVE_SOS_SEEN = "active_sos_seen";
    private static final String ACTIVE_SHARE_ID = "active_share_id";

    /** An SOS interrupted longer ago than this is over, for example after the battery ran out. */
    private static final long MAX_INTERRUPTION_MS = 30 * 60_000;
    private static final long SEEN_INTERVAL_MS = 60_000;

    private static SosStore instance;

    private final SharedPreferences prefs;

    public static synchronized SosStore get(Context context) {
        if (instance == null) instance = new SosStore(context.getApplicationContext());
        return instance;
    }

    private SosStore(Context context) {
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public boolean hasUser() {
        return prefs.contains(UID);
    }

    /** One account's contacts must never be alerted for another, so a new user starts empty. */
    public void setUser(String uid) {
        if (!uid.equals(prefs.getString(UID, null))) {
            prefs.edit().clear().putString(UID, uid).apply();
        }
    }

    public void clear() {
        prefs.edit().clear().apply();
    }

    public SosProfile profile() {
        return new SosProfile(prefs.getString(USER_NAME, null), message(), contacts(), countdownSeconds());
    }

    public void setUserName(String name) {
        prefs.edit().putString(USER_NAME, name).apply();
    }

    public String message() {
        return prefs.getString(MESSAGE, SosProfile.DEFAULT_MESSAGE);
    }

    public void setMessage(String message) {
        prefs.edit().putString(MESSAGE, message).apply();
    }

    public int countdownSeconds() {
        return prefs.getInt(COUNTDOWN, SosProfile.DEFAULT_COUNTDOWN_SECONDS);
    }

    public void setCountdownSeconds(int seconds) {
        prefs.edit().putInt(COUNTDOWN, seconds).apply();
    }

    public List<Contact> contacts() {
        try {
            return contactsFrom(new JSONArray(prefs.getString(CONTACTS, "[]")));
        } catch (JSONException e) {
            Log.e(TAG, "Stored contacts are unreadable", e);
            return new ArrayList<>();
        }
    }

    public void setContacts(List<Contact> contacts) {
        try {
            prefs.edit().putString(CONTACTS, toJson(contacts).toString()).apply();
        } catch (JSONException e) {
            Log.e(TAG, "Could not store contacts", e);
        }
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
                    alerted, linked);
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
                    .put("alerted", alerted).put("linked", linked).toString();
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
