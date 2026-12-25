package com.example.safetyapp.voice;

import com.example.safetyapp.R;

/** What the voice service is doing. */
public enum VoiceState {
    STARTING(R.string.voice_starting, 0),
    LISTENING(R.string.voice_listening, R.string.voice_try),
    /** There is no sound: a phone call or another app has the microphone, or it is switched off. */
    DEAF(R.string.voice_deaf, R.string.voice_deaf_why),
    /** The phone needs longer to listen than the sound lasts. */
    TOO_SLOW(R.string.voice_slow, R.string.voice_slow_why),
    /** The voice file or the engine does not work. */
    BROKEN(R.string.voice_broken, R.string.voice_broken_why);

    public final int title;
    /** Zero if there is nothing to add. */
    public final int detail;

    VoiceState(int title, int detail) {
        this.title = title;
        this.detail = detail;
    }
}
