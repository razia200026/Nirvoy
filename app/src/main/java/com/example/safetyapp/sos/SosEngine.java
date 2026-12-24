package com.example.safetyapp.sos;

import com.example.safetyapp.Contact;
import com.example.safetyapp.sos.SosState.Delivery;
import com.example.safetyapp.sos.SosState.LiveLink;
import com.example.safetyapp.sos.SosState.Phase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs one SOS from trigger to stop: countdown, first alert, follow-ups and retries.
 *
 * Has no Android classes, so all of it is covered by unit tests. Not thread-safe: the service
 * calls it from the main thread only.
 *
 * The first alert never waits for the internet. The live link and better positions follow as
 * separate messages, at most one in flight per contact.
 */
public final class SosEngine {

    /** What the engine needs from the phone. Results must arrive later, never during the call. */
    public interface Host {
        /** Wall-clock time in ms. */
        long now();

        void schedule(Runnable task, long delayMs);

        void unschedule(Runnable task);

        /** Answer with onSmsSent or onSmsFailed. */
        void sendSms(int token, String phone, String text);

        boolean hasMobileService();

        /** 0 to 100, or -1 if unknown. */
        int batteryPercent();

        /** Answer with onLiveLinkReady or onLiveLinkFailed. */
        void openLiveLink();

        void onChanged(SosState state);
    }

    /** Writes the messages, in the user's language. */
    public interface Texts {
        /** The first message. Location and live link may be null, battery may be -1. */
        String alert(SosProfile profile, SosLocation location, long now, int batteryPercent, String liveUrl);

        /** A follow-up with the live link, a new position, or both. */
        String update(SosProfile profile, SosLocation location, long now, String liveUrl);
    }

    /** What must survive if Android kills the app in the middle of an SOS. */
    public static final class Saved {
        final long id;
        final SosTrigger trigger;
        final boolean active;
        final long deadline;
        final SosProfile profile;
        /** Per contact, in the order of {@code profile.contacts}. */
        final boolean[] alerted;
        final boolean[] linked;

        Saved(long id, SosTrigger trigger, boolean active, long deadline, SosProfile profile,
              boolean[] alerted, boolean[] linked) {
            this.id = id;
            this.trigger = trigger;
            this.active = active;
            this.deadline = deadline;
            this.profile = profile;
            this.alerted = alerted;
            this.linked = linked;
        }
    }

    private static final class Recipient {
        final Contact contact;
        boolean alerted;
        boolean delivered;
        boolean noPermission;
        boolean hasLiveLink;
        /** The last up-to-date position this person was sent. */
        SosLocation sentLocation;
        long sentLocationAt;
        int locationUpdates;
        int failures;
        int serviceChecks;
        Outgoing inFlight;
        /** Time limit of the message in flight or, when there is none, the next retry. */
        Runnable timer;

        Recipient(Contact contact) {
            this.contact = contact;
        }
    }

    private static final class Outgoing {
        final int token;
        final Recipient to;
        final boolean isAlert;
        final SosLocation location;
        final boolean withLiveLink;

        Outgoing(int token, Recipient to, boolean isAlert, SosLocation location, boolean withLiveLink) {
            this.token = token;
            this.to = to;
            this.isAlert = isAlert;
            this.location = location;
            this.withLiveLink = withLiveLink;
        }
    }

    static final long[] RETRY_DELAYS_MS = {10_000, 30_000, 60_000, 120_000, 300_000};
    static final long SERVICE_CHECK_MS = 10_000;
    static final int MAX_SERVICE_CHECKS = 30;
    /** If the phone never reports a result, treat the message as failed after this long. */
    static final long SEND_TIMEOUT_MS = 90_000;
    /** How long a position waits for the live link, so that both fit in one message. */
    static final long LINK_GRACE_MS = 15_000;
    /** Without internet, keep contacts posted by SMS when the user has moved. */
    static final long LOCATION_UPDATE_INTERVAL_MS = 5 * 60_000;
    static final int LOCATION_UPDATE_DISTANCE_METERS = 300;
    static final int MAX_LOCATION_UPDATES = 12;

    private final Host host;
    private final Texts texts;
    private final List<Recipient> recipients = new ArrayList<>();
    private final Map<Integer, Outgoing> outgoing = new HashMap<>();
    private final Runnable tick = this::onTick;
    private final Runnable linkGraceOver = this::onLinkGraceOver;

    private Phase phase = Phase.IDLE;
    private long id;
    private SosTrigger trigger;
    private SosProfile profile;
    private long deadline;
    private int secondsLeft;
    private SosLocation location;
    private LiveLink liveLink = LiveLink.OFF;
    private String liveUrl;
    private long activatedAt;
    private long livePositionAt;
    private int lastToken;

