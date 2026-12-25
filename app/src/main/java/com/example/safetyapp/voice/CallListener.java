package com.example.safetyapp.voice;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.VisibleForTesting;

import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Queue;

/**
 * Listens for calls for help until it is closed. The sound never leaves this class: it is neither
 * stored nor sent. Runs in a thread of its own and reports on the main thread.
 */
final class CallListener implements Closeable {

    interface Listener {
        void onState(VoiceState state);

        /** @param soundMs when it was, in the sound. The ear is behind the clock, and can find an earlier call later. */
        void onCall(long soundMs);
    }

    /** Opens the ear or the microphone. */
    interface Source<T> {
        T open() throws IOException;
    }

    static final int SAMPLES_PER_MS = 16;
    static final int CHUNK_MS = 200;
    static final int DEAF_AFTER_MS = 3_000;
    /**
     * The beginning of a word can be too quiet for the gate, so the sound just before it is kept. Not more: the
     * engine reports one call per step, and this way the first call and the second one are in different steps.
     */
    private static final int EARLIER_CHUNKS = 2;
    private static final int RETRY_MS = 2_000;

    private static final String TAG = "CallListener";

    private final Source<Ear> ears;
    private final Source<Microphone> microphones;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SoundGate gate = new SoundGate();
    private final CallFinder finder = new CallFinder();
    private final Thread thread = new Thread(this::run, TAG);
    private volatile boolean isClosed;
    private VoiceState told;

    CallListener(Context context, CallLanguage language, Listener listener) {
        this(() -> new SherpaEar(VoiceFiles.folder(context, language), VoiceFiles.calls(context, language),
                language.stepMs), PhoneMicrophone::new, listener);
    }

    @VisibleForTesting
    CallListener(Source<Ear> ears, Source<Microphone> microphones, Listener listener) {
        this.ears = ears;
        this.microphones = microphones;
        this.listener = listener;
        thread.start();
    }

    /** Nothing is reported after this. */
    @Override
    public void close() {
        isClosed = true;
        thread.interrupt();
    }

    private void run() {
        tell(VoiceState.STARTING);
        try (Ear ear = ears.open()) {
            while (!isClosed) {
                try (Microphone microphone = microphones.open()) {
                    listen(ear, microphone);
                } catch (IOException e) {
                    Log.w(TAG, "No sound", e);
                    tell(VoiceState.DEAF);
                    Thread.sleep(RETRY_MS);
                }
            }
        } catch (InterruptedException e) {
            Log.i(TAG, "Closed");
        } catch (IOException | RuntimeException | LinkageError e) { // LinkageError: not built for this processor.
            Log.e(TAG, "Cannot listen", e);
            tell(VoiceState.BROKEN);
        }
    }

    private void listen(Ear ear, Microphone microphone) throws IOException {
        short[] samples = new short[CHUNK_MS * SAMPLES_PER_MS];
        Queue<float[]> earlier = new ArrayDeque<>();
        boolean wasOpen = false;
        int silentMs = 0;
        while (!isClosed) {
            microphone.read(samples);
            finder.add(samples);
            silentMs = isSilent(samples) ? Math.min(DEAF_AFTER_MS, silentMs + CHUNK_MS) : 0;

            boolean isOpen = gate.isOpen(samples);
            if (isOpen && !wasOpen) ear.forget();
            earlier.add(toFloats(samples));
            while (isOpen && !earlier.isEmpty()) hear(ear, earlier.remove());
            if (earlier.size() > EARLIER_CHUNKS) earlier.remove();
            wasOpen = isOpen;

            tell(silentMs == DEAF_AFTER_MS ? VoiceState.DEAF : ear.isTooSlow() ? VoiceState.TOO_SLOW : VoiceState.LISTENING);
        }
    }

    private void hear(Ear ear, float[] sound) {
        for (int agoMs : ear.hear(sound)) {
            long callMs = finder.find(agoMs);
            if (callMs != CallFinder.NONE) report(() -> listener.onCall(callMs));
        }
    }

    private void tell(VoiceState state) {
        if (state == told) return;
        told = state;
        Log.i(TAG, "State: " + state);
        report(() -> listener.onState(state));
    }

    private void report(Runnable news) {
        main.post(() -> {
            if (!isClosed) news.run();
        });
    }

    /** A working microphone always has some noise. */
    private static boolean isSilent(short[] samples) {
        for (short sample : samples) if (sample != 0) return false;
        return true;
    }

    private static float[] toFloats(short[] samples) {
        float[] floats = new float[samples.length];
        for (int i = 0; i < samples.length; i++) floats[i] = samples[i] / 32768f;
        return floats;
    }
}
