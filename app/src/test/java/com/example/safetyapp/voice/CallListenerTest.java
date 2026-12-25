package com.example.safetyapp.voice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.BooleanSupplier;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class)
public class CallListenerTest implements CallListener.Listener {

    private static final int QUIET = 2;
    private static final int LOUD = 1_000;
    private static final int CALL = 5_000;
    /** After this sound, the fake ear reports a call. Like the real one, it is late, and can be wrong. */
    private static final int REPORT = LOUD + 1;
    private static final int LATE_MS = 2 * CallListener.CHUNK_MS;

    private final BlockingQueue<Integer> sounds = new LinkedBlockingQueue<>();
    private final List<Integer> heard = Collections.synchronizedList(new ArrayList<>());
    private final List<String> events = Collections.synchronizedList(new ArrayList<>());
    private final List<Object> news = new ArrayList<>();
    private int microphoneFailures;
    private RuntimeException engineFailure;
    private volatile boolean isTooSlow;
    private CallListener listener;

    @After
    public void close() {
        if (listener != null) listener.close();
    }

    @Test
    public void reportsCallsWithTheirTimeInTheSound() {
        play(QUIET, LOUD, CALL, LOUD, REPORT, LOUD, LOUD, CALL, LOUD, REPORT);
        start();
        waitFor(() -> news.size() == 4);
        assertEquals(Arrays.asList(VoiceState.STARTING, VoiceState.LISTENING), news.subList(0, 2));
        assertEquals(500, (long) news.get(2), 100);
        assertEquals(1_500, (long) news.get(3), 100);
    }

    @Test
    public void aCallThatIsHeardAgainInTheNoiseCountsOnce() {
        play(LOUD, CALL, LOUD, REPORT, REPORT, LOUD, LOUD, LOUD, LOUD, REPORT, CALL, LOUD, REPORT);
        start();
        waitFor(() -> news.size() == 4);
        assertEquals(300, (long) news.get(2), 100);
        assertEquals(2_100, (long) news.get(3), 100);
    }

    @Test
    public void theEngineRestsWhileItIsQuietButGetsTheBeginningOfTheSound() {
        play(QUIET, QUIET, QUIET, QUIET, QUIET, QUIET, QUIET + 1, QUIET + 2, LOUD);
        start();
        waitFor(() -> heard.contains(LOUD));
        assertEquals(Arrays.asList(QUIET + 1, QUIET + 2, LOUD), heard);
    }

    @Test
    public void saysWhenThePhoneIsTooSlow() {
        play(QUIET);
        start();
        waitFor(() -> news.contains(VoiceState.LISTENING));
        isTooSlow = true;
        play(QUIET);
        waitFor(() -> news.size() == 3);
        assertEquals(VoiceState.TOO_SLOW, news.get(2));
    }

    @Test
    public void onlySilenceMeansThatSomebodyElseHasTheMicrophone() {
        int[] silence = new int[CallListener.DEAF_AFTER_MS / CallListener.CHUNK_MS];
        play(QUIET);
        play(silence);
        start();
        waitFor(() -> news.contains(VoiceState.DEAF));
        play(QUIET);
        waitFor(() -> news.size() == 4);
        assertEquals(Arrays.asList(VoiceState.STARTING, VoiceState.LISTENING, VoiceState.DEAF, VoiceState.LISTENING), news);
    }

    @Test
    public void triesAgainWhenTheMicrophoneIsTaken() {
        microphoneFailures = 1;
        play(QUIET);
        start();
        waitFor(() -> news.contains(VoiceState.LISTENING));
        assertEquals(Arrays.asList(VoiceState.STARTING, VoiceState.DEAF, VoiceState.LISTENING), news);
    }

    @Test
    public void saysWhenTheEngineDoesNotWork() {
        engineFailure = new IllegalArgumentException("Bad voice file");
        start();
        waitFor(() -> news.contains(VoiceState.BROKEN));
        assertTrue(events.isEmpty()); // The microphone has never been used.
    }

    @Test
    public void givesEverythingBackWhenClosed() {
        play(QUIET);
        start();
        waitFor(() -> news.contains(VoiceState.LISTENING));
        listener.close();
        news.clear();
        play(CALL, LOUD, REPORT);
        waitFor(() -> events.contains("ear closed"));
        assertEquals(Arrays.asList("microphone open", "microphone closed", "ear closed"), events);
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(news.isEmpty());
    }

    // --- A microphone that plays what the test wants, and an ear that knows one call ---

    private void start() {
        listener = new CallListener(() -> {
            if (engineFailure != null) throw engineFailure;
            return new FakeEar();
        }, () -> {
            if (microphoneFailures-- > 0) throw new IOException("Taken");
            return new FakeMicrophone();
        }, this);
    }

    private void play(int... levels) {
        for (int level : levels) sounds.add(level);
    }

    private final class FakeMicrophone implements Microphone {
        FakeMicrophone() {
            events.add("microphone open");
        }

        @Override
        public void read(short[] samples) throws IOException {
            try {
                Arrays.fill(samples, sounds.take().shortValue());
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
        }

        @Override
        public void close() {
            events.add("microphone closed");
        }
    }

    private final class FakeEar implements Ear {
        @Override
        public List<Integer> hear(float[] samples) {
            int level = Math.round(samples[0] * 32768);
            heard.add(level);
            return level == REPORT ? Collections.singletonList(LATE_MS) : Collections.emptyList();
        }

        @Override
        public void forget() {
        }

        @Override
        public boolean isTooSlow() {
            return isTooSlow;
        }

        @Override
        public void close() {
            events.add("ear closed");
        }
    }

    @Override
    public void onState(VoiceState state) {
        news.add(state);
    }

    @Override
    public void onCall(long soundMs) {
        news.add(soundMs);
    }

    private static void waitFor(BooleanSupplier condition) {
        for (long end = System.nanoTime() + 10_000_000_000L; !condition.getAsBoolean(); ) {
            if (System.nanoTime() > end) throw new AssertionError("Nothing happened");
            shadowOf(Looper.getMainLooper()).idle();
            Thread.yield();
        }
    }
}
