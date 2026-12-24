package com.example.safetyapp.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.safetyapp.Contact;
import com.example.safetyapp.sos.SosState.Delivery;
import com.example.safetyapp.sos.SosState.LiveLink;
import com.example.safetyapp.sos.SosState.Phase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SosEngineTest {

    private static final long SECOND = 1000;
    private static final long MINUTE = 60 * SECOND;
    private static final String LINK = "https://example.test/track?id=abc";

    private static final SosEngine.Texts TEXTS = new SosEngine.Texts() {
        @Override
        public String alert(SosProfile profile, SosLocation at, long now, int battery, String link) {
            return "ALERT " + profile.message + position(at) + " battery=" + battery + " link=" + link;
        }

        @Override
        public String update(SosProfile profile, SosLocation at, long now, String link) {
            return "UPDATE" + position(at) + " link=" + link;
        }

        private String position(SosLocation at) {
            return at == null ? " nowhere" : " at " + at.latitude + "," + at.longitude + "~" + at.accuracyMeters;
        }
    };

    private final FakePhone phone = new FakePhone();
    private final SosEngine engine = new SosEngine(phone, TEXTS);

    // --- countdown ---

    @Test
    public void countsDownThenAlertsEveryContact() {
        engine.trigger(SosTrigger.SHAKE, profile(10));
        assertEquals(Phase.COUNTDOWN, engine.phase());
        assertEquals(10, phone.state.secondsLeft);

        phone.advance(9 * SECOND);
        assertEquals(1, phone.state.secondsLeft);
        assertEquals(0, phone.sms.size());

        phone.advance(SECOND);
        assertEquals(Phase.ACTIVE, engine.phase());
        assertEquals(Arrays.asList("+8801", "+8802"), phone.phones());
        assertTrue(phone.sms.get(0).text.startsWith("ALERT Save me"));
    }

    @Test
    public void cancelDuringCountdownSendsNothing() {
        engine.trigger(SosTrigger.SHAKE, profile(10));
        phone.advance(5 * SECOND);
        engine.cancel();
        phone.advance(10 * MINUTE);
        assertEquals(Phase.IDLE, engine.phase());
        assertEquals(0, phone.sms.size());
        assertEquals(0, phone.liveLinkRequests);
    }

    @Test
    public void sendNowSkipsTheRestOfTheCountdownAndSendsOnce() {
        engine.trigger(SosTrigger.BUTTON, profile(30));
        phone.advance(2 * SECOND);
        engine.sendNow();
        assertEquals(2, phone.sms.size());
        phone.advance(MINUTE);
        assertEquals(1, phone.count("+8801", "ALERT"));
    }

    @Test
    public void zeroCountdownSendsImmediately() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        assertEquals(2, phone.sms.size());
    }

    @Test
    public void secondTriggerIsIgnoredWhileOneIsRunning() {
        engine.trigger(SosTrigger.SHAKE, profile(10));
        phone.advance(4 * SECOND);
        engine.trigger(SosTrigger.POWER_BUTTON, profile(10));
        assertEquals(6, phone.state.secondsLeft);
        assertEquals(SosTrigger.SHAKE, phone.state.trigger);
        phone.advance(6 * SECOND);
        engine.trigger(SosTrigger.SHAKE, profile(10));
        assertEquals(2, phone.sms.size());
    }

    @Test
    public void cancelDoesNotStopAnSosThatWasAlreadySent() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        engine.cancel();
        assertEquals(Phase.ACTIVE, engine.phase());
    }

    // --- first alert ---

    @Test
    public void alertDoesNotWaitForInternetOrPosition() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        assertEquals(2, phone.sms.size());
        assertTrue(phone.sms.get(0).text.contains("nowhere"));
        assertTrue(phone.sms.get(0).text.contains("battery=45"));
    }

    @Test
    public void positionKnownBeforeTheSosGoesIntoTheFirstAlert() {
        engine.onLocation(at(23.81032, 90.41253, 20));
        engine.trigger(SosTrigger.BUTTON, profile(0));
        assertTrue(phone.sms.get(0).text.contains("at 23.81032,90.41253"));
    }

    @Test
    public void positionFoundDuringTheCountdownGoesIntoTheFirstAlert() {
        engine.trigger(SosTrigger.SHAKE, profile(10));
        phone.advance(3 * SECOND);
        engine.onLocation(at(23.5, 90.5, 15));
        phone.advance(7 * SECOND);
        assertTrue(phone.sms.get(0).text.contains("at 23.5,90.5"));
    }

    @Test
    public void indoorPositionIsSentWithItsAccuracyInsteadOfBeingDropped() {
        engine.onLocation(at(23.5, 90.5, 800));
        engine.trigger(SosTrigger.BUTTON, profile(0));
        assertTrue(phone.sms.get(0).text.contains("~800.0"));
    }

    // --- follow-ups ---

    @Test
    public void liveLinkFollowsTheAlertOncePerContact() {
        engine.onLocation(at(23.5, 90.5, 15));
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.confirmAll();
        engine.onLiveLinkReady(LINK);
        phone.confirmAll();
        phone.advance(MINUTE);
        assertEquals(1, phone.count("+8801", LINK));
        assertEquals(1, phone.count("+8802", LINK));
        assertEquals(4, phone.sms.size());
        assertEquals(LiveLink.ON, phone.state.liveLink);
    }

    @Test
    public void latePositionAndLiveLinkShareOneMessage() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.confirmAll();
        phone.advance(2 * SECOND);
        engine.onLocation(at(23.5, 90.5, 15));
        assertEquals("waits briefly for the link", 2, phone.sms.size());
        engine.onLiveLinkReady(LINK);
        String followUp = phone.sms.get(2).text;
        assertTrue(followUp.contains(LINK));
        assertTrue(followUp.contains("at 23.5,90.5"));
        phone.confirmAll();
        assertEquals(4, phone.sms.size());
    }

    @Test
    public void withoutInternetTheLatePositionIsSentAnyway() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.confirmAll();
        engine.onLocation(at(23.5, 90.5, 15));
        phone.advance(16 * SECOND);
        assertEquals(1, phone.count("+8801", "at 23.5,90.5"));
        assertEquals(LiveLink.CONNECTING, phone.state.liveLink);
    }

    @Test
    public void withoutInternetContactsGetNewPositionsWhenTheUserMoves() {
        engine.onLocation(at(23.50, 90.50, 15));
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.confirmAll();

        phone.advance(6 * MINUTE);
        engine.onLocation(at(23.5001, 90.5001, 15));
        assertEquals("has barely moved", 2, phone.sms.size());

        engine.onLocation(at(23.52, 90.52, 15));
        assertEquals(1, phone.count("+8801", "at 23.52,90.52"));
        phone.confirmAll();

        phone.advance(MINUTE);
        engine.onLocation(at(23.60, 90.60, 15));
        assertEquals("too soon after the last one", 4, phone.sms.size());
    }

    @Test
    public void noPositionSmsWhileTheLivePageIsBeingUpdated() {
        engine.onLocation(at(23.50, 90.50, 15));
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.confirmAll();
        engine.onLiveLinkReady(LINK);
        phone.confirmAll();
        phone.advance(6 * MINUTE);
        engine.onLivePosition();
        engine.onLocation(at(23.60, 90.60, 15));
        assertEquals(4, phone.sms.size());

        // The internet drops: nothing reaches the live page any more, so SMS takes over.
        phone.advance(6 * MINUTE);
        engine.onLocation(at(23.70, 90.70, 15));
        assertEquals(1, phone.count("+8801", "at 23.7,90.7"));
    }

    @Test
    public void positionSmsAreLimited() {
        engine.onLocation(at(23.0, 90.0, 15));
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.confirmAll();
        for (int i = 1; i <= 40; i++) {
            phone.advance(6 * MINUTE);
            engine.onLocation(at(23.0 + i * 0.1, 90.0, 15));
            phone.confirmAll();
        }
        assertEquals(1 + SosEngine.MAX_LOCATION_UPDATES, phone.count("+8801", " at "));
    }

    // --- failures ---

    @Test
    public void failedAlertIsRetriedUntilItGoesOut() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.failAll();
        assertEquals(Delivery.RETRYING, phone.state.people.get(0).delivery);

        phone.advance(10 * SECOND);
        assertEquals(2, phone.count("+8801", "ALERT"));
        phone.failAll();
        phone.advance(30 * SECOND);
        assertEquals(3, phone.count("+8801", "ALERT"));
        phone.confirmAll();
        assertEquals(Delivery.SENT, phone.state.people.get(0).delivery);

        phone.advance(30 * MINUTE);
        assertEquals(3, phone.count("+8801", "ALERT"));
    }

    @Test
    public void oneFailingContactDoesNotHoldUpTheOthers() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.confirm("+8802");
        phone.fail("+8801");
        assertEquals(Delivery.RETRYING, phone.state.people.get(0).delivery);
        assertEquals(Delivery.SENT, phone.state.people.get(1).delivery);
        assertEquals(1, phone.state.alertedCount());
    }

    @Test
    public void withoutNetworkItWaitsAndSendsSoonAfterTheNetworkReturns() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.hasService = false;
        phone.failAll();
        phone.advance(3 * MINUTE);
        assertEquals("no attempts are wasted", 1, phone.count("+8801", "ALERT"));

        phone.hasService = true;
        phone.advance(10 * SECOND);
        assertEquals(2, phone.count("+8801", "ALERT"));
    }

    @Test
    public void wrongNetworkReadingCannotBlockRetriesForever() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.hasService = false;
        phone.failAll();
        phone.advance(6 * MINUTE);
        assertEquals(2, phone.count("+8801", "ALERT"));
    }

    @Test
    public void retriedAlertCarriesTheLiveLinkSoNoFollowUpIsNeeded() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.failAll();
        engine.onLiveLinkReady(LINK);
        phone.advance(10 * SECOND);
        phone.confirmAll();
        phone.advance(MINUTE);
        assertEquals(1, phone.count("+8801", LINK));
        assertEquals(2, phone.count("+8801", ""));
    }

    @Test
    public void missingPermissionIsShownAndSendsOnceGranted() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.refuseAll();
        assertTrue(phone.state.needsSmsPermission());
        phone.advance(30 * MINUTE);
        assertEquals("pointless to retry", 1, phone.count("+8801", "ALERT"));

        engine.retryNow();
        assertFalse(phone.state.needsSmsPermission());
        assertEquals(2, phone.count("+8801", "ALERT"));
    }

    @Test
    public void messageWithoutAnyResultCountsAsFailed() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.advance(SosEngine.SEND_TIMEOUT_MS + 10 * SECOND);
        assertEquals(2, phone.count("+8801", "ALERT"));
    }

    @Test
    public void lateSuccessCancelsTheRetry() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.advance(SosEngine.SEND_TIMEOUT_MS);
        assertEquals(Delivery.RETRYING, phone.state.people.get(0).delivery);
        phone.confirmAll();
        phone.advance(5 * MINUTE);
        assertEquals(1, phone.count("+8801", "ALERT"));
        assertEquals(Delivery.SENT, phone.state.people.get(0).delivery);
    }

    @Test
    public void deliveryReportIsShown() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        int token = phone.sms.get(0).token;
        engine.onSmsSent(token);
        engine.onSmsDelivered(token);
        assertEquals(Delivery.DELIVERED, phone.state.people.get(0).delivery);
    }

    @Test
    public void stopEndsEverything() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        int token = phone.sms.get(0).token;
        phone.failAll();
        engine.stop();
        assertEquals(Phase.IDLE, phone.state.phase);

        engine.onSmsSent(token);
        engine.onLiveLinkReady(LINK);
        phone.advance(30 * MINUTE);
        assertEquals(2, phone.sms.size());
        assertEquals(0, phone.timers.size());
    }

    @Test
    public void noContactsStillRunsSoTheLinkCanBeShared() {
        engine.trigger(SosTrigger.BUTTON, new SosProfile("Munna", "", new ArrayList<Contact>(), 0));
        engine.onLiveLinkReady(LINK);
        assertEquals(Phase.ACTIVE, engine.phase());
        assertTrue(phone.state.shareText.contains(LINK));
    }

    // --- after Android killed the app ---

    @Test
    public void nothingToSaveWhenIdle() {
        assertNull(engine.save());
    }

    @Test
    public void interruptedCountdownContinues() {
        engine.trigger(SosTrigger.SHAKE, profile(10));
        phone.advance(4 * SECOND);
        SosEngine.Saved saved = engine.save();

        FakePhone restarted = new FakePhone();
        restarted.now = phone.now + 2 * SECOND;
        SosEngine second = new SosEngine(restarted, TEXTS);
        second.resume(saved);
        assertEquals(Phase.COUNTDOWN, second.phase());
        assertEquals(4, restarted.state.secondsLeft);
        restarted.advance(4 * SECOND);
        assertEquals(2, restarted.sms.size());
    }

    @Test
    public void countdownThatRanOutWhileTheAppWasDeadSendsAtOnce() {
        engine.trigger(SosTrigger.SHAKE, profile(10));
        SosEngine.Saved saved = engine.save();
        FakePhone restarted = new FakePhone();
        restarted.now = phone.now + 20 * SECOND;
        new SosEngine(restarted, TEXTS).resume(saved);
        assertEquals(2, restarted.sms.size());
    }

    @Test
    public void resumedSosAlertsOnlyThoseNotYetReached() {
        engine.trigger(SosTrigger.BUTTON, profile(0));
        phone.confirm("+8801");
        phone.fail("+8802");
        SosEngine.Saved saved = engine.save();

        FakePhone restarted = new FakePhone();
        restarted.now = phone.now + 5 * SECOND;
        new SosEngine(restarted, TEXTS).resume(saved);
        assertEquals(Arrays.asList("+8802"), restarted.phones());
        assertEquals("re-opens the same live link", 1, restarted.liveLinkRequests);
    }

    // --- helpers ---

    private static SosProfile profile(int countdown) {
        return new SosProfile("Munna", "Save me", Arrays.asList(
                new Contact("Ma", "+8801"), new Contact("Rahim", "+8802")), countdown);
    }

    private SosLocation at(double lat, double lon, float accuracy) {
        return new SosLocation(lat, lon, accuracy, phone.now);
    }

    private static final class Sms {
        final int token;
        final String phone;
        final String text;
        boolean answered;

        Sms(int token, String phone, String text) {
            this.token = token;
            this.phone = phone;
            this.text = text;
        }
    }

    private static final class Timer {
        final Runnable task;
        final long at;

        Timer(Runnable task, long at) {
            this.task = task;
            this.at = at;
        }
    }

    /** A phone with a clock that only moves when told to. */
    private final class FakePhone implements SosEngine.Host {
        long now = 1_800_000_000_000L;
        boolean hasService = true;
        int liveLinkRequests;
        SosState state = SosState.IDLE;
        final List<Sms> sms = new ArrayList<>();
        final List<Timer> timers = new ArrayList<>();

        void advance(long ms) {
            long end = now + ms;
            while (true) {
                Timer next = null;
                for (Timer t : timers) if (t.at <= end && (next == null || t.at < next.at)) next = t;
                if (next == null) break;
                timers.remove(next);
                now = next.at;
                next.task.run();
            }
            now = end;
        }

        void confirmAll() {
            for (Sms m : new ArrayList<>(sms)) answer(m, 0);
        }

        void failAll() {
            for (Sms m : new ArrayList<>(sms)) answer(m, 1);
        }

        void refuseAll() {
            for (Sms m : new ArrayList<>(sms)) answer(m, 2);
        }

        void confirm(String to) {
            for (Sms m : new ArrayList<>(sms)) if (m.phone.equals(to)) answer(m, 0);
        }

        void fail(String to) {
            for (Sms m : new ArrayList<>(sms)) if (m.phone.equals(to)) answer(m, 1);
        }

        private void answer(Sms m, int result) {
            if (m.answered) return;
            m.answered = true;
            if (result == 0) engine.onSmsSent(m.token);
            else engine.onSmsFailed(m.token, result == 2);
        }

        List<String> phones() {
            List<String> phones = new ArrayList<>();
            for (Sms m : sms) phones.add(m.phone);
            return phones;
        }

        int count(String to, String containing) {
            int count = 0;
            for (Sms m : sms) if (m.phone.equals(to) && m.text.contains(containing)) count++;
            return count;
        }

        @Override public long now() { return now; }

        @Override public void schedule(Runnable task, long delayMs) { timers.add(new Timer(task, now + delayMs)); }

        @Override public void unschedule(Runnable task) { timers.removeIf(t -> t.task == task); }

        @Override public void sendSms(int token, String to, String text) { sms.add(new Sms(token, to, text)); }

        @Override public boolean hasMobileService() { return hasService; }

        @Override public int batteryPercent() { return 45; }

        @Override public void openLiveLink() { liveLinkRequests++; }

        @Override public void onChanged(SosState newState) { state = newState; }
    }
}