    public SosEngine(Host host, Texts texts) {
        this.host = host;
        this.texts = texts;
    }

    public Phase phase() {
        return phase;
    }

    /** Starts the countdown. Ignored while an SOS is already running. */
    public void trigger(SosTrigger source, SosProfile userProfile) {
        if (phase != Phase.IDLE) return;
        begin(host.now(), source, userProfile);
        if (userProfile.countdownSeconds > 0) countDown(userProfile.countdownSeconds);
        else activate();
    }

    public void sendNow() {
        if (phase == Phase.COUNTDOWN) activate();
    }

    /** Calls off an SOS that has not been sent yet. */
    public void cancel() {
        if (phase == Phase.COUNTDOWN) end();
    }

    /** Ends an SOS that has been sent. */
    public void stop() {
        if (phase == Phase.ACTIVE) end();
    }

    /** Tries every unsent message again now, for example after the SMS permission was granted. */
    public void retryNow() {
        if (phase != Phase.ACTIVE) return;
        for (Recipient r : recipients) {
            r.noPermission = false;
            if (r.inFlight == null) clearTimer(r);
        }
        pumpAll();
        publish();
    }

    /** Accepted at any time, so a position known before the SOS can go into the first alert. */
    public void onLocation(SosLocation fix) {
        if (!fix.shouldReplace(location)) return;
        location = fix;
        if (phase == Phase.IDLE) return;
        pumpAll();
        publish();
    }

    public void onLiveLinkReady(String url) {
        if (phase != Phase.ACTIVE) return;
        liveUrl = url;
        liveLink = LiveLink.ON;
        pumpAll();
        publish();
    }

    public void onLiveLinkFailed() {
        if (phase != Phase.ACTIVE) return;
        liveLink = LiveLink.FAILED;
        pumpAll();
        publish();
    }

    /** A position reached the live page, so contacts do not need it by SMS as well. */
    public void onLivePosition() {
        livePositionAt = host.now();
    }

    public void onSmsSent(int token) {
        Outgoing message = outgoing.get(token);
        if (message == null) return; // Belongs to an SOS that has ended.
        Recipient r = message.to;
        // A message we had given up on may still go out late. Then its retry is not needed.
        if (r.inFlight == message) r.inFlight = null;
        if (r.inFlight == null) clearTimer(r);
        r.failures = 0;
        if (message.isAlert) r.alerted = true;
        if (message.withLiveLink) r.hasLiveLink = true;
        if (message.location != null) {
            r.sentLocation = message.location;
            r.sentLocationAt = host.now();
            if (!message.isAlert) r.locationUpdates++;
        }
        pump(r);
        publish();
    }

    public void onSmsDelivered(int token) {
        Outgoing message = outgoing.get(token);
        if (message == null || !message.isAlert) return;
        message.to.delivered = true;
        publish();
    }

    public void onSmsFailed(int token, boolean noPermission) {
        Outgoing message = outgoing.get(token);
        if (message == null || message.to.inFlight != message) return;
        Recipient r = message.to;
        r.inFlight = null;
        clearTimer(r);
        if (noPermission) {
            r.noPermission = true;
        } else {
            long delay = RETRY_DELAYS_MS[Math.min(r.failures, RETRY_DELAYS_MS.length - 1)];
            r.failures++;
            r.serviceChecks = 0;
            setTimer(r, delay, () -> retry(r));
        }
        publish();
    }

    /** Null when no SOS is running. */
    public Saved save() {
        if (phase == Phase.IDLE) return null;
        boolean[] alerted = new boolean[recipients.size()];
        boolean[] linked = new boolean[recipients.size()];
        for (int i = 0; i < alerted.length; i++) {
            alerted[i] = recipients.get(i).alerted;
            linked[i] = recipients.get(i).hasLiveLink;
        }
        return new Saved(id, trigger, phase == Phase.ACTIVE, deadline, profile, alerted, linked);
    }

    /** Carries on with an SOS that was interrupted because Android killed the app. */
    public void resume(Saved saved) {
        if (phase != Phase.IDLE) return;
        begin(saved.id, saved.trigger, saved.profile);
        for (int i = 0; i < recipients.size(); i++) {
            recipients.get(i).alerted = saved.alerted[i];
            recipients.get(i).hasLiveLink = saved.linked[i];
        }
        long left = (saved.deadline - host.now() + 999) / 1000;
        if (!saved.active && left > 0) {
            countDown((int) Math.min(left, profile.countdownSeconds));
        } else {
            activate();
        }
    }

    public SosState state() {
        if (phase == Phase.IDLE) return SosState.IDLE;
        List<SosState.Person> people = new ArrayList<>();
        for (Recipient r : recipients) {
            people.add(new SosState.Person(r.contact.getName(), deliveryOf(r)));
        }
        String shareText = texts.alert(profile, location, host.now(), host.batteryPercent(), liveUrl);
        return new SosState(id, phase, trigger, secondsLeft, people, location, liveLink, shareText);
    }

