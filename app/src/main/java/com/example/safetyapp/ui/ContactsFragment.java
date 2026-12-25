package com.example.safetyapp.ui;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;
import com.example.safetyapp.account.Account;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.sos.SosStore;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.database.DatabaseReference;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The emergency contacts. Changes are written to the user's account. The list itself shows the
 * phone's own copy, which BaseActivity keeps up to date, so it also works without internet.
 */
public class ContactsFragment extends SmsFragment implements ContactsAdapter.Actions {

    /** Android sends 30 SMS a minute, and an SOS in Bangla needs three for each contact. */
    static final int MAX_CONTACTS = 10;

    private final ActivityResultLauncher<Intent> picker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent picked = result.getData();
                if (result.getResultCode() == Activity.RESULT_OK && picked != null && picked.getData() != null) {
                    addPicked(picked.getData());
                }
            });

    private ContactsAdapter adapter;

    public ContactsFragment() {
        super(R.layout.fragment_contacts);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new ContactsAdapter(this);
        ((RecyclerView) view.findViewById(R.id.list_contacts)).setAdapter(adapter);
        view.findViewById(R.id.btn_contact_add).setOnClickListener(v -> askHowToAdd());
        View empty = view.findViewById(R.id.group_contacts_empty);
        SosStore.get(requireContext()).profileLive().observe(getViewLifecycleOwner(), profile -> {
            adapter.submitList(profile.contacts);
            empty.setVisibility(profile.contacts.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void askHowToAdd() {
        SosStore store = SosStore.get(requireContext());
        // A new contact would get the ID of one that this phone does not know yet, and replace it.
        String problem = !store.knowsContacts() ? getString(R.string.contact_not_loaded)
                : store.contacts().size() >= MAX_CONTACTS ? getString(R.string.contact_too_many, MAX_CONTACTS) : null;
        if (problem != null) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setMessage(problem)
                    .setPositiveButton(R.string.ok, null)
                    .show();
            return;
        }
        ChoiceDialog.show(requireContext(), R.string.contact_add,
                new int[]{R.drawable.icon_people, R.drawable.icon_dialpad},
                new int[]{R.string.contact_from_phone, R.string.contact_type_in}, which -> {
                    if (which == 0) pick();
                    else showEditor(null);
                });
    }

    /** Picking a single number needs no permission: the user hands over just that one. */
    private void pick() {
        try {
            picker.launch(new Intent(Intent.ACTION_PICK, Phone.CONTENT_URI));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), R.string.contact_no_picker, Toast.LENGTH_LONG).show();
        }
    }

    private void addPicked(Uri number) {
        String[] columns = {Phone.DISPLAY_NAME, Phone.NUMBER};
        try (Cursor cursor = requireContext().getContentResolver().query(number, columns, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) return;
            String phone = PhoneNumbers.normalize(requireContext(), cursor.getString(1));
            int problem = problemWith(phone, null);
            if (problem == 0) save(null, cursor.getString(0), phone);
            else Toast.makeText(requireContext(), problem, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void edit(Contact contact) {
        showEditor(contact);
    }

    /** @param existing the contact to change, or null to add one */
    private void showEditor(@Nullable Contact existing) {
        View view = getLayoutInflater().inflate(R.layout.dialog_contact, null);
        TextInputLayout nameField = view.findViewById(R.id.field_contact_name);
        TextInputLayout phoneField = view.findViewById(R.id.field_contact_phone);
        if (existing != null) {
            nameField.getEditText().setText(existing.getName());
            phoneField.getEditText().setText(PhoneNumbers.pretty(requireContext(), existing.getPhone()));
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.contact_add : R.string.contact_edit)
                .setView(view)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        nameField.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
        // Set here instead of above, so that the dialog stays open when something is wrong.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameField.getEditText().getText().toString().trim();
            String phone = PhoneNumbers.normalize(requireContext(), phoneField.getEditText().getText().toString());
            int problem = problemWith(phone, existing);
            nameField.setError(name.isEmpty() ? getString(R.string.contact_needs_name) : null);
            phoneField.setError(problem == 0 ? null : getString(problem));
            if (name.isEmpty() || problem != 0) return;
            save(existing, name, phone);
            dialog.dismiss();
        });
    }

    /** @return the message to show, or 0 if the number is fine */
    private int problemWith(@Nullable String phone, @Nullable Contact existing) {
        if (phone == null) return R.string.contact_bad_number;
        for (Contact contact : SosStore.get(requireContext()).contacts()) {
            boolean isItself = existing != null && contact.getId().equals(existing.getId());
            if (!isItself && phone.equals(contact.getPhone())) return R.string.contact_duplicate;
        }
        return 0;
    }

    private void save(@Nullable Contact existing, @Nullable String name, String phone) {
        String shown = name == null || name.trim().isEmpty() ? phone : name.trim();
        int longest = getResources().getInteger(R.integer.max_name);
        Contact contact = new Contact(shown.length() > longest ? shown.substring(0, longest) : shown, phone);
        String id = existing == null ? newId(SosStore.get(requireContext()).contacts()) : existing.getId();
        // Without internet the change is kept, and sent later. So only a refusal is worth a message.
        account().child(id).setValue(contact).addOnFailureListener(this::showNotSaved);
        Toast.makeText(requireContext(), existing == null ? R.string.contact_added : R.string.contact_updated,
                Toast.LENGTH_SHORT).show();
    }

    /**
     * The server only accepts c00 to c99, so that nobody can fill it with contacts. Everyone is alerted and called
     * in the order of these IDs. So a new contact comes last, also after those with the IDs of earlier versions.
     */
    static String newId(List<Contact> contacts) {
        List<String> taken = new ArrayList<>();
        for (Contact contact : contacts) taken.add(contact.getId());
        int next = 0;
        for (int i = 0; i <= 99; i++) if (taken.contains(idOf(i))) next = i + 1;
        if (next > 99) next = 0;
        while (taken.contains(idOf(next))) next++;
        return idOf(next);
    }

    private static String idOf(int number) {
        return String.format(Locale.US, "c%02d", number);
    }

    @Override
    public void delete(Contact contact) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(getString(R.string.contact_delete_question, contact.getName()))
                .setPositiveButton(R.string.contact_menu_delete, (dialog, which) -> {
                    account().child(contact.getId()).removeValue().addOnFailureListener(this::showNotSaved);
                    Toast.makeText(requireContext(), R.string.contact_deleted, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public void test(Contact contact) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(getString(R.string.contact_test_question, contact.getName()))
                .setPositiveButton(R.string.contact_test_send, (dialog, which) -> {
                    List<Contact> one = Collections.singletonList(contact);
                    SosStore store = SosStore.get(requireContext());
                    sendSms(one, getString(R.string.sms_test), sent -> {
                        store.setTestedAt(sent.getPhone(), System.currentTimeMillis());
                        adapter.notifyItemRangeChanged(0, adapter.getItemCount());
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showNotSaved(Exception e) {
        if (isAdded()) Toast.makeText(requireContext(), R.string.contact_not_saved, Toast.LENGTH_LONG).show();
    }

    private static DatabaseReference account() {
        return Account.data(Account.current().getUid()).child("emergencyContacts");
    }
}
