package com.example.safetyapp.voice;

import java.io.Closeable;
import java.io.IOException;

/** Sound with 16 000 samples per second. */
interface Microphone extends Closeable {

    /** Waits until the array is full. */
    void read(short[] samples) throws IOException;

    @Override
    void close();
}
