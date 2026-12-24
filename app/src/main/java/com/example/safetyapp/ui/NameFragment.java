package com.example.safetyapp.ui;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.OnboardingActivity;
import com.example.safetyapp.R;
import com.example.safetyapp.account.Account;
import com.example.safetyapp.account.UserProfile;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.sos.SosStore;
import com.google.android.material.textfield.TextInputLayout;

/** Asks a new user for the name that contacts see in an SOS. */
public class NameFragment extends Fragment implements OnboardingActivity.Step {

    private TextInputLayout name;
    private TextInputLayout mobile;

    public NameFragment() {
        super(R.layout.fragment_name);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        name = view.findViewById(R.id.field_name);
        mobile = view.findViewById(R.id.field_mobile);
        if (savedInstanceState != null) return; // Android puts back what was typed.
        SosStore store = SosStore.get(requireContext());
        name.getEditText().setText(store.userName());
        mobile.getEditText().setText(store.mobile());
    }

    @Override
    public boolean finishStep() {
        String typedName = name.getEditText().getText().toString().trim();
        String typedMobile = mobile.getEditText().getText().toString().trim();
        String number = typedMobile.isEmpty() ? "" : PhoneNumbers.normalize(requireContext(), typedMobile);
        name.setError(typedName.isEmpty() ? getString(R.string.signup_needs_name) : null);
        mobile.setError(number == null ? getString(R.string.contact_bad_number) : null);
        if (typedName.isEmpty() || number == null) return false;
        if (Account.current() != null) UserProfile.save(requireContext(), Account.current(), typedName, number);
        return true;
    }
}
