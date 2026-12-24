package com.example.safetyapp.ui;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.SpeechRecognizer;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.VoiceDetectionService;
import com.example.safetyapp.helper.EmergencyPhraseDetector;
import com.example.safetyapp.sos.SosService;
import com.example.safetyapp.sos.SosTrigger;

/** The experimental voice trigger: what it listens for, and whether it is listening now. */
public class VoiceFragment extends Fragment implements EmergencyPhraseDetector.PhraseDetectionListener {

    private TextView status;
    private EmergencyPhraseDetector detector;

    public VoiceFragment() {
        super(R.layout.fragment_voice);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        status = view.findViewById(R.id.tv_voice_status);
        ((TextView) view.findViewById(R.id.tv_phrases_english)).setText(EmergencyPhraseDetector.phrases(false));
        ((TextView) view.findViewById(R.id.tv_phrases_bangla)).setText(EmergencyPhraseDetector.phrases(true));
    }

    @Override
    public void onResume() {
        super.onResume();
        Context context = requireContext();
        if (!VoiceDetectionService.isOn(context)) {
            status.setText(R.string.voice_off);
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            status.setText(R.string.voice_no_microphone);
        } else if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            status.setText(R.string.voice_not_available);
        } else {
            // Only one of the two can use the microphone. This one shows what it is doing.
            context.stopService(new Intent(context, VoiceDetectionService.class));
            detector = new EmergencyPhraseDetector(context, this);
            detector.startListening();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (detector != null) {
            detector.stopListening();
            detector.destroy();
            detector = null;
        }
        VoiceDetectionService.startIfOn(requireContext());
    }

    @Override
    public void onEmergencyPhraseDetected(String phrase, float confidence) {
        SosService.trigger(requireContext(), SosTrigger.VOICE);
    }

    @Override
    public void onListeningStatusChanged(boolean isListening) {
        status.setText(isListening ? R.string.voice_listening : R.string.voice_restarting);
    }
}
