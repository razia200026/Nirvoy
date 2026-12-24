package com.example.safetyapp.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.Share;
import com.example.safetyapp.sos.SosStore;

/** Lets the contacts know that everything is fine. */
public class ImSafeFragment extends Fragment {

    public ImSafeFragment() {
        super(R.layout.fragment_im_safe);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        EditText message = view.findViewById(R.id.et_safe_message);
        if (savedInstanceState == null) message.setText(R.string.im_safe_message);
        view.findViewById(R.id.btn_safe_sms).setOnClickListener(v ->
                Share.bySms(requireContext(), SosStore.get(requireContext()).contacts(), textOf(message)));
        view.findViewById(R.id.btn_safe_other).setOnClickListener(v ->
                Share.withAnotherApp(requireContext(), textOf(message)));
    }

    private String textOf(EditText message) {
        String text = message.getText().toString().trim();
        return text.isEmpty() ? getString(R.string.im_safe_message) : text;
    }
}
