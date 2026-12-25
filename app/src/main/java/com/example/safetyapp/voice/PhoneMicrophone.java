package com.example.safetyapp.voice;

import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.io.IOException;

final class PhoneMicrophone implements Microphone {

    private static final int RATE = 1000 * CallListener.SAMPLES_PER_MS;
    /** Two bytes per sample, for eight seconds: nothing is lost while the ear is busy. */
    private static final int BUFFER_BYTES = 2 * RATE * 8;

    private final AudioRecord record;

    /** Needs the microphone permission. While the app is in the background, it also needs a running service. */
    @SuppressLint("MissingPermission")
    PhoneMicrophone() throws IOException {
        try {
            // The source for speech recognition: no filters, and a loudness that is the same on all phones.
            record = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, BUFFER_BYTES);
        } catch (IllegalArgumentException | SecurityException e) {
            throw new IOException("The microphone cannot be used", e);
        }
        if (record.getState() == AudioRecord.STATE_INITIALIZED) record.startRecording();
        if (record.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
            record.release();
            throw new IOException("The microphone does not start");
        }
    }

    @Override
    public void read(short[] samples) throws IOException {
        for (int done = 0; done < samples.length; ) {
            int count = record.read(samples, done, samples.length - done);
            if (count <= 0) throw new IOException("The microphone has stopped: " + count);
            done += count;
        }
    }

    @Override
    public void close() {
        record.release();
    }
}
