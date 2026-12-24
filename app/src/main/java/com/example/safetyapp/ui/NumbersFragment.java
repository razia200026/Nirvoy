package com.example.safetyapp.ui;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.PhoneNumbers;

/** Official helplines in Bangladesh. */
public class NumbersFragment extends Fragment {

    private static final Object[][] NUMBERS = {
            {R.string.number_police, "999"},
            {R.string.number_ambulance, "999"},
            {R.string.number_fire, "102"},
            {R.string.number_women, "109"},
            {R.string.number_child, "1098"},
            {R.string.number_health, "16263"},
    };

    public NumbersFragment() {
        super(R.layout.fragment_numbers);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        ViewGroup list = view.findViewById(R.id.list_numbers);
        for (Object[] entry : NUMBERS) {
            String name = getString((int) entry[0]);
            String number = (String) entry[1];
            View row = getLayoutInflater().inflate(R.layout.item_number, list, false);
            ((TextView) row.findViewById(R.id.tv_number_name)).setText(name);
            ((TextView) row.findViewById(R.id.tv_number)).setText(number);
            row.setContentDescription(getString(R.string.number_call, name, number));
            row.setTag(number);
            row.setOnClickListener(v -> PhoneNumbers.dial(requireContext(), number));
            list.addView(row);
        }
    }
}
