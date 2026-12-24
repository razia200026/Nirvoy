package com.example.safetyapp.helper;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;
import com.example.safetyapp.sos.SmsGateway;
import com.example.safetyapp.sos.SosStore;

import java.util.List;

/** Sends a message the user wrote to all emergency contacts. An SOS goes through SosService instead. */
public class EmergencyMessageHelper {

    private static final int SMS_PERMISSION_CODE = 102;

    private final Activity activity;

    public EmergencyMessageHelper(Activity activity) {
        this.activity = activity;
    }

    /** @param method "sms", or "whatsapp" to open a chat per contact with the text filled in */
    public void sendCustomMessage(String method, String message) {
        List<Contact> contacts = SosStore.get(activity).contacts();
        if (contacts.isEmpty()) {
            Toast.makeText(activity, R.string.message_no_contacts, Toast.LENGTH_LONG).show();
        } else if ("whatsapp".equals(method)) {
            for (Contact contact : contacts) openWhatsApp(contact.getPhone(), message);
        } else if (!SmsGateway.isAllowed(activity)) {
            Toast.makeText(activity, R.string.message_allow_sms, Toast.LENGTH_LONG).show();
            ActivityCompat.requestPermissions(activity, new String[]{Manifest.permission.SEND_SMS}, SMS_PERMISSION_CODE);
        } else {
            new Batch(activity.getApplicationContext(), contacts.size()).send(contacts, message);
        }
    }

    private void openWhatsApp(String phone, String message) {
        String number = phone.replaceAll("[^0-9]", "");
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://wa.me/" + number + "?text=" + Uri.encode(message))));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, "Error sending WhatsApp message", Toast.LENGTH_SHORT).show();
        }
    }

    /** One message to several people. Tells the user how many really went out. */
    private static final class Batch implements SmsGateway.Listener {
        private final Context context;
        private final SmsGateway gateway;
        private final int total;
        private int sent;
        private int failed;

        Batch(Context context, int total) {
            this.context = context;
            this.total = total;
            gateway = new SmsGateway(context, this);
        }

        void send(List<Contact> contacts, String message) {
            Toast.makeText(context, context.getString(R.string.message_sending, total), Toast.LENGTH_SHORT).show();
            for (int i = 0; i < contacts.size(); i++) gateway.send(i, contacts.get(i).getPhone(), message);
        }

        @Override
        public void onSmsSent(int token) {
            sent++;
            reportWhenDone();
        }

        @Override
        public void onSmsFailed(int token, boolean noPermission) {
            failed++;
            reportWhenDone();
        }

        @Override
        public void onSmsDelivered(int token) {
        }

        private void reportWhenDone() {
            if (sent + failed < total) return;
            gateway.close();
            Toast.makeText(context, failed == 0 ? context.getString(R.string.message_sent, total)
                    : context.getString(R.string.message_partly_sent, sent, total), Toast.LENGTH_LONG).show();
        }
    }
}
