package com.example.safetyapp.voice;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.safetyapp.R;

import java.io.IOException;

/** A voice file on its way to the phone. Goes on when the user leaves the screen. */
public final class VoiceLoad {

    private static final String TAG = "VoiceLoad";
    private static final MutableLiveData<VoiceLoad> CURRENT = new MutableLiveData<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Thread worker;

    private final CallLanguage language;
    public final int percent;
    /** What went wrong, as a text for the user. Zero while loading. */
    public final int problem;

    private VoiceLoad(CallLanguage language, int percent, int problem) {
        this.language = language;
        this.percent = percent;
        this.problem = problem;
    }

    /** Null when nothing is being loaded, or when the file has arrived. */
    public static LiveData<VoiceLoad> current() {
        return CURRENT;
    }

    static void start(Context context, CallLanguage language) {
        VoiceLoad now = CURRENT.getValue();
        if (now != null && now.language == language && now.problem == 0) return;
        cancel();
        Context app = context.getApplicationContext();
        CURRENT.setValue(new VoiceLoad(language, 0, 0));
        worker = new Thread(() -> run(app, language), TAG);
        worker.start();
    }

    /** What has already arrived is kept for the next attempt. */
    static void cancel() {
        if (worker != null) worker.interrupt();
        worker = null;
        if (CURRENT.getValue() != null) CURRENT.setValue(null);
    }

    private static void run(Context app, CallLanguage language) {
        Thread me = Thread.currentThread();
        int[] shown = {0};
        VoiceLoad result = null;
        try {
            VoiceFiles.load(app, language, percent -> {
                if (percent == shown[0]) return;
                shown[0] = percent;
                tell(me, () -> CURRENT.setValue(new VoiceLoad(language, percent, 0)));
            });
        } catch (IOException e) {
            Log.w(TAG, "No voice file", e);
            result = new VoiceLoad(language, shown[0], e instanceof VoiceFiles.NoSpaceException
                    ? R.string.voice_no_space : R.string.voice_no_internet);
        }
        @Nullable VoiceLoad end = result;
        tell(me, () -> {
            worker = null;
            CURRENT.setValue(end);
            // The screen turns the service on. Without a screen, only the user can do that.
            if (!CURRENT.hasActiveObservers()) VoiceSos.askToOpen(app);
        });
    }

    /** Not for a thread that has been cancelled in the meantime. */
    private static void tell(Thread thread, Runnable news) {
        MAIN.post(() -> {
            if (thread == worker) news.run();
        });
    }
}
