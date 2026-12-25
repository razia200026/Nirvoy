package com.example.safetyapp.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Tells which calls are new. The ear can report the same call several times, too early, or in mere noise, when
 * there was a real one before. But each call has an end and a peak of its own: a loud moment, with quieter ones
 * after it, and between it and the other calls.
 */
final class CallFinder {

    static final int NONE = -1;
    private static final int PART_MS = 50;
    private static final int PARTS = 10_000 / PART_MS;
    /** Nobody calls faster than this. */
    private static final int ENDS_APART_MS = 450;
    private static final int PEAKS_APART_MS = 200;
    /** The ear is not exact. The peak is at most so long before the end that it tells... */
    private static final int BEFORE_MS = 800;
    /** ...or so long after it. */
    private static final int AFTER_MS = 100;
    /** How much more power a peak has than the quietest moment next to it. */
    private static final double TIMES_LOUDER = 2;

    /** All times are in ms since the beginning of the sound. */
    private static final class Call {
        final long peakMs;
        final long endMs;

        Call(long peakMs, long endMs) {
            this.peakMs = peakMs;
            this.endMs = endMs;
        }
    }

    /** The power of the last parts of the sound, the newest one last. */
    private final double[] parts = new double[PARTS];
    private final List<Call> calls = new ArrayList<>();
    private long nowMs;

    void add(short[] samples) {
        int size = PART_MS * CallListener.SAMPLES_PER_MS;
        int added = samples.length / size;
        System.arraycopy(parts, added, parts, 0, PARTS - added);
        for (int part = 0; part < added; part++) {
            double sum = 0;
            for (int i = part * size; i < (part + 1) * size; i++) sum += samples[i] * samples[i];
            parts[PARTS - added + part] = sum / size;
        }
        nowMs += added * PART_MS;
    }

    /**
     * @param agoMs how long ago a call ended, as far as the ear knows
     * @return when it was loudest, in ms since the beginning of the sound, or {@link #NONE} if it is not a new call
     */
    long find(int agoMs) {
        long firstMs = Math.max(0, nowMs - PARTS * PART_MS);
        calls.removeIf(call -> call.peakMs < firstMs);

        long endMs = nowMs - agoMs;
        long from = Math.max(firstMs, endMs - BEFORE_MS);
        long to = Math.min(nowMs, endMs + AFTER_MS);
        for (Call call : calls) {
            if (Math.abs(endMs - call.endMs) < ENDS_APART_MS) return NONE;
            if (endMs > call.endMs) from = Math.max(from, Math.max(call.endMs, call.peakMs + PEAKS_APART_MS));
            else to = Math.min(to, call.peakMs - PEAKS_APART_MS);
        }
        if (part(from) >= part(to)) return NONE;

        int peak = part(from);
        for (int i = peak; i < part(to); i++) if (power(i) > power(peak)) peak = i;
        if (power(peak) < SoundGate.LOUD * SoundGate.LOUD || !isQuieterBetween(peak, PARTS - 1)) return NONE;
        for (Call call : calls) if (!isQuieterBetween(peak, part(call.peakMs))) return NONE;

        Call call = new Call(nowMs - (PARTS - peak) * PART_MS + PART_MS / 2, endMs);
        calls.add(call);
        return call.peakMs;
    }

    private int part(long ms) {
        return PARTS + (int) Math.floorDiv(ms - nowMs, (long) PART_MS);
    }

    private boolean isQuieterBetween(int peak, int other) {
        for (int i = Math.min(peak, other); i <= Math.max(peak, other); i++) {
            if (power(peak) >= TIMES_LOUDER * power(i)) return true;
        }
        return false;
    }

    /** Of a part with its neighbours, because single parts vary a lot, in even noise too. */
    private double power(int part) {
        int from = Math.max(0, part - 1);
        int to = Math.min(PARTS - 1, part + 1);
        double sum = 0;
        for (int i = from; i <= to; i++) sum += parts[i];
        return sum / (to - from + 1);
    }
}
