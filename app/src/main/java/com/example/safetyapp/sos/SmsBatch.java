package com.example.safetyapp.sos;

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** One message to some contacts, outside an SOS. Tells the user how many really went out. */
public final class SmsBatch implements SmsGateway.Listener {

    private final Context context;
    private final List<Contact> contacts;
    private final Consumer<Contact> onSent;
    private final SmsGateway gateway;
    private int sent;
    private int failed;

    private SmsBatch(Context context, List<Contact> contacts, @Nullable Consumer<Contact> onSent) {
        this.context = context;
        this.contacts = new ArrayList<>(contacts);
        this.onSent = onSent;
        gateway = new SmsGateway(context, this);
    }

    /** @param onSent called on the main thread for every contact whose message went out */
    public static void send(Context context, List<Contact> contacts, String text, @Nullable Consumer<Contact> onSent) {
        SmsBatch batch = new SmsBatch(context.getApplicationContext(), contacts, onSent);
        batch.show(R.plurals.message_sending, contacts.size());
        for (int i = 0; i < batch.contacts.size(); i++) {
            batch.gateway.send(i, batch.contacts.get(i).getPhone(), text);
        }
    }

    @Override
    public void onSmsSent(int token) {
        sent++;
        if (onSent != null) onSent.accept(contacts.get(token));
        finishWhenDone();
    }

    @Override
    public void onSmsFailed(int token, boolean noPermission) {
        failed++;
        finishWhenDone();
    }

    @Override
    public void onSmsDelivered(int token) {
    }

    private void finishWhenDone() {
        if (sent + failed < contacts.size()) return;
        gateway.close();
        if (failed == 0) {
            show(R.plurals.message_sent, sent);
        } else {
            Toast.makeText(context, texts().getString(R.string.message_partly_sent, sent, contacts.size()),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void show(int plural, int count) {
        Toast.makeText(context, texts().getResources().getQuantityString(plural, count, count),
                Toast.LENGTH_LONG).show();
    }

    private Context texts() {
        return ContextCompat.getContextForLanguage(context);
    }
}
