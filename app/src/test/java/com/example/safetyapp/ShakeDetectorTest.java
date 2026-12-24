package com.example.safetyapp;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ShakeDetectorTest {

    private int triggers;
    private final ShakeDetector detector = new ShakeDetector(() -> triggers++);

    @Test
    public void triggersAfterTheConfiguredNumberOfShakes() {
        detector.setRequiredShakeCount(2);
        detector.onForce(3f, 10_000);
        assertEquals(0, triggers);
        detector.onForce(3f, 10_700);
        assertEquals(1, triggers);
    }

    @Test
    public void oneLongJoltCountsOnce() {
        detector.setRequiredShakeCount(2);
        for (int t = 0; t < 450; t += 50) detector.onForce(4f, 10_000 + t);
        assertEquals(0, triggers);
    }

    @Test
    public void shakesFarApartDoNotAddUp() {
        for (int i = 0; i < 20; i++) detector.onForce(4f, 10_000 + i * 5_000L);
        assertEquals(0, triggers);
    }

    @Test
    public void walkingDoesNotTrigger() {
        for (int i = 0; i < 1000; i++) detector.onForce(1.8f, 10_000 + i * 60L);
        assertEquals(0, triggers);
    }
}
