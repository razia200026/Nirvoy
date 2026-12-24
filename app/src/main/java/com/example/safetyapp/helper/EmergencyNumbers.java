package com.example.safetyapp.helper;

import android.content.Context;

import com.example.safetyapp.R;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** The emergency numbers of one country. The list is part of the app, so it works without internet. */
public final class EmergencyNumbers {

    /** Every mobile phone knows this one and passes it on to the local service. */
    private static final String STANDARD = "112";

    private static Map<String, EmergencyNumbers> all;

    public final String country;
    /** The one to call in danger. In many countries it reaches every service, in others the police. */
    public final String main;
    /** These are empty if no number is certain. */
    public final String police;
    public final String ambulance;
    public final String fire;
    public final String women;

    private EmergencyNumbers(String... fields) {
        country = fields[0];
        main = fields[1];
        police = fields[2];
        ambulance = fields[3];
        fire = fields[4];
        women = fields[5];
    }

    /** For the country the user is in. */
    public static EmergencyNumbers here(Context context) {
        return of(context, Country.here(context));
    }

    public static EmergencyNumbers of(Context context, String country) {
        EmergencyNumbers found = all(context).get(country);
        return found != null ? found : new EmergencyNumbers(country, STANDARD, "", "", "", "");
    }

    /** The codes of all countries in the list. */
    public static Set<String> countries(Context context) {
        return all(context).keySet();
    }

    /** Whether the main number is the police only, so that an ambulance needs another one. */
    public boolean isPoliceOnly() {
        return main.equals(police) && !ambulance.isEmpty() && !main.equals(ambulance);
    }

    private static synchronized Map<String, EmergencyNumbers> all(Context context) {
        if (all != null) return all;
        Map<String, EmergencyNumbers> numbers = new HashMap<>();
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
                context.getResources().openRawResource(R.raw.emergency_numbers), StandardCharsets.UTF_8))) {
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                if (line.startsWith("#")) continue;
                String[] fields = line.split("\\|", -1);
                numbers.put(fields[0], new EmergencyNumbers(fields));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e); // Part of the app itself.
        }
        all = numbers;
        return all;
    }
}
