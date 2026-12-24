package com.example.safetyapp.ui;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.PhoneMaker;

import java.text.NumberFormat;

/** Leads through the settings that keep the maker of this phone from closing the app. */
public class PhoneGuideFragment extends Fragment {

    public PhoneGuideFragment() {
        super(R.layout.fragment_phone_guide);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        PhoneMaker maker = PhoneMaker.ofThisPhone();
        if (maker == null) return; // Never opened on such a phone.
        ((TextView) view.findViewById(R.id.tv_guide_intro)).setText(getString(R.string.guide_intro, maker.name));
        ViewGroup list = view.findViewById(R.id.list_guide);
        for (PhoneMaker.Step step : maker.steps) {
            View card = getLayoutInflater().inflate(R.layout.item_guide_step, list, false);
            ((TextView) card.findViewById(R.id.tv_step_number)).setText(NumberFormat.getIntegerInstance(
                    getResources().getConfiguration().getLocales().get(0)).format(list.getChildCount() + 1));
            ((TextView) card.findViewById(R.id.tv_step_title)).setText(step.title);
            ((TextView) card.findViewById(R.id.tv_step_text)).setText(step.text);
            View open = card.findViewById(R.id.btn_step_open);
            open.setVisibility(PhoneMaker.hasPage(step) ? View.VISIBLE : View.GONE);
            open.setOnClickListener(v -> PhoneMaker.open(requireContext(), step));
            list.addView(card);
        }
        view.findViewById(R.id.btn_guide_done).setOnClickListener(v -> {
            PhoneMaker.setDone(requireContext(), true);
            requireActivity().finish();
        });
    }
}
