package com.example.safetyapp.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import android.app.Application;
import android.content.Context;
import android.content.res.XmlResourceParser;

import com.example.safetyapp.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.xmlpull.v1.XmlPullParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class AppLanguageTest {

    private final Context phone = RuntimeEnvironment.getApplication();

    @Test
    public void androidAndTheAppKnowTheSameLanguages() throws Exception {
        List<String> known = new ArrayList<>();
        XmlResourceParser xml = phone.getResources().getXml(R.xml.locales_config);
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.getEventType() == XmlPullParser.START_TAG && xml.getName().equals("locale")) {
                known.add(xml.getAttributeValue("http://schemas.android.com/apk/res/android", "name"));
            }
        }
        assertEquals(AppLanguage.AVAILABLE, known);
    }

    @Test
    @Config(qualifiers = "bn-rBD")
    public void aLanguageOfTheAppStaysAsItIs() {
        assertSame(phone, AppLanguage.orEnglish(phone));
        assertEquals(new Locale("bn", "BD"), AppLanguage.of(phone));
        assertEquals("BD", Country.home(phone));
    }

    @Test
    @Config(qualifiers = "fr-rCH-night", fontScale = 1.3f)
    public void anyOtherBecomesEnglishAndNothingElseChanges() {
        Context changed = AppLanguage.orEnglish(phone);
        assertEquals(Locale.ENGLISH, AppLanguage.of(phone));
        assertEquals(1.3f, changed.getResources().getConfiguration().fontScale, 0);
        assertEquals(phone.getResources().getConfiguration().uiMode, changed.getResources().getConfiguration().uiMode);
        assertEquals("Switzerland", Country.nameOf(phone, Country.home(phone)));
    }
}
