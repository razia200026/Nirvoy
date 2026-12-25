package com.example.safetyapp.sos;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SmsLimitTest {

    private final SmsLimit limit = new SmsLimit();

    @Test
    public void thirtyCanGoAtOnceAndTheNextOneWaits() {
        for (int i = 0; i < 30; i++) {
            assertEquals(0, limit.waitFor(1, 1000 + i));
            limit.add(1, 1000 + i);
        }
        assertEquals("until the first one is old enough", SmsLimit.PERIOD_MS - 500, limit.waitFor(1, 1500));
        assertEquals(1, limit.waitFor(1, 1000 + SmsLimit.PERIOD_MS - 1));
        assertEquals(0, limit.waitFor(1, 1000 + SmsLimit.PERIOD_MS));
    }

    @Test
    public void aLongMessageWaitsUntilAllOfItFits() {
        limit.add(10, 0);
        limit.add(10, 10_000);
        limit.add(8, 20_000);
        assertEquals(0, limit.waitFor(2, 30_000));
        assertEquals(SmsLimit.PERIOD_MS - 30_000, limit.waitFor(3, 30_000));
        assertEquals(SmsLimit.PERIOD_MS - 30_000, limit.waitFor(12, 30_000));
        assertEquals(SmsLimit.PERIOD_MS - 20_000, limit.waitFor(13, 30_000));
    }

    @Test
    public void aMessageThatNeverFitsDoesNotWait() {
        limit.add(30, 0);
        assertEquals(0, limit.waitFor(31, 1000));
    }
}
