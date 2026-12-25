package com.example.safetyapp.ui;

import android.content.res.AssetManager;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;

import java.io.IOException;
import java.io.InputStream;
import java.util.Scanner;

/** The works of others in this app, and their licences. */
public class LicensesFragment extends Fragment {

    private static final String FOLDER = "licenses";

    public LicensesFragment() {
        super(R.layout.fragment_licenses);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        AssetManager assets = requireContext().getAssets();
        StringBuilder text = new StringBuilder();
        try {
            for (String file : assets.list(FOLDER)) { // In the order of their names.
                try (InputStream in = assets.open(FOLDER + '/' + file); Scanner all = new Scanner(in, "UTF-8")) {
                    text.append(all.useDelimiter("\\A").next().trim()).append("\n\n\n");
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e); // They are part of the app.
        }
        ((TextView) view.findViewById(R.id.tv_licenses)).setText(text.toString().trim());
    }
}
