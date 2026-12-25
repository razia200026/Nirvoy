package com.example.safetyapp.voice;

/** One "help me" can be part of normal talk. Two close together start an SOS. */
final class CallRule {

    static final long WINDOW_MS = 8_000;
    /** Gives the user time to cancel, for example when the calls came from a film. */
    static final long PAUSE_MS = 15_000;
    private static final long NEVER = -WINDOW_MS - 1;

    private long lastCall = NEVER;
    private long pauseEnd;

    /**
     * @param call when it was. The ear can find an earlier call later.
     * @return whether it is the second one, so that it is time for an SOS
     */
    boolean isAlarm(long call) {
        if (isPaused(call)) return false;
        boolean isAlarm = Math.abs(call - lastCall) <= WINDOW_MS;
        lastCall = Math.max(lastCall, call);
        if (isAlarm) pauseEnd = lastCall + PAUSE_MS;
        return isAlarm;
    }

    /** Whether this call does not count, because it belongs to the last alarm. */
    boolean isPaused(long call) {
        return call < pauseEnd;
    }

    /** A new attempt can follow at once, but without the calls until now. */
    void startAgain() {
        pauseEnd = lastCall + 1;
        lastCall = NEVER;
    }
}
