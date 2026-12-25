package com.example.safetyapp.voice;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.util.Log;

import java.io.Closeable;

/** Lets the user try Voice SOS out. Until this is closed, a call for help is only shown and starts no SOS. */
public final class VoiceTrial implements ServiceConnection, Closeable {

    public interface Listener {
        void onState(VoiceState state);

        /** @param isAlarm whether it was the second call in a short time, which would start an SOS */
        void onCall(boolean isAlarm);
    }

    private static final String TAG = "VoiceTrial";

    private final Context context;
    private final Listener listener;
    private final Messenger news = new Messenger(new Handler(Looper.getMainLooper(), this::onNews));
    private boolean isOver;

    public VoiceTrial(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        // Does not start the service, but connects as soon as it runs.
        context.bindService(new Intent(context, VoiceService.class).setAction(VoiceService.ACTION_TRIAL), this, 0);
    }

    @Override
    public void close() {
        isOver = true;
        context.unbindService(this);
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
        Message hello = Message.obtain();
        hello.replyTo = news;
        try {
            new Messenger(service).send(hello);
        } catch (RemoteException e) {
            Log.w(TAG, "The service has just stopped", e);
        }
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        if (!isOver) listener.onState(VoiceState.STARTING); // Android starts it again.
    }

    private boolean onNews(Message message) {
        if (isOver) return true;
        if (message.what == VoiceService.NEWS_STATE) {
            VoiceState state = VoiceState.values()[message.arg1];
            isOver = state == VoiceState.BROKEN; // The service ends itself.
            listener.onState(state);
        } else {
            listener.onCall(message.arg1 == 1);
        }
        return true;
    }
}
