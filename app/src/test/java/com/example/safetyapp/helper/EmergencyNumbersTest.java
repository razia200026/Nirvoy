package com.example.safetyapp.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Context;
import android.telephony.TelephonyManager;

import com.example.safetyapp.sos.SosService;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class EmergencyNumbersTest {

    private Application app;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test
    public void theNetworkDecidesOnAJourney() {
        useNetworks("bd", "gb");
        assertEquals("999", EmergencyNumbers.here(app).main);
        assertEquals("GB", EmergencyNumbers.here(app).country);
        assertEquals("numbers are still typed as at home", "BD", Country.home(app));
        useNetworks("bd", "us");
        assertEquals("911", EmergencyNumbers.here(app).main);
    }

    @Test
    public void withoutANetworkTheSimDecidesAndThenThePhone() {
        useNetworks("in", "");
        assertEquals("IN", Country.here(app));
        useNetworks("", "");
        assertEquals("the region in the settings of the test phone", "US", Country.here(app));
    }

    @Test
    public void aCountryChosenByHandCounts() {
        useNetworks("bd", "bd");
        Country.choose(app, "JP");
        assertTrue(Country.isChosen(app));
        assertEquals("110", EmergencyNumbers.here(app).police);
        assertEquals("119", EmergencyNumbers.here(app).ambulance);
        Country.choose(app, "");
        assertFalse(Country.isChosen(app));
        assertEquals("BD", Country.here(app));
    }

    @Test
    public void saysWhenTheMainNumberIsOnlyThePolice() {
        assertTrue(EmergencyNumbers.of(app, "JP").isPoliceOnly());
        for (String country : Arrays.asList("BD", "US", "GB", "FR", "IN", "AU")) {
            assertFalse(country, EmergencyNumbers.of(app, country).isPoliceOnly());
        }
    }

    @Test
    public void unknownPlacesGetTheNumberEveryPhoneKnows() {
        assertEquals("112", EmergencyNumbers.of(app, "").main);
        assertEquals("112", EmergencyNumbers.of(app, "XX").main);
    }

    @Test
    public void theListIsCompleteAndReadable() {
        assertTrue(EmergencyNumbers.countries(app).size() > 230);
        for (String country : EmergencyNumbers.countries(app)) {
            EmergencyNumbers numbers = EmergencyNumbers.of(app, country);
            assertTrue(country, country.matches("[A-Z]{2}"));
            assertTrue(country, numbers.main.matches("\\d{2,6}"));
            for (String other : Arrays.asList(numbers.police, numbers.ambulance, numbers.fire, numbers.women)) {
                assertTrue(country + " " + other, other.matches("[\\d +()-]*"));
            }
        }
    }

    @Test
    public void flagsAreWrittenAsText() {
        assertEquals("\uD83C\uDDE7\uD83C\uDDE9", Country.flagOf("BD"));
        assertEquals("a globe", "\uD83C\uDF10", Country.flagOf(""));
    }

    private void useNetworks(String sim, String network) {
        TelephonyManager telephony = app.getSystemService(TelephonyManager.class);
        shadowOf(telephony).setSimCountryIso(sim);
        shadowOf(telephony).setNetworkCountryIso(network);
    }
}
