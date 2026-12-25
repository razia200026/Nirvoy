package com.example.safetyapp.voice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import java.util.Random;

public class CallFinderTest {

    private static final int NOISE = 200;
    private static final int CALL = 1_000;

    private final CallFinder finder = new CallFinder();
    private final Random random = new Random(1);

    @Test
    public void tellsWhenTheCallWas() {
        play(NOISE, 1_000);
        play(CALL, 400);
        play(NOISE, 600);
        assertEquals(1_200, finder.find(600), 200);
    }

    @Test
    public void theEndOfTheCallDoesNotHaveToBeExact() {
        play(NOISE, 1_000);
        play(CALL, 400);
        play(NOISE, 1_000);
        assertEquals(1_200, finder.find(400), 200);
        assertEquals(CallFinder.NONE, finder.find(1_000)); // The same call, seen from somewhere else.
        assertEquals(CallFinder.NONE, finder.find(1_200));
    }

    @Test
    public void aSecondCallIsALoudMomentOfItsOwn() {
        play(NOISE, 1_000);
        play(CALL, 400);
        play(NOISE, 800);
        assertEquals(1_200, finder.find(800), 200);
        play(CALL, 400);
        play(NOISE, 400);
        assertEquals(2_400, finder.find(400), 200);
    }

    @Test
    public void twoQuickCallsAreTwoEvenIfTheFirstIsLouder() {
        play(NOISE, 1_000);
        play(2 * CALL, 400);
        play(NOISE, 200);
        play(CALL, 400);
        play(NOISE, 400);
        assertEquals(1_200, finder.find(1_000), 200);
        assertEquals(1_800, finder.find(400), 200);
    }

    @Test
    public void oneLongCallIsOne() {
        play(NOISE, 1_000);
        play(CALL, 1_200);
        play(NOISE, 600);
        assertNotEquals(CallFinder.NONE, finder.find(1_000));
        assertEquals(CallFinder.NONE, finder.find(400));
    }

    @Test
    public void anEarlierCallCanBeFoundLater() {
        play(NOISE, 1_000);
        play(CALL, 400);
        play(NOISE, 800);
        play(CALL, 400);
        play(NOISE, 400);
        assertEquals(2_400, finder.find(400), 200);
        assertEquals(1_200, finder.find(1_600), 200);
    }

    @Test
    public void inTheNoiseAfterACallThereIsNoOther() {
        play(NOISE, 1_000);
        play(CALL, 400);
        play(NOISE, 1_200);
        assertNotEquals(CallFinder.NONE, finder.find(1_200));
        for (int i = 0; i < 100; i++) {
            play(NOISE, 200);
            assertEquals(CallFinder.NONE, finder.find(200));
        }
    }

    @Test
    public void noiseThatBeginsAndEndsIsNoCall() {
        play(5, 5_000);
        play(NOISE, 1_000);
        play(CALL, 400);
        play(NOISE, 1_600);
        assertNotEquals(CallFinder.NONE, finder.find(1_600));
        assertEquals(CallFinder.NONE, finder.find(400));
        play(5, 1_000);
        assertEquals(CallFinder.NONE, finder.find(1_000));
        assertEquals(CallFinder.NONE, finder.find(200));
    }

    @Test
    public void aCallThatIsReportedBeforeItBeginsCountsOnce() {
        play(5, 5_000);
        play(NOISE, 1_000);
        play(CALL, 400);
        play(NOISE, 400);
        assertEquals(CallFinder.NONE, finder.find(1_000));
        assertEquals(6_200, finder.find(400), 200);
    }

    @Test
    public void inSilenceThereIsNoCall() {
        play(0, 1_000);
        play(5, 2_000);
        assertEquals(CallFinder.NONE, finder.find(200));
    }

    private void play(int level, int ms) {
        short[] samples = new short[CallListener.CHUNK_MS * CallListener.SAMPLES_PER_MS];
        for (int played = 0; played < ms; played += CallListener.CHUNK_MS) {
            for (int i = 0; i < samples.length; i++) samples[i] = (short) (level * random.nextGaussian());
            finder.add(samples);
        }
    }
}
