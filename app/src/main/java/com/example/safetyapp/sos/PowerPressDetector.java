package com.example.safetyapp.sos;

/** Counts quick presses of the power button. Each press turns the screen on or off. */
final class PowerPressDetector {

    private static final long MAX_GAP_MS = 1000;

    private int requiredPresses;
    private int presses;
    private long lastToggleMs;

    void setRequiredPresses(int count) {
        requiredPresses = count;
    }

    /** @return true when this toggle completes the pattern */
    boolean onScreenToggled(long nowMs) {
        presses = nowMs - lastToggleMs < MAX_GAP_MS ? presses + 1 : 1;
        lastToggleMs = nowMs;
        if (presses < requiredPresses) return false;
        presses = 0;
        return true;
    }
}
