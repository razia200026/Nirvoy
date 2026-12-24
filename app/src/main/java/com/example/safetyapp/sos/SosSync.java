package com.example.safetyapp.sos;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;

import com.example.safetyapp.Contact;
import com.example.safetyapp.UserProfile;
import com.example.safetyapp.helper.PhoneNumbers;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseException;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Copies contacts, message and countdown from the user's account to the phone while the app is open. */
public final class SosSync {

    private static final String TAG = "SosSync";

    private final Context context;
    private final SosStore store;
    private final Map<DatabaseReference, ValueEventListener> listeners = new HashMap<>();

    public SosSync(Context context) {
        this.context = context;
        store = SosStore.get(context);
    }

    public void start(FirebaseUser account) {
        stop();
        store.setUser(account.getUid());
        DatabaseReference user = FirebaseDatabase.getInstance().getReference("Users").child(account.getUid());
        listen(user.child("emergencyContacts"), data -> {
            store.setContacts(readContacts(data));
            SosService.refresh(context); // Its notification says whether an SOS can reach anyone.
        });
        listen(user.child("emergency_message_template"), data -> {
            if (data.exists()) store.setMessage(data.getValue(String.class));
        });
        listen(user.child("countdown_timer_seconds"), data -> {
            if (data.exists()) store.setCountdownSeconds(data.getValue(Integer.class));
        });
        listen(user.child("mobile"), data -> store.setMobile(UserProfile.real(data.getValue(String.class))));
        listen(user.child("name"), data -> {
            String name = UserProfile.real(data.getValue(String.class));
            store.setUserName(name.isEmpty() ? account.getDisplayName() : name);
        });
    }

    public void stop() {
        for (Map.Entry<DatabaseReference, ValueEventListener> entry : listeners.entrySet()) {
            entry.getKey().removeEventListener(entry.getValue());
        }
        listeners.clear();
    }

    /** Skips entries without a number: they cannot be alerted. */
    public static List<Contact> readContacts(DataSnapshot data) {
        List<Contact> contacts = new ArrayList<>();
        for (DataSnapshot child : data.getChildren()) {
            Contact contact = child.getValue(Contact.class);
            if (contact == null || contact.getPhone() == null || contact.getPhone().trim().isEmpty()) continue;
            if (contact.getName() == null || contact.getName().isEmpty()) contact.setName(contact.getPhone());
            contact.setId(child.getKey());
            contact.setPhone(PhoneNumbers.repair(contact.getPhone()));
            contacts.add(contact);
        }
        return contacts;
    }

    private void listen(DatabaseReference ref, Consumer<DataSnapshot> onData) {
        listeners.put(ref, ref.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot data) {
                try {
                    onData.accept(data);
                } catch (DatabaseException e) {
                    Log.e(TAG, "Unexpected data in " + ref.getKey(), e);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.w(TAG, "Keeping the stored copy of " + ref.getKey() + ": " + error.getMessage());
            }
        }));
    }
}
