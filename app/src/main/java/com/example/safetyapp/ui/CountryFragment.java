package com.example.safetyapp.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.Country;
import com.example.safetyapp.helper.EmergencyNumbers;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Chooses the country whose emergency numbers are used, for phones that do not know where they are. */
public class CountryFragment extends Fragment {

    /** The list shows this text and searches in it. */
    private static final class Entry {
        final String code;
        final String text;

        Entry(String code, String text) {
            this.code = code;
            this.text = text;
        }

        @NonNull
        @Override
        public String toString() {
            return text;
        }
    }

    public CountryFragment() {
        super(R.layout.fragment_country);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        ArrayAdapter<Entry> adapter = new ArrayAdapter<>(requireContext(), R.layout.item_country, entries());
        ListView list = view.findViewById(R.id.list_countries);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, row, position, id) -> {
            Country.choose(requireContext(), adapter.getItem(position).code);
            requireActivity().finish();
        });
        EditText search = view.findViewById(R.id.et_country);
        search.addTextChangedListener(new MessageFragment.AfterTextChanged(
                () -> adapter.getFilter().filter(search.getText().toString().trim())));
    }

    private List<Entry> entries() {
        Context context = requireContext();
        Collator order = Collator.getInstance(getResources().getConfiguration().getLocales().get(0));
        List<Entry> countries = new ArrayList<>();
        for (String code : EmergencyNumbers.countries(context)) {
            countries.add(new Entry(code, Country.withFlag(context, code)));
        }
        Collections.sort(countries, (a, b) -> order.compare(Country.nameOf(context, a.code), Country.nameOf(context, b.code)));

        String detected = Country.detected(context);
        countries.add(0, new Entry("", detected.isEmpty() ? getString(R.string.country_automatic)
                : getString(R.string.country_automatic_found, Country.nameOf(context, detected))));
        return countries;
    }
}
