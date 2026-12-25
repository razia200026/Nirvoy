package com.example.safetyapp.voice;

/** Closes while it is quiet, so that the ear can rest. That is most of the day, and saves most of the battery. */
final class SoundGate {

    /**
     * Average loudness from which on it is worth listening. Android asks phones to deliver 2500 at 90 dB,
     * so this is about 52 dB: more than a quiet room, and less than normal talk.
     */
    static final int LOUD = 30;
    /** Stays open for so long after the last sound. The ear needs up to three seconds to finish a call. */
    static final int HOLD_MS = 3_500;

    private long quietMs = HOLD_MS;

    /** @return whether these samples should be listened to */
    boolean isOpen(short[] samples) {
        double sum = 0;
        for (short sample : samples) sum += sample * sample;
        boolean isLoud = sum >= (double) LOUD * LOUD * samples.length;
        quietMs = isLoud ? 0 : Math.min(HOLD_MS, quietMs + samples.length / CallListener.SAMPLES_PER_MS);
        return quietMs < HOLD_MS;
    }
}
