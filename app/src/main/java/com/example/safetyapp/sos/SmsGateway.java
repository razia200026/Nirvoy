package com.example.safetyapp.sos;

import android.Manifest;
import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.telephony.SmsManager;
import android.telephony.SmsMessage;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Sends SMS and reports what really happened to each one. Results arrive on the main thread. */
public final class SmsGateway {

    public interface Listener {
        void onSmsSent(int token);

        void onSmsDelivered(int token);

        void onSmsFailed(int token, boolean noPermission);
    }

    private static final class Parts {
        int unsent;
        int undelivered;
        boolean failed;
    }

    private static final String TAG = "SmsGateway";
    private static final String EXTRA_TOKEN = "token";

    /** Android counts the messages of the whole app, so all gateways share it. */
    @VisibleForTesting
    static SmsLimit limit = new SmsLimit();

    private static int lastRequestCode;

    private final Context context;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<Integer, Parts> messages = new HashMap<>();
    /** Different for each gateway, so that two in use at once do not mix up their results. */
    private final String sentAction;
    private final String deliveredAction;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent intent) {
            int token = intent.getIntExtra(EXTRA_TOKEN, -1);
            Parts parts = messages.get(token);
            if (parts == null || parts.failed) return;
            if (deliveredAction.equals(intent.getAction())) {
                if (isDelivered(intent) && --parts.undelivered == 0) listener.onSmsDelivered(token);
            } else if (getResultCode() == Activity.RESULT_OK) {
                if (--parts.unsent == 0) listener.onSmsSent(token);
            } else {
                Log.w(TAG, "SMS " + token + " failed with code " + getResultCode());
                parts.failed = true;
                listener.onSmsFailed(token, false);
            }
        }
    };

    public SmsGateway(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        String prefix = context.getPackageName() + ".SMS_" + System.identityHashCode(this);
        sentAction = prefix + "_SENT";
        deliveredAction = prefix + "_DELIVERED";
        IntentFilter filter = new IntentFilter(sentAction);
        filter.addAction(deliveredAction);
        ContextCompat.registerReceiver(this.context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    public void close() {
        context.unregisterReceiver(receiver);
        handler.removeCallbacksAndMessages(null);
    }

    public static boolean isAllowed(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** How long Android wants this message to wait, because the app has sent many already. 0 if it can go now. */
    static long waitMs(String text) {
        try {
            return limit.waitFor(SmsMessage.calculateLength(text, false)[0], SystemClock.elapsedRealtime());
        } catch (RuntimeException e) { // Never a reason to hold back an SOS.
            Log.e(TAG, "Android could not measure a message", e);
            return 0;
        }
    }

    public void send(int token, String phone, String text) {
        if (!isAllowed(context)) {
            handler.post(() -> listener.onSmsFailed(token, true));
            return;
        }
        try {
            SmsManager manager = smsManager();
            ArrayList<String> texts = manager.divideMessage(text);
            Parts parts = new Parts();
            parts.unsent = parts.undelivered = texts.size();
            messages.put(token, parts);
            ArrayList<PendingIntent> sent = new ArrayList<>();
            ArrayList<PendingIntent> delivered = new ArrayList<>();
            for (int i = 0; i < texts.size(); i++) {
                sent.add(report(sentAction, token));
                delivered.add(report(deliveredAction, token));
            }
            limit.add(texts.size(), SystemClock.elapsedRealtime());
            manager.sendMultipartTextMessage(phone, null, texts, sent, delivered);
        } catch (RuntimeException e) { // No SIM, no telephony, or a number that is not one.
            Log.e(TAG, "SMS " + token + " could not be handed to Android", e);
            handler.post(() -> listener.onSmsFailed(token, false));
        }
    }

    /** False when the phone is certainly not on a mobile network. Needs no permission. */
    public boolean hasMobileService() {
        TelephonyManager telephony = context.getSystemService(TelephonyManager.class);
        return telephony != null && !TextUtils.isEmpty(telephony.getNetworkOperator());
    }

    /**
     * With two SIMs and "ask every time", Android would show a SIM picker and hold the message
     * until someone answers it. An SOS cannot wait for that, so pick the SIM used for calls or data.
     */
    private SmsManager smsManager() {
        int sim = SubscriptionManager.getDefaultSmsSubscriptionId();
        if (sim == SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            sim = SubscriptionManager.getDefaultVoiceSubscriptionId();
        }
        if (sim == SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            sim = SubscriptionManager.getDefaultDataSubscriptionId();
        }
        boolean hasSim = sim != SubscriptionManager.INVALID_SUBSCRIPTION_ID;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SmsManager manager = context.getSystemService(SmsManager.class);
            return hasSim ? manager.createForSubscriptionId(sim) : manager;
        }
        return hasSim ? SmsManager.getSmsManagerForSubscriptionId(sim) : SmsManager.getDefault();
    }

    private PendingIntent report(String action, int token) {
        Intent intent = new Intent(action).setPackage(context.getPackageName()).putExtra(EXTRA_TOKEN, token);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        // The delivery report itself is added by Android, so that one intent must be mutable.
        if (action.equals(sentAction)) flags |= PendingIntent.FLAG_IMMUTABLE;
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_MUTABLE;
        return PendingIntent.getBroadcast(context, ++lastRequestCode, intent, flags);
    }

    /** The network also reports messages it gave up on; status values below 0x20 mean received. */
    private static boolean isDelivered(Intent intent) {
        byte[] pdu = intent.getByteArrayExtra("pdu");
        if (pdu == null) return false;
        SmsMessage report = SmsMessage.createFromPdu(pdu, intent.getStringExtra("format"));
        return report != null && report.getStatus() < 0x20;
    }
}
