package com.example.safetyapp.voice;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SherpaEarTest {

    private static final int STEP_MS = 1_280; // 32 units

    @Test
    public void findsTheEndOfACall() {
        assertEquals(1_040, SherpaEar.endOfCall(1, STEP_MS, 1f));
        assertEquals(2 * STEP_MS + 440, SherpaEar.endOfCall(3, STEP_MS, 2.96f));
    }

    @Test
    public void theEngineMayHaveStartedToCountAgain() {
        assertEquals(2 * STEP_MS + 440, SherpaEar.endOfCall(3, STEP_MS, 0.4f));
        assertEquals(2 * STEP_MS + 440, SherpaEar.endOfCall(3, STEP_MS, 1.68f));
    }

    @Test
    public void aCallAtTheEndOfAStepIsReportedInTheNextStep() {
        assertEquals(STEP_MS, SherpaEar.endOfCall(2, STEP_MS, 1.24f));
        assertEquals(STEP_MS - 40, SherpaEar.endOfCall(2, STEP_MS, 1.2f));
        assertEquals(STEP_MS - 80, SherpaEar.endOfCall(1, STEP_MS, 1.16f));
    }
}
