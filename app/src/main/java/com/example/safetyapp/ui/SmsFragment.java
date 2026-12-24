package com.example.safetyapp.ui;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;
import com.example.safetyapp.sos.SmsBatch;
import com.example.safetyapp.sos.SmsGateway;

import java.util.List;
import java.util.function.Consumer;

/** A screen that sends messages. Asks for the permission if needed, then carries on by itself. */
public abstract class SmsFragment extends Fragment {

    private Runnable afterPermission;
    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), this::onAnswer);

    protected SmsFragment(int layout) {
        super(layout);
    }

    /** @param onSent called for every contact whose message went out, also after this screen is gone */
    protected void sendSms(List<Contact> contacts, String text, @Nullable Consumer<Contact> onSent) {
        if (contacts.isEmpty()) {
            Toast.makeText(requireContext(), R.string.message_no_contacts, Toast.LENGTH_LONG).show();
        } else if (SmsGateway.isAllowed(requireContext())) {
            SmsBatch.send(requireContext(), contacts, text, onSent);
        } else {
            afterPermission = () -> sendSms(contacts, text, onSent);
            permission.launch(Manifest.permission.SEND_SMS);
        }
    }

    private void onAnswer(boolean granted) {
        Runnable next = afterPermission;
        afterPermission = null;
        if (granted && next != null) next.run();
        else Toast.makeText(requireContext(), R.string.message_sms_refused, Toast.LENGTH_LONG).show();
    }

    /** WhatsApp cannot send by itself: the user picks the chats and presses send. */
    public static void shareOnWhatsApp(Context context, String text) {
        Intent share = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        try {
            context.startActivity(new Intent(share).setPackage("com.whatsapp"));
        } catch (ActivityNotFoundException e) {
            context.startActivity(Intent.createChooser(share, null));
        }
    }
}
