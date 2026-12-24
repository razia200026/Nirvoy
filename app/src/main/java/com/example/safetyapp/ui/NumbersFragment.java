package com.example.safetyapp.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.Country;
import com.example.safetyapp.helper.EmergencyNumbers;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.helper.Share;

/** The emergency numbers of the country the user is in, or of any other one. */
public class NumbersFragment extends Fragment {

    /** Lists helplines for women in almost every country, and is kept up to date. */
    private static final String HELPLINES = "https://nomoredirectory.org/";

    private ViewGroup list;

    public NumbersFragment() {
        super(R.layout.fragment_numbers);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        list = view.findViewById(R.id.list_numbers);
        view.findViewById(R.id.btn_country).setOnClickListener(v -> Screen.COUNTRY.open(requireContext()));
        view.findViewById(R.id.btn_helplines).setOnClickListener(v -> Share.openPage(requireContext(), HELPLINES));
    }

    @Override
    public void onResume() {
        super.onResume();
        Context context = requireContext();
        EmergencyNumbers numbers = EmergencyNumbers.here(context);
        View view = requireView();
        ((TextView) view.findViewById(R.id.tv_numbers_country)).setText(numbers.country.isEmpty()
                ? getString(R.string.country_unknown) : Country.withFlag(context, numbers.country));

        String mainName = getString(numbers.isPoliceOnly() ? R.string.number_police : R.string.number_main);
        View main = view.findViewById(R.id.card_main_number);
        ((TextView) view.findViewById(R.id.tv_main_number_name)).setText(mainName);
        ((TextView) view.findViewById(R.id.tv_main_number)).setText(numbers.main);
        main.setContentDescription(getString(R.string.number_call, mainName, numbers.main));
        main.setOnClickListener(v -> PhoneNumbers.dial(context, numbers.main));

        list.removeAllViews();
        if (!numbers.isPoliceOnly()) add(R.drawable.icon_police, R.string.number_police, numbers.police);
        add(R.drawable.icon_ambulance, R.string.number_ambulance, numbers.ambulance);
        add(R.drawable.icon_fire, R.string.number_fire, numbers.fire);
        add(R.drawable.icon_women, R.string.number_women, numbers.women);
        if (numbers.country.equals("BD")) {
            add(R.drawable.icon_child, R.string.number_child, "1098");
            add(R.drawable.icon_cyber, R.string.number_cyber, "01320000888");
            add(R.drawable.icon_legal, R.string.number_legal, "16699");
            add(R.drawable.icon_health, R.string.number_health, "16263");
        }
        view.findViewById(R.id.card_numbers).setVisibility(list.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    private void add(int icon, int name, String number) {
        if (number.isEmpty()) return;
        View row = getLayoutInflater().inflate(R.layout.item_number, list, false);
        ((ImageView) row.findViewById(R.id.img_number)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.tv_number_name)).setText(name);
        ((TextView) row.findViewById(R.id.tv_number)).setText(number);
        row.setContentDescription(getString(R.string.number_call, getString(name), number));
        row.setTag(number);
        row.setOnClickListener(v -> PhoneNumbers.dial(requireContext(), number));
        list.addView(row);
    }
}
