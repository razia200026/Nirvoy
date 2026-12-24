package com.example.safetyapp.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.telephony.TelephonyManager;

import com.example.safetyapp.Contact;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.TimeZone;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class SosMessageTest {

    private static final long NOW = 1_800_000_000_000L; // 2027-01-15 14:00 in Dhaka
    private static final String LINK = "https://nirvoy-app.web.app/track?id=AbCdEfGhIjKlMnOpQrStUv";

    private final TimeZone zone = TimeZone.getDefault();

    @Before
    public void setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Dhaka"));
        beIn("bd");
    }

    @After
    public void tearDown() {
        TimeZone.setDefault(zone);
    }

    @Test
    public void typicalAlertFitsInOneSms() {
        String text = texts().alert(profile("Anika", "Help me!"), new Contact("Ma", "+8801711111111"),
                new SosLocation(23.810321, 90.412529, 18.6f, NOW - 30_000), NOW, 45, null);
        assertEquals("EMERGENCY from Anika: Help me!\n"
                + "Location: https://maps.google.com/?q=23.81032,90.41253 (within 19 m, 1:59 PM)\n"
                + "Battery 45%\n"
                + "Call me. No answer? Call 999.", text);
        assertTrue(text.length() <= 160);
        assertTrue("other characters would more than double the SMS", text.matches("\\p{ASCII}*"));
    }

    @Test
    @Config(qualifiers = "ar-rEG")
    public void aPhoneInAnotherLanguageSendsTheSame() {
        typicalAlertFitsInOneSms();
        roughPositionSaysSo();
        oldPositionIsMarkedAsOld();
    }

    @Test
    public void withoutNameMessageOrPosition() {
        assertEquals("EMERGENCY: Help me!\nLocation not found yet.\nCall me. No answer? Call 999.",
                texts().alert(profile("", ""), null, null, NOW, -1, null));
    }

    @Test
    public void oldPositionIsMarkedAsOld() {
        String text = texts().alert(profile("", "Help me!"), null,
                new SosLocation(-1.5, 2.25, 10, NOW - 3 * 60 * 60_000), NOW, -1, null);
        assertTrue(text, text.startsWith("EMERGENCY: Help me!\n"
                + "Last known location (3 h ago): https://maps.google.com/?q=-1.50000,2.25000\n"));
    }

    @Test
    public void roughPositionSaysSo() {
        String text = texts().update(profile("Anika", ""), new SosLocation(23, 90, 1540, NOW), null, NOW, null);
        assertTrue(text, text.contains("(within 1.5 km, 2:00 PM)"));
    }

    @Test
    public void liveLinkFollowUpFitsInOneSms() {
        String text = texts().update(profile("Anika", ""), null, "Road 9, Dhanmondi, Dhaka 1209", NOW, LINK);
        assertEquals("SOS update from Anika\nLive location: " + LINK + "\nNear: Road 9, Dhanmondi, Dhaka 1209", text);
        assertTrue(text.length() <= 160);
    }

    @Test
    public void emergencyNumberIsThatOfTheCountryTheUserIsIn() {
        beIn("us");
        assertTrue(textTo("+12025550123").endsWith("Call me. No answer? Call 911."));
        beIn("fr");
        assertTrue(textTo("+33612345678").endsWith("Call me. No answer? Call 112."));
    }

    @Test
    public void contactsAbroadGetNoNumberThatDoesNotWorkForThem() {
        beIn("us");
        String text = textTo("+8801711111111");
        assertTrue(text, text.endsWith("\nCall me."));
        assertFalse(text, text.contains("911"));
    }

    @Test
    public void theEndIsAnnouncedWithTheName() {
        assertEquals("Anika is safe now. The SOS is over.", texts().safe(profile("Anika", "")));
        assertEquals("I'm safe now. The SOS is over.", texts().safe(profile("", "")));
    }

    @Test
    @Config(qualifiers = "bn")
    public void banglaAlertKeepsTheLinkIntact() {
        String text = texts().alert(profile("মুন্না", ""), null,
                new SosLocation(23.810321, 90.412529, 18.6f, NOW - 30_000), NOW, 45, LINK);
        assertTrue(text, text.startsWith("জরুরি! মুন্না বিপদে আছেন: আমাকে সাহায্য করুন!"));
        assertTrue(text, text.contains("https://maps.google.com/?q=23.81032,90.41253 "));
        assertTrue(text, text.contains(LINK));
        assertTrue(text, text.contains("ব্যাটারি ৪৫%"));
    }

    private static void beIn(String country) {
        TelephonyManager telephony = RuntimeEnvironment.getApplication().getSystemService(TelephonyManager.class);
        shadowOf(telephony).setSimCountryIso(country);
        shadowOf(telephony).setNetworkCountryIso(country);
    }

    private static String textTo(String phone) {
        return texts().alert(profile("Anika", ""), new Contact("Ma", phone), null, NOW, -1, null);
    }

    private static SosMessage texts() {
        return new SosMessage(RuntimeEnvironment.getApplication());
    }

    private static SosProfile profile(String name, String message) {
        return new SosProfile(name, message, new ArrayList<Contact>(), 10);
    }
}
