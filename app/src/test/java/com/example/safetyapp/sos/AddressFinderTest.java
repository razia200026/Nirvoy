package com.example.safetyapp.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AddressFinderTest {

    @Test
    public void theCountryIsLeftOutAtHome() {
        String line = "House 12, Road 9, Dhaka 1209, Bangladesh";
        assertEquals("House 12, Road 9, Dhaka 1209", AddressFinder.shorten(line, "Bangladesh"));
        assertEquals("on a journey it matters", line, AddressFinder.shorten(line, null));
    }

    @Test
    public void codesThatNobodyCanUseAreLeftOut() {
        assertEquals("Dhaka 1212", AddressFinder.shorten("RC47+X5 Dhaka 1212, Bangladesh", "Bangladesh"));
        assertEquals("Dhaka 1212", AddressFinder.shorten("RC47+X5, Dhaka 1212", null));
        assertEquals("better than nothing", "RC47+X5", AddressFinder.shorten("RC47+X5", null));
    }

    @Test
    public void longAddressesFitInAnSms() {
        String line = "Flat 12-B, Building 4, Very Long Name Of A Residential Area With Many Words, Block C, "
                + "Some Other District, Dhaka 1209";
        String shorter = AddressFinder.shorten(line, null);
        assertTrue(shorter, shorter.length() <= 100);
        assertTrue("the street comes first", shorter.startsWith("Flat 12-B, Building 4"));
    }
}
