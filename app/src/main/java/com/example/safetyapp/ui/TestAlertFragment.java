package com.example.safetyapp.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.safetyapp.R;
import com.example.safetyapp.sos.SosStore;

/** The last step of the set-up: a test message to everyone. */
public class TestAlertFragment extends SmsFragment {

    public TestAlertFragment() {
        super(R.layout.fragment_test_alert);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        SosStore store = SosStore.get(requireContext());
        Button send = view.findViewById(R.id.btn_send_test);
        store.profileLive().observe(getViewLifecycleOwner(), profile -> {
            int count = profile.contacts.size();
            send.setEnabled(count > 0);
            send.setText(count == 0 ? getString(R.string.message_no_contacts)
                    : getResources().getQuantityString(R.plurals.test_send, count, count));
        });
        send.setOnClickListener(v -> sendSms(store.contacts(), getString(R.string.sms_test),
                contact -> store.setTestedAt(contact.getPhone(), System.currentTimeMillis())));
    }
}
