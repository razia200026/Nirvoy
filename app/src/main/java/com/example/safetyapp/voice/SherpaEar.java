package com.example.safetyapp.voice;

import android.util.Log;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.k2fsa.sherpa.onnx.KeywordSpotter;
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig;
import com.k2fsa.sherpa.onnx.KeywordSpotterResult;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Listens with sherpa-onnx, on the phone itself. A phone hears best with a voice file made for the language.
 *
 * <p>The engine works in steps of about a second. Whether it understands a call depends on where in its steps the
 * call is, and it reports only one call per step. So after a call, it takes a second look at the last seconds and
 * at the next ones, with its steps shifted by half a step. That is seldom, so it costs almost no battery.
 */
final class SherpaEar implements Ear {

    private static final String TAG = "SherpaEar";
    private static final int RATE = 1000 * CallListener.SAMPLES_PER_MS;
    /**
     * How much the engine prefers the calls to other words, and how sure it must be, unless the list of calls
     * says something else. Tested with many voices in noise and with 15 hours of normal talk, see README.
     */
    private static final float SCORE = 2f;
    private static final float THRESHOLD = 0.05f;
    /** The engine measures time in units of this length. */
    private static final int UNIT_MS = 40;

    private static final int WARM_UP_MS = 3_000;
    private static final int SPEED_CHECK_MS = 10_000;
    /** How far back the second look goes. */
    private static final int BACK_MS = 4_000;
    /** How long it goes on after a call. */
    private static final int AHEAD_MS = (int) CallRule.WINDOW_MS;

    private final KeywordSpotter spotter;
    private final int stepMs;
    private final float[] latest = new float[samples(BACK_MS)];
    private Look first;
    @Nullable private Look second;
    private int secondMs;

    private long workNs;
    private int checkedMs;
    private boolean isTooSlow;

    /**
     * @param folder with the voice file
     * @param calls  what to listen for, spelled in the syllables of the voice file
     * @param stepMs how much sound the engine works through at once with this voice file
     */
    SherpaEar(File folder, File calls, int stepMs) {
        this.stepMs = stepMs;
        OnlineTransducerModelConfig files = new OnlineTransducerModelConfig();
        files.setEncoder(new File(folder, "encoder.onnx").getPath());
        files.setDecoder(new File(folder, "decoder.onnx").getPath());
        files.setJoiner(new File(folder, "joiner.onnx").getPath());
        OnlineModelConfig model = new OnlineModelConfig();
        model.setTransducer(files);
        model.setTokens(new File(folder, "tokens.txt").getPath());
        KeywordSpotterConfig config = new KeywordSpotterConfig();
        config.setModelConfig(model);
        config.setKeywordsFile(calls.getPath());
        config.setKeywordsScore(SCORE);
        config.setKeywordsThreshold(THRESHOLD);
        config.setNumTrailingBlanks(1);
        spotter = new KeywordSpotter(null, config);
        first = new Look();
        // An engine that does not suit this phone should fail now, not during a call for help.
        first.hear(new float[samples(WARM_UP_MS)]);
        forget();
    }

    @Override
    public List<Integer> hear(float[] samples) {
        int added = Math.min(samples.length, latest.length);
        System.arraycopy(latest, added, latest, 0, latest.length - added);
        System.arraycopy(samples, samples.length - added, latest, latest.length - added, added);

        long start = System.nanoTime();
        List<Integer> calls = first.hear(samples);
        checkSpeed(ms(samples), System.nanoTime() - start);
        if (second != null) {
            calls.addAll(second.hear(samples));
            secondMs -= ms(samples);
        }
        if (!calls.isEmpty()) {
            if (second == null) calls.addAll(lookAgain());
            secondMs = AHEAD_MS;
        } else if (second != null && secondMs <= 0) {
            second.close();
            second = null;
        }
        return calls;
    }

    /** The second look does not count: the microphone keeps the sound until there is time for it again. */
    private void checkSpeed(int soundMs, long ns) {
        checkedMs += soundMs;
        workNs += ns;
        if (checkedMs < SPEED_CHECK_MS) return;
        isTooSlow = workNs / 1_000_000 > checkedMs;
        checkedMs = 0;
        workNs = 0;
    }

    /** Silence before the sound shifts the steps, so that they end in the middle of those of the first look. */
    private List<Integer> lookAgain() {
        long start = Math.max(0, first.heardMs - BACK_MS);
        int silence = samples((int) Math.floorMod(start - stepMs / 2, (long) stepMs));
        int sound = samples((int) (first.heardMs - start));
        float[] samples = new float[silence + sound];
        System.arraycopy(latest, latest.length - sound, samples, silence, sound);
        second = new Look();
        return second.hear(samples);
    }

    @Override
    public void forget() {
        first.close();
        first = new Look();
        if (second != null) second.close();
        second = null;
    }

    @Override
    public boolean isTooSlow() {
        return isTooSlow;
    }

    @Override
    public void close() {
        first.close();
        if (second != null) second.close();
        spotter.release();
    }

    private static int samples(int ms) {
        return ms * CallListener.SAMPLES_PER_MS;
    }

    private static int ms(float[] samples) {
        return samples.length / CallListener.SAMPLES_PER_MS;
    }

    /** The engine going through the sound once. */
    private final class Look {

        private final OnlineStream stream = spotter.createStream("");
        private long heardMs;
        private int steps;

        List<Integer> hear(float[] samples) {
            stream.acceptWaveform(samples, RATE);
            heardMs += ms(samples);
            List<Integer> calls = new ArrayList<>();
            while (spotter.isReady(stream)) {
                spotter.decode(stream);
                steps++;
                KeywordSpotterResult result = spotter.getResult(stream);
                if (result.getKeyword().isEmpty()) continue;
                Log.i(TAG, "Heard " + result.getKeyword());
                float[] times = result.getTimestamps();
                calls.add((int) Math.max(0, heardMs - endOfCall(steps, stepMs, times[times.length - 1])));
            }
            return calls;
        }

        void close() {
            stream.release();
        }
    }

    /**
     * The engine says when each syllable was, but after some silence it starts to count from 0 again. That happens
     * between two steps. A call is reported when at least two empty units have followed it, so its end is in the
     * last step, or in the last two units before it.
     *
     * @param steps    of this look until now
     * @param lastTime of the last syllable, in seconds
     * @return ms since the beginning of the look
     */
    @VisibleForTesting
    static long endOfCall(int steps, int stepMs, float lastTime) {
        int units = stepMs / UNIT_MS;
        int unit = Math.round(lastTime * 1000 / UNIT_MS) % units;
        int before = unit < units - 2 ? steps - 1 : steps - 2;
        return Math.max(0, (long) before * stepMs + (unit + 1) * UNIT_MS);
    }
}
