package com.example.safetyapp.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.telephony.TelephonyManager;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class PhoneNumbersTest {

    private static final String EXPECTED = "+8801711111111";

    @Before
    public void setUp() {
        useSimFrom("bd");
    }

    @Test
    public void localNumbersGetTheCountryCode() {
        assertEquals(EXPECTED, normalize("01711111111"));
        assertEquals(EXPECTED, normalize(" 01711-111 111 "));
        assertEquals(EXPECTED, normalize("1711111111"));
        assertEquals(EXPECTED, normalize("০১৭১১১১১১১১"));
        assertEquals("+8801311111111", normalize("01311111111"));
    }

    @Test
    public void numbersThatAlreadyHaveACountryCodeKeepIt() {
        assertEquals(EXPECTED, normalize("+8801711111111"));
        assertEquals(EXPECTED, normalize("8801711111111"));
        assertEquals(EXPECTED, normalize("+880 01711 111111"));
        assertEquals("+447911123456", normalize("+44 7911 123456"));
        assertEquals("+447911123456", normalize("00447911123456"));
    }

    @Test
    public void theSimDecidesTheCountry() {
        useSimFrom("in");
        assertEquals("+919812345678", normalize("9812345678"));
        useSimFrom("gb");
        assertEquals("+447911123456", normalize("07911 123456"));
    }

    @Test
    public void otherTextIsRefused() {
        assertNull(normalize(""));
        assertNull(normalize("Ma"));
        assertNull(normalize("123"));
        assertNull(normalize("01711111111 ext 5"));
    }

    @Test
    public void numbersDamagedByEarlierVersionsAreRepaired() {
        assertEquals("typed as 8801711111111", EXPECTED, PhoneNumbers.repair("+8808801711111111"));
        assertEquals("typed as +880 01711111111", EXPECTED, PhoneNumbers.repair("+880 01711-111111"));
        assertEquals("typed as 00447911123456", "+447911123456", PhoneNumbers.repair("+8800447911123456"));
        assertEquals(EXPECTED, PhoneNumbers.repair(EXPECTED));
        assertEquals("+447911123456", PhoneNumbers.repair("+447911123456"));
    }

    @Test
    public void aNumberIsMatchedToItsCountry() {
        assertTrue(PhoneNumbers.isFrom("BD", EXPECTED));
        assertTrue(PhoneNumbers.isFrom("US", "+12025550123"));
        assertTrue(PhoneNumbers.isFrom("GB", "+447911123456"));
        assertFalse(PhoneNumbers.isFrom("US", EXPECTED));
        assertFalse(PhoneNumbers.isFrom("BD", "+447911123456"));
        assertFalse("nothing is known about the country", PhoneNumbers.isFrom("", EXPECTED));
        assertFalse(PhoneNumbers.isFrom("BD", "+"));
    }

    private static void useSimFrom(String country) {
        shadowOf(RuntimeEnvironment.getApplication().getSystemService(TelephonyManager.class)).setSimCountryIso(country);
    }

    private static String normalize(String typed) {
        return PhoneNumbers.normalize(RuntimeEnvironment.getApplication(), typed);
    }
}
