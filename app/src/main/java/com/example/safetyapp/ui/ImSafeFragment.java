package com.example.safetyapp.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.safetyapp.R;
import com.example.safetyapp.sos.SosStore;

/** Lets the contacts know that everything is fine. */
public class ImSafeFragment extends SmsFragment {

    public ImSafeFragment() {
        super(R.layout.fragment_im_safe);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        EditText message = view.findViewById(R.id.et_safe_message);
        if (savedInstanceState == null) message.setText(R.string.im_safe_message);
        view.findViewById(R.id.btn_safe_sms).setOnClickListener(v ->
                sendSms(SosStore.get(requireContext()).contacts(), textOf(message), null));
        view.findViewById(R.id.btn_safe_whatsapp).setOnClickListener(v ->
                shareOnWhatsApp(requireContext(), textOf(message)));
    }

    private String textOf(EditText message) {
        String text = message.getText().toString().trim();
        return text.isEmpty() ? getString(R.string.im_safe_message) : text;
    }
}
