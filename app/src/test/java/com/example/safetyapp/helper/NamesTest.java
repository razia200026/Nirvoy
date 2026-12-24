package com.example.safetyapp.helper;

import static org.junit.Assert.assertEquals;

import android.app.Application;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class NamesTest {

    @Test
    public void namesAreJoinedAsInASentence() {
        assertEquals("", join());
        assertEquals("Ma", join("Ma"));
        assertEquals("Ma and Rahim", join("Ma", "Rahim"));
        assertEquals("Ma, Rahim, and Sharmin", join("Ma", "Rahim", "Sharmin"));
        assertEquals("Ma, Rahim, and 2 others", join("Ma", "Rahim", "Sharmin", "Karim"));
    }

    @Test
    @Config(qualifiers = "bn")
    public void inBanglaToo() {
        assertEquals("মা এবং রহিম", join("মা", "রহিম"));
    }

    @Test
    public void theFirstLetterCanBeAnEmoji() {
        assertEquals("M", Names.initial("Ma"));
        assertEquals("\uD83D\uDC69", Names.initial("\uD83D\uDC69 Ma"));
        assertEquals("", Names.initial(""));
    }

    private static String join(String... names) {
        return Names.join(RuntimeEnvironment.getApplication(), Arrays.asList(names));
    }
}
