package com.example.safetyapp;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.view.View;
import android.widget.*;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.safetyapp.adapter.ContactsAdapter;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosStore;
import com.example.safetyapp.sos.SosSync;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SaveSMSActivity extends BaseActivity {

    private DatabaseReference dbRef;
    private FirebaseUser currentUser;
    private ContactsAdapter adapter;
    private List<Contact> contacts = new ArrayList<>();

    private View tvNoContacts;
    private RecyclerView rvContacts;
    private Button btnAddContact, btnSaveMessage;
    private EditText etEmergencyMessage;
    private Spinner spinnerCountdown;

    /** What each position in the countdown spinner stands for. */
    private static final int[] COUNTDOWNS = {5, 10, 30, 0};

    private SosStore store;
    private ValueEventListener contactsListener;

    private static final int REQUEST_PICK_CONTACT = 1002;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Setup layout with toolbar, back button, and no bottom nav
        setupLayout(R.layout.activity_save_sms, "Emergency Contacts", true, R.id.nav_home, false);

        currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        dbRef = FirebaseDatabase.getInstance().getReference("Users")
                .child(currentUser.getUid()).child("emergencyContacts");
        store = SosStore.get(this);

        // Views
        btnAddContact = findViewById(R.id.btn_add_contact);
        btnSaveMessage = findViewById(R.id.btn_save_message);
        etEmergencyMessage = findViewById(R.id.et_emergency_message);
        spinnerCountdown = findViewById(R.id.spinner_countdown);
        tvNoContacts = findViewById(R.id.tv_no_contacts);
        rvContacts = findViewById(R.id.rv_contacts);

        rvContacts.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ContactsAdapter(contacts, this::deleteContact, this::showContactDialog);
        rvContacts.setAdapter(adapter);

        loadEmergencyContacts();
        etEmergencyMessage.setText(store.message());
        for (int i = 0; i < COUNTDOWNS.length; i++) {
            if (COUNTDOWNS[i] == store.countdownSeconds()) spinnerCountdown.setSelection(i);
        }

        btnAddContact.setOnClickListener(this::showContactOptionsMenu);

        btnSaveMessage.setOnClickListener(v -> {
            String message = etEmergencyMessage.getText().toString().trim();
            if (message.isEmpty()) {
                Toast.makeText(this, "Message cannot be empty", Toast.LENGTH_SHORT).show();
                return;
            }

            int countdownSeconds = COUNTDOWNS[spinnerCountdown.getSelectedItemPosition()];
            store.setMessage(message);
            store.setCountdownSeconds(countdownSeconds);
            Toast.makeText(this, "Message & Countdown saved", Toast.LENGTH_SHORT).show();

            DatabaseReference userRef = FirebaseDatabase.getInstance()
                    .getReference("Users")
                    .child(currentUser.getUid());

            Map<String, Object> updateMap = new HashMap<>();
            updateMap.put("emergency_message_template", message);
            updateMap.put("countdown_timer_seconds", countdownSeconds);

            userRef.updateChildren(updateMap)
                    .addOnFailureListener(e -> Toast.makeText(this, "Saved on this phone, but not in your account", Toast.LENGTH_LONG).show());
        });
    }

    private void loadEmergencyContacts() {
        contactsListener = dbRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                contacts.clear();
                contacts.addAll(SosSync.readContacts(snapshot));
                store.setContacts(contacts); // Also when offline, so an SOS can use them right away.
                SosService.refresh(SaveSMSActivity.this);
                adapter.notifyDataSetChanged();
                tvNoContacts.setVisibility(contacts.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(SaveSMSActivity.this, "Failed to load contacts", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (contactsListener != null) dbRef.removeEventListener(contactsListener);
    }

    private void showContactOptionsMenu(View anchor) {
        PopupMenu popupMenu = new PopupMenu(this, anchor);
        popupMenu.getMenuInflater().inflate(R.menu.contact_menu, popupMenu.getMenu());
        popupMenu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.menu_add_manual) {
                showContactDialog(null);
                return true;
            } else if (item.getItemId() == R.id.menu_pick_contact) {
                openContactPicker();
                return true;
            }
            return false;
        });
        popupMenu.show();
    }

    /** @param existing the contact to change, or null to add one */
    private void showContactDialog(@Nullable Contact existing) {
        View view = getLayoutInflater().inflate(R.layout.dialog_add_contact, null);
        EditText etName = view.findViewById(R.id.et_name);
        EditText etPhone = view.findViewById(R.id.et_phone);
        if (existing != null) {
            etName.setText(existing.getName());
            etPhone.setText(existing.getPhone());
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .setTitle(existing == null ? "Add Contact" : "Edit Contact")
                .setPositiveButton(existing == null ? "Add" : "Update", null)
                .setNegativeButton("Cancel", null)
                .show();
        // Set here instead of above, so that the dialog stays open when something is wrong.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String typed = etPhone.getText().toString();
            int problem = problemWith(PhoneNumbers.normalize(this, typed), existing);
            if (name.isEmpty()) {
                etName.setError(getString(R.string.contact_needs_name));
            } else if (problem != 0) {
                etPhone.setError(getString(problem));
            } else {
                saveContact(existing, name, PhoneNumbers.normalize(this, typed));
                dialog.dismiss();
            }
        });
    }

    /** @return the message to show, or 0 if the number is fine */
    private int problemWith(@Nullable String phone, @Nullable Contact existing) {
        if (phone == null) return R.string.contact_bad_number;
        for (Contact contact : contacts) {
            // By ID: the list may have been reloaded while the dialog was open.
            boolean isItself = existing != null && contact.getId().equals(existing.getId());
            if (!isItself && phone.equals(contact.getPhone())) return R.string.contact_duplicate;
        }
        return 0;
    }

    private void saveContact(@Nullable Contact existing, String name, String phone) {
        Contact contact = existing == null ? new Contact() : existing;
        contact.setName(name);
        contact.setPhone(phone);
        DatabaseReference ref = existing == null ? dbRef.push() : dbRef.child(existing.getId());
        // Without internet the change is kept, and sent later. So only a refusal is worth a message.
        ref.setValue(contact).addOnFailureListener(this::showNotSaved);
        Toast.makeText(this, existing == null ? R.string.contact_added : R.string.contact_updated, Toast.LENGTH_SHORT).show();
    }

    private void showNotSaved(Exception e) {
        Toast.makeText(this, R.string.contact_not_saved, Toast.LENGTH_LONG).show();
    }

    private void deleteContact(String contactId) {
        dbRef.child(contactId).removeValue().addOnFailureListener(this::showNotSaved);
        Toast.makeText(this, R.string.contact_deleted, Toast.LENGTH_SHORT).show();
    }

    /** Picking a single number needs no permission: the user hands over just that one. */
    private void openContactPicker() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_PICK, Phone.CONTENT_URI), REQUEST_PICK_CONTACT);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.contact_no_picker, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PICK_CONTACT || resultCode != Activity.RESULT_OK || data == null) return;
        String[] columns = {Phone.DISPLAY_NAME, Phone.NUMBER};
        try (Cursor cursor = getContentResolver().query(data.getData(), columns, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) return;
            String phone = PhoneNumbers.normalize(this, cursor.getString(1));
            int problem = problemWith(phone, null);
            if (problem == 0) saveContact(null, cursor.getString(0), phone);
            else Toast.makeText(this, problem, Toast.LENGTH_LONG).show();
        }
    }
}
