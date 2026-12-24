package com.example.safetyapp;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.SpeechRecognizer;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.safetyapp.helper.EmergencyPhraseDetector;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosTrigger;

/** The experimental voice trigger: what it listens for, and whether it is listening now. */
public class AIVoiceActivity extends BaseActivity implements EmergencyPhraseDetector.PhraseDetectionListener {

    private TextView status;
    private EmergencyPhraseDetector detector;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupLayout(R.layout.activity_aivoice, getString(R.string.voice_experimental), true, R.id.nav_home, false);
        status = findViewById(R.id.tv_status);
        ((TextView) findViewById(R.id.tv_phrases_english)).setText(EmergencyPhraseDetector.phrases(false));
        ((TextView) findViewById(R.id.tv_phrases_bangla)).setText(EmergencyPhraseDetector.phrases(true));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isOn()) {
            status.setText(R.string.voice_off);
        } else if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            status.setText(R.string.voice_no_microphone);
        } else if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.setText(R.string.voice_not_available);
        } else {
            // Only one of the two can use the microphone. This one shows what it hears.
            stopService(new Intent(this, VoiceDetectionService.class));
            detector = new EmergencyPhraseDetector(this, this);
            detector.startListening();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (detector != null) {
            detector.stopListening();
            detector.destroy();
            detector = null;
        }
        if (isOn()) VoiceDetectionService.start(this);
    }

    private boolean isOn() {
        return getSharedPreferences(SosService.SETTINGS, MODE_PRIVATE).getBoolean("voice_detection", false);
    }

    @Override
    public void onEmergencyPhraseDetected(String phrase, float confidence) {
        SosService.trigger(this, SosTrigger.VOICE);
    }

    @Override
    public void onListeningStatusChanged(boolean isListening) {
        status.setText(isListening ? R.string.voice_listening : R.string.voice_restarting);
    }
}
