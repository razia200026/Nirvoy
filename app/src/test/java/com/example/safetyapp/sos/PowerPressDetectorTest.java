package com.example.safetyapp.sos;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PowerPressDetectorTest {

    private final PowerPressDetector detector = new PowerPressDetector();

    @Test
    public void quickPressesTrigger() {
        detector.setRequiredPresses(3);
        assertFalse(detector.onScreenToggled(10_000));
        assertFalse(detector.onScreenToggled(10_600));
        assertTrue(detector.onScreenToggled(11_200));
        assertFalse("starts again from zero", detector.onScreenToggled(11_800));
    }

    @Test
    public void normalUseDoesNotTrigger() {
        detector.setRequiredPresses(3);
        for (int i = 1; i < 50; i++) assertFalse(detector.onScreenToggled(i * 5_000L));
    }

    @Test
    public void loweringTheCountTakesEffectAtOnce() {
        detector.setRequiredPresses(5);
        for (int i = 0; i < 4; i++) assertFalse(detector.onScreenToggled(10_000 + i * 500));
        detector.setRequiredPresses(2);
        assertTrue(detector.onScreenToggled(12_000));
    }
}
