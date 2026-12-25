package com.example.safetyapp.voice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;

public class CallLanguageTest {

    /** The engine ends the whole process when it cannot read one of these lines. */
    @Test
    public void theCallsAreWrittenAsTheEngineWantsThem() throws IOException {
        for (CallLanguage language : CallLanguage.values()) {
            Set<String> phrases = new HashSet<>();
            for (String line : Files.readAllLines(Paths.get("src/main/assets", language.calls))) {
                assertTrue(line, line.matches("\\S+( \\S+)*?( :\\d\\.\\d)?( #\\d\\.\\d+)? @[A-Z_]+"));
                assertTrue("Twice: " + line, phrases.add(line.replaceAll(" [:#@].*", "")));
                // An impossible threshold, so that these sentences are only recognised, but never reported as a call.
                assertEquals(line, line.endsWith(" @NO_CALL"), line.contains(" #2.0 "));
            }
            assertTrue(phrases.size() >= 6);
        }
    }
}
