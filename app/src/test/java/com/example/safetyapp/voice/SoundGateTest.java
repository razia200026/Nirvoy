package com.example.safetyapp.voice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class SoundGateTest {

    private final SoundGate gate = new SoundGate();

    @Test
    public void restsWhileItIsQuiet() {
        for (int i = 0; i < 100; i++) assertFalse(gate.isOpen(sound(SoundGate.LOUD - 1)));
    }

    @Test
    public void opensForSoundAndStaysOpenForAWhile() {
        assertTrue(gate.isOpen(sound(SoundGate.LOUD)));
        int open = 0;
        while (gate.isOpen(sound(3))) open += CallListener.CHUNK_MS;
        assertEquals(SoundGate.HOLD_MS, open, CallListener.CHUNK_MS);
        assertTrue(gate.isOpen(sound(Short.MIN_VALUE)));
    }

    private static short[] sound(int level) {
        short[] samples = new short[CallListener.CHUNK_MS * CallListener.SAMPLES_PER_MS];
        Arrays.fill(samples, (short) level);
        return samples;
    }
}
