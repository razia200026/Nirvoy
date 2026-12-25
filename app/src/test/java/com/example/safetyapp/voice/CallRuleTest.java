package com.example.safetyapp.voice;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CallRuleTest {

    private final CallRule rule = new CallRule();

    @Test
    public void twoCallsCloseTogetherAreAnAlarm() {
        assertFalse(rule.isAlarm(1_000));
        assertTrue(rule.isAlarm(2_500));
    }

    @Test
    public void oneCallIsNotAnAlarm() {
        assertFalse(rule.isAlarm(0));
        assertFalse(rule.isAlarm(CallRule.WINDOW_MS + 1));
        assertFalse(rule.isAlarm(3 * CallRule.WINDOW_MS));
    }

    @Test
    public void theSecondCallMayTakeAWhile() {
        assertFalse(rule.isAlarm(1_000));
        assertTrue(rule.isAlarm(1_000 + CallRule.WINDOW_MS));
    }

    @Test
    public void theEarMayFindTheFirstCallLater() {
        assertFalse(rule.isAlarm(20_000));
        assertFalse(rule.isAlarm(20_000 - CallRule.WINDOW_MS - 1));
        assertTrue(rule.isAlarm(18_000));
    }

    @Test
    public void afterAnAlarmThereIsTimeToCancel() {
        rule.isAlarm(1_000);
        assertTrue(rule.isAlarm(2_000));
        for (long now = 3_000; now < 2_000 + CallRule.PAUSE_MS; now += 1_000) assertFalse(rule.isAlarm(now));
        assertFalse(rule.isAlarm(20_000));
        assertTrue(rule.isAlarm(21_000));
    }

    @Test
    public void aNewAttemptNeedsTwoNewCalls() {
        rule.isAlarm(1_000);
        assertTrue(rule.isAlarm(3_000));
        rule.startAgain();
        assertTrue(rule.isPaused(2_000)); // Found late.
        assertFalse(rule.isAlarm(2_000));
        assertFalse(rule.isAlarm(4_000));
        assertTrue(rule.isAlarm(5_000));
    }
}