    private void begin(long id, SosTrigger trigger, SosProfile profile) {
        this.id = id;
        this.trigger = trigger;
        this.profile = profile;
        liveLink = LiveLink.OFF;
        liveUrl = null;
        livePositionAt = 0;
        for (Contact contact : profile.contacts) recipients.add(new Recipient(contact));
    }

    private void countDown(int seconds) {
        phase = Phase.COUNTDOWN;
        secondsLeft = seconds;
        deadline = host.now() + seconds * 1000L;
        host.schedule(tick, 1000);
        publish();
    }

    private void onTick() {
        secondsLeft--;
        if (secondsLeft <= 0) {
            activate();
        } else {
            host.schedule(tick, 1000);
            publish();
        }
    }

    private void activate() {
        host.unschedule(tick);
        phase = Phase.ACTIVE;
        secondsLeft = 0;
        activatedAt = host.now();
        liveLink = LiveLink.CONNECTING;
        pumpAll(); // Before anything else, so nothing below can hold up the alert.
        host.openLiveLink();
        host.schedule(linkGraceOver, LINK_GRACE_MS);
        publish();
    }

    private void end() {
        host.unschedule(tick);
        host.unschedule(linkGraceOver);
        for (Recipient r : recipients) clearTimer(r);
        recipients.clear();
        outgoing.clear();
        phase = Phase.IDLE;
        publish();
    }

    private void onLinkGraceOver() {
        pumpAll();
        publish();
    }

    private void pumpAll() {
        for (Recipient r : recipients) pump(r);
    }

    /** Sends whatever this person should have next, if anything. */
    private void pump(Recipient r) {
        if (phase != Phase.ACTIVE || r.inFlight != null || r.timer != null || r.noPermission) return;
        long now = host.now();
        boolean isFresh = location != null && location.isFresh(now);
        boolean sendLink = liveUrl != null && !r.hasLiveLink;
        if (!r.alerted) {
            String text = texts.alert(profile, location, now, host.batteryPercent(), liveUrl);
            send(r, text, new Outgoing(++lastToken, r, true, isFresh ? location : null, sendLink));
            return;
        }
        boolean sendLocation = isFresh && wantsLocation(r, now);
        if (!sendLink && !sendLocation) return;
        String text = texts.update(profile, sendLocation ? location : null, now, sendLink ? liveUrl : null);
        send(r, text, new Outgoing(++lastToken, r, false, sendLocation ? location : null, sendLink));
    }

    private boolean wantsLocation(Recipient r, long now) {
        if (r.sentLocation == null) {
            return liveLink != LiveLink.CONNECTING || now - activatedAt >= LINK_GRACE_MS;
        }
        // From here on SMS is only the stand-in for a live page that is not being updated.
        return now - livePositionAt >= LOCATION_UPDATE_INTERVAL_MS
                && now - r.sentLocationAt >= LOCATION_UPDATE_INTERVAL_MS
                && r.locationUpdates < MAX_LOCATION_UPDATES
                && location.distanceTo(r.sentLocation)
                        >= Math.max(LOCATION_UPDATE_DISTANCE_METERS, location.accuracyMeters);
    }

    private void send(Recipient r, String text, Outgoing message) {
        outgoing.put(message.token, message);
        r.inFlight = message;
        setTimer(r, SEND_TIMEOUT_MS, () -> onSmsFailed(message.token, false));
        host.sendSms(message.token, r.contact.getPhone(), text);
    }

    private void retry(Recipient r) {
        r.timer = null;
        // Failed attempts count toward Android's SMS limit per app, so without a network it is
        // better to wait for one. The cap is there because the check can be wrong on some phones.
        if (!host.hasMobileService() && r.serviceChecks < MAX_SERVICE_CHECKS) {
            r.serviceChecks++;
            setTimer(r, SERVICE_CHECK_MS, () -> retry(r));
            return;
        }
        pump(r);
        publish();
    }

    private void setTimer(Recipient r, long delayMs, Runnable task) {
        r.timer = task;
        host.schedule(task, delayMs);
    }

    private void clearTimer(Recipient r) {
        if (r.timer != null) host.unschedule(r.timer);
        r.timer = null;
    }

    private static Delivery deliveryOf(Recipient r) {
        if (r.delivered) return Delivery.DELIVERED;
        if (r.alerted) return Delivery.SENT;
        if (r.noPermission) return Delivery.NO_PERMISSION;
        if (r.failures > 0) return Delivery.RETRYING;
        return r.inFlight != null ? Delivery.SENDING : Delivery.WAITING;
    }

    private void publish() {
        host.onChanged(state());
    }
}
