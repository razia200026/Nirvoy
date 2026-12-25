package com.example.safetyapp.sos;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Android lets an app send 30 SMS a minute, and a long message counts as several. Beyond that, it asks the user
 * and holds the message back until there is an answer, which nobody may be able to give during an SOS.
 */
final class SmsLimit {

    static final int MAX = 30;
    /** A little longer than a minute, because Android starts to count later than this class. */
    static final long PERIOD_MS = 65_000;

    private static final class Sent {
        final long atMs;
        final int count;

        Sent(long atMs, int count) {
            this.atMs = atMs;
            this.count = count;
        }
    }

    private final Deque<Sent> recent = new ArrayDeque<>();

    void add(int count, long nowMs) {
        recent.add(new Sent(nowMs, count));
    }

    /** @return how long a message that counts as this many has to wait, 0 if it can go now */
    long waitFor(int count, long nowMs) {
        recent.removeIf(sent -> nowMs - sent.atMs >= PERIOD_MS);
        int room = MAX;
        for (Sent sent : recent) room -= sent.count;
        for (Sent sent : recent) {
            if (count <= room) break;
            room += sent.count;
            if (count <= room) return sent.atMs + PERIOD_MS - nowMs;
        }
        return 0; // It fits, or it never will.
    }
}
