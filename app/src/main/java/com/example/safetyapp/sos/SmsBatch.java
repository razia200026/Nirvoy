package com.example.safetyapp.sos;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;
import com.example.safetyapp.helper.AppLanguage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** One message to some contacts, outside an SOS. Tells the user how many really went out. */
public final class SmsBatch implements SmsGateway.Listener {

    private final Context context;
    private final List<Contact> contacts;
    private final String text;
    private final Consumer<Contact> onSent;
    private final SmsGateway gateway;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int sent;
    private int failed;

    private SmsBatch(Context context, List<Contact> contacts, String text, @Nullable Consumer<Contact> onSent) {
        this.context = context;
        this.contacts = new ArrayList<>(contacts);
        this.text = text;
        this.onSent = onSent;
        gateway = new SmsGateway(context, this);
    }

    /** @param onSent called on the main thread for every contact whose message went out */
    public static void send(Context context, List<Contact> contacts, String text, @Nullable Consumer<Contact> onSent) {
        SmsBatch batch = new SmsBatch(context.getApplicationContext(), contacts, text, onSent);
        batch.show(R.plurals.message_sending, contacts.size());
        batch.sendFrom(0);
    }

    /** Android lets an app send only so many SMS a minute. The others follow as soon as there is room. */
    private void sendFrom(int first) {
        for (int i = first; i < contacts.size(); i++) {
            long wait = SmsGateway.waitMs(text);
            if (wait > 0) {
                int next = i;
                context.getSystemService(PowerManager.class)
                        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafetyApp::SmsBatch").acquire(wait + 5000);
                handler.postDelayed(() -> goOn(next), wait);
                return;
            }
            gateway.send(i, contacts.get(i).getPhone(), text);
        }
    }

    private void goOn(int next) {
        // "I'm safe" or "TEST, no emergency" must never arrive after the alert of a new SOS.
        if (SosService.state().getValue().phase == SosState.Phase.ACTIVE) gateway.close();
        else sendFrom(next);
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
        return AppLanguage.context(context);
    }
}
