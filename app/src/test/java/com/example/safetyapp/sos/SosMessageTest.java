package com.example.safetyapp.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Locale;
import java.util.TimeZone;

public class SosMessageTest {

    private static final long NOW = 1_800_000_000_000L; // 2027-01-15 14:00 in Dhaka

    private final Locale locale = Locale.getDefault();
    private final TimeZone zone = TimeZone.getDefault();

    @Before
    public void useBanglaPhoneInDhaka() {
        Locale.setDefault(new Locale.Builder().setLocale(Locale.forLanguageTag("bn-BD"))
                .setExtension('u', "nu-beng").build());
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Dhaka"));
    }

    @After
    public void restore() {
        Locale.setDefault(locale);
        TimeZone.setDefault(zone);
    }

    @Test
    public void typicalAlertFitsInOneSms() {
        String text = SosMessage.alert("Munna", "Help me!",
                new SosLocation(23.810321, 90.412529, 18.6f, NOW - 30_000), NOW, 45, null);
        assertEquals("EMERGENCY from Munna: Help me!\n"
                + "Location: https://maps.google.com/?q=23.81032,90.41253 (within 19 m, 1:59 PM)\n"
                + "Battery 45%", text);
        assertTrue(text.length() <= 160);
    }

    @Test
    public void oldPositionIsMarkedAsOld() {
        String text = SosMessage.alert("", "Help me!",
                new SosLocation(-1.5, 2.25, 10, NOW - 3 * 60 * 60_000), NOW, -1, null);
        assertEquals("EMERGENCY: Help me!\n"
                + "Last known location (3 h ago): https://maps.google.com/?q=-1.50000,2.25000", text);
    }

    @Test
    public void roughPositionSaysSo() {
        String text = SosMessage.update("Munna", new SosLocation(23, 90, 1540, NOW), NOW, null);
        assertTrue(text, text.contains("(within 1.5 km, 2:00 PM)"));
    }

    @Test
    public void liveLinkFollowUpFitsInOneSms() {
        String text = SosMessage.update("Munna", null, NOW,
                "https://safetyapp-2042f.web.app/track?id=AbCdEfGhIjKlMnOpQrStUv");
        assertEquals("SOS update from Munna\n"
                + "Live location: https://safetyapp-2042f.web.app/track?id=AbCdEfGhIjKlMnOpQrStUv", text);
        assertTrue(text.length() <= 160);
    }
}
