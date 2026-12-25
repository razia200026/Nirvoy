package com.example.safetyapp.voice;

import android.content.Context;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.AppLanguage;

/** A language to call for help in. The phone listens for one of them, with a voice file made for it. */
public enum CallLanguage {

    BANGLA(R.string.language_bangla, R.string.voice_call_bangla, R.string.voice_more_bangla, "voice/calls-bn.txt",
            640, "nirvoy-voice-bn-1", 22_729_082, "dd918fe1fd58a1a0f0f5316db4576fc1f70a631eaf2e281f7f20e34d57f19d58"),
    ENGLISH(R.string.language_english, R.string.voice_call_english, R.string.voice_more_english, "voice/calls-en.txt",
            1_280, "nirvoy-voice-en-1", 54_860_559, "1e6c4a31aca47cbf3127a9858bd0e243355f6848491d9d557e4968ce2b6ec217");

    public final int title;
    /** The call that is understood best. */
    public final int call;
    /** Other calls that are understood. */
    public final int more;
    /** All of them for the engine, in the assets. */
    final String calls;

    /** How much sound the engine works through at once. The voice file decides that. */
    final int stepMs;
    final String file;
    final long bytes;
    final String sha256;

    CallLanguage(int title, int call, int more, String calls, int stepMs, String file, long bytes, String sha256) {
        this.title = title;
        this.call = call;
        this.more = more;
        this.calls = calls;
        this.stepMs = stepMs;
        this.file = file;
        this.bytes = bytes;
        this.sha256 = sha256;
    }

    public int megabytes() {
        return Math.round(bytes / 1e6f);
    }

    static CallLanguage ofApp(Context context) {
        return AppLanguage.of(context).getLanguage().equals("bn") ? BANGLA : ENGLISH;
    }
}
