package com.example.safetyapp.voice;

import java.io.Closeable;
import java.util.List;

/** Finds calls for help in sound. */
interface Ear extends Closeable {

    /**
     * @param samples 16 000 per second, each from -1 to 1, right after those of the last time
     * @return how many ms before the end of this sound calls for help ended, mostly none. The times are not exact,
     * and the same call can come more than once.
     */
    List<Integer> hear(float[] samples);

    /** What comes next has nothing to do with what was heard before. */
    void forget();

    /** Whether it needs more time for the sound than the sound lasts. */
    boolean isTooSlow();

    @Override
    void close();
}
