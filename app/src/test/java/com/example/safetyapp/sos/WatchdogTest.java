package com.example.safetyapp.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlarmManager;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.XmlResourceParser;
import android.os.SystemClock;

import com.example.safetyapp.R;
import com.example.safetyapp.helper.PhoneMaker;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.xmlpull.v1.XmlPullParser;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class WatchdogTest {

    private static final long HOUR = 60 * 60_000;

    private Application app;
    private SharedPreferences notes;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        notes = app.getSharedPreferences(SosService.THIS_PHONE, Context.MODE_PRIVATE);
        notes.edit().clear().commit();
        SosStore.get(app).clear();
        SystemClock.setCurrentTimeMillis(10 * HOUR); // The phone has been on for a while.
    }

    @Test
    public void aLongGapIsNoticedUntilTheUserHasReadIt() {
        Watchdog.start(app);
        sinceThenMinutes(60);
        Watchdog.look(app);
        assertTrue(Watchdog.hasBadNews(app));
        Watchdog.start(app); // It runs again. The user should still know.
        assertTrue(Watchdog.hasBadNews(app));
        Watchdog.onNewsRead(app);
        assertFalse(Watchdog.hasBadNews(app));
    }

    @Test
    public void aShortGapMeansNothing() {
        Watchdog.start(app);
        sinceThenMinutes(20);
        Watchdog.look(app);
        assertFalse(Watchdog.hasBadNews(app));
    }

    @Test
    public void switchingTheProtectionOffIsNotAProblem() {
        Watchdog.start(app);
        Watchdog.stop(app);
        Watchdog.look(app);
        assertFalse(Watchdog.hasBadNews(app));
        assertNull(shadowOf(app.getSystemService(AlarmManager.class)).peekNextScheduledAlarm());
    }

    @Test
    public void theAlarmStartsTheProtectionAgain() {
        SosStore.get(app).setUser("user-1");
        Watchdog.start(app);
        assertNotNull(shadowOf(app.getSystemService(AlarmManager.class)).peekNextScheduledAlarm());
        new Watchdog().onReceive(app, new Intent());
        Intent started = shadowOf(app).getNextStartedService();
        assertEquals(SosService.class.getName(), started.getComponent().getClassName());
        assertEquals("refresh", started.getAction());
    }

    @Test
    public void nothingIsStartedForSomeoneWhoLoggedOut() {
        new Watchdog().onReceive(app, new Intent());
        assertNull(shadowOf(app).getNextStartedService());
    }

    @Test
    public void aNewPhoneGetsTheSettingsButNotTheNotesOfTheOldOne() throws Exception {
        SharedPreferences settings = app.getSharedPreferences(SosService.SETTINGS, Context.MODE_PRIVATE);
        Watchdog.start(app);
        PhoneMaker.setDone(app, true);
        assertTrue("in the backup: " + settings.getAll(), settings.getAll().isEmpty());

        for (int rules : new int[]{R.xml.backup_rules, R.xml.data_extraction_rules}) {
            XmlResourceParser xml = app.getResources().getXml(rules);
            int files = 0;
            for (int event; (event = xml.next()) != XmlPullParser.END_DOCUMENT; ) {
                if (event != XmlPullParser.START_TAG || !xml.getName().matches("include|exclude")) continue;
                assertEquals("everything else stays out", "include", xml.getName());
                assertEquals("sharedpref", xml.getAttributeValue(null, "domain"));
                assertEquals(SosService.SETTINGS + ".xml", xml.getAttributeValue(null, "path"));
                files++;
            }
            assertEquals(rules == R.xml.backup_rules ? 1 : 2, files);
        }
    }

    /** Moves the last sign of life into the past. */
    private void sinceThenMinutes(int minutes) {
        notes.edit().putLong("guard_seen", System.currentTimeMillis() - minutes * 60_000L).commit();
    }
}
