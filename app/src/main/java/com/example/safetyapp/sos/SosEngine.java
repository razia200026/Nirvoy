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
 * Runs one SOS from trigger to stop: countdown, first alert, follow-ups, retries and calls.
 *
 * Has no Android classes, so all of it is covered by unit tests. Not thread-safe: the service
 * calls it from the main thread only.
 *
 * The first alert never waits for the internet. The live link, the address and better positions
 * follow as separate messages, at most one in flight per contact.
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

        /** How long Android wants this message to wait, because many were sent already. 0 if it can go now. */
        long smsWaitMs(String text);

        boolean hasMobileService();

        /** 0 to 100, or -1 if unknown. */
        int batteryPercent();

        /**
         * Answer with onLiveLinkReady or onLiveLinkFailed.
         *
         * @param known   the newest position, so that the page does not start empty. Null if there is none.
         * @param address of that position, or null
         */
        void openLiveLink(SosLocation known, String address);

        /** Whether the contacts should be called without the user asking for it. */
        boolean wantsCalls();

        /** Whether Android allows calls. */
        boolean canCall();

        /** Starts a call in the phone app. */
        void placeCall(String phone);

        /** Whether any call is going on, even if it is still ringing. */
        boolean isInCall();

        void onChanged(SosState state);
    }

    /** Writes the messages, in the user's language. */
    public interface Texts {
        /**
         * The first message.
         *
         * @param to             null if it is not meant for one contact
         * @param location       null if unknown
         * @param batteryPercent -1 if unknown
         * @param liveUrl        null if there is no live link yet
         */
        String alert(SosProfile profile, Contact to, SosLocation location, long now, int batteryPercent,
                     String liveUrl);

        /** A follow-up with at least one of location, address and live link. The others are null. */
        String update(SosProfile profile, SosLocation location, String address, long now, String liveUrl);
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
        final int callsMade;
        final boolean callsStopped;

        Saved(long id, SosTrigger trigger, boolean active, long deadline, SosProfile profile,
              boolean[] alerted, boolean[] linked, int callsMade, boolean callsStopped) {
            this.id = id;
            this.trigger = trigger;
            this.active = active;
            this.deadline = deadline;
            this.profile = profile;
            this.alerted = alerted;
            this.linked = linked;
            this.callsMade = callsMade;
            this.callsStopped = callsStopped;
        }
    }

    private static final class Recipient {
        final Contact contact;
        boolean alerted;
        boolean delivered;
        boolean noPermission;
        boolean hasLiveLink;
        boolean hasAddress;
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
        final boolean withAddress;

        Outgoing(int token, Recipient to, boolean isAlert, SosLocation location, boolean withLiveLink,
                 boolean withAddress) {
            this.token = token;
            this.to = to;
            this.isAlert = isAlert;
            this.location = location;
            this.withLiveLink = withLiveLink;
            this.withAddress = withAddress;
        }
    }

    static final long[] RETRY_DELAYS_MS = {10_000, 30_000, 60_000, 120_000, 300_000};
    static final int MIN_VOICE_COUNTDOWN_SECONDS = 5;
    static final long SERVICE_CHECK_MS = 10_000;
    static final int MAX_SERVICE_CHECKS = 30;
    /** If the phone never reports a result, treat the message as failed after this long. */
    static final long SEND_TIMEOUT_MS = 90_000;
    /** How long a position waits for the live link, so that both fit in one message. */
    static final long LINK_GRACE_MS = 15_000;
    /** How long a follow-up waits for the address of a new position, for the same reason. */
    static final long ADDRESS_GRACE_MS = 5_000;
    /** Further away from the place it was found for, an address would mislead. */
    static final int ADDRESS_VALID_METERS = 200;
    /** Without internet, keep contacts posted by SMS when the user has moved. */
    static final long LOCATION_UPDATE_INTERVAL_MS = 5 * 60_000;
    static final int LOCATION_UPDATE_DISTANCE_METERS = 300;
    static final int MAX_LOCATION_UPDATES = 12;

    private final Host host;
    private final Texts texts;
    private final List<Recipient> recipients = new ArrayList<>();
    private final Map<Integer, Outgoing> outgoing = new HashMap<>();
    private final Runnable tick = this::onTick;
    private final Runnable graceOver = this::onGraceOver;
    private final Runnable roomAgain = this::onRoomAgain;
    private final CallChain calls;

    private Phase phase = Phase.IDLE;
    private long id;
    private SosTrigger trigger;
    private SosProfile profile;
    private long deadline;
    private int secondsLeft;
    private SosLocation location;
    private String address;
    private SosLocation addressPlace;
    private long addressDeadline;
    private LiveLink liveLink = LiveLink.OFF;
    private String liveUrl;
    private long activatedAt;
    private long livePositionAt;
    private int lastToken;
    private boolean isWaitingForRoom;

    public SosEngine(Host host, Texts texts) {
        this.host = host;
        this.texts = texts;
        calls = new CallChain(host, this::publish);
    }

    public Phase phase() {
        return phase;
    }

    /** Starts the countdown. Ignored while an SOS is already running. */
    public void trigger(SosTrigger source, SosProfile userProfile) {
        if (phase != Phase.IDLE) return;
        begin(host.now(), source, userProfile);
        if (countdownSeconds() > 0) countDown(countdownSeconds());
        else activate(0);
    }

    /** A film can call for help too. So after a call, there is always time to cancel. */
    private int countdownSeconds() {
        return trigger == SosTrigger.VOICE ? Math.max(MIN_VOICE_COUNTDOWN_SECONDS, profile.countdownSeconds)
                : profile.countdownSeconds;
    }

    public void sendNow() {
        if (phase == Phase.COUNTDOWN) activate(0);
    }

    /** Calls off an SOS that has not been sent yet. */
    public void cancel() {
        if (phase == Phase.COUNTDOWN) end();
    }

    /** Ends an SOS that has been sent. */
    public void stop() {
        if (phase == Phase.ACTIVE) end();
    }

    /** Everyone who has the alert or may just be getting it. They should hear when it is over. */
    public List<Contact> reached() {
        List<Contact> reached = new ArrayList<>();
        for (Recipient r : recipients) if (r.alerted || r.inFlight != null) reached.add(r.contact);
        return reached;
    }

    public void stopCalls() {
        if (phase != Phase.ACTIVE) return;
        calls.stop();
        publish();
    }

    public void resumeCalls() {
        if (phase != Phase.ACTIVE) return;
        calls.resume();
        publish();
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
        boolean isFirst = location == null;
        location = fix;
        if (phase == Phase.IDLE) return;
        if (isFirst) expectAddress();
        pumpAll();
        publish();
    }

    /** @param words null if there is no address for this place */
    public void onAddress(SosLocation place, String words) {
        addressDeadline = 0;
        if (words != null) {
            address = words;
            addressPlace = place;
        }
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
        if (message.withAddress) r.hasAddress = true;
        if (message.location != null) {
            r.sentLocation = message.location;
            r.sentLocationAt = host.now();
            if (!message.isAlert) r.locationUpdates++;
        }
        pumpAll();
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
        return new Saved(id, trigger, phase == Phase.ACTIVE, deadline, profile, alerted, linked,
                calls.made(), calls.status() == SosState.CallStatus.STOPPED);
    }

    /** Carries on with an SOS that was interrupted because Android killed the app. */
    public void resume(Saved saved) {
        if (phase != Phase.IDLE) return;
        begin(saved.id, saved.trigger, saved.profile);
        for (int i = 0; i < recipients.size(); i++) {
            recipients.get(i).alerted = saved.alerted[i];
            recipients.get(i).hasLiveLink = saved.linked[i];
            recipients.get(i).hasAddress = saved.linked[i];
        }
        long left = (saved.deadline - host.now() + 999) / 1000;
        if (!saved.active && left > 0) {
            countDown((int) Math.min(left, countdownSeconds()));
        } else {
            activate(saved.callsMade);
            if (saved.callsStopped) stopCalls();
        }
    }

    public SosState state() {
        if (phase == Phase.IDLE) return SosState.IDLE;
        List<SosState.Person> people = new ArrayList<>();
        for (int i = 0; i < recipients.size(); i++) {
            Recipient r = recipients.get(i);
            people.add(new SosState.Person(r.contact.getName(), r.contact.getPhone(), deliveryOf(r),
                    calls.callsTo(i)));
        }
        Contact called = calls.current();
        String shareText = texts.alert(profile, null, location, host.now(), host.batteryPercent(), liveUrl);
        return new SosState(id, phase, trigger, secondsLeft, people,
                new SosState.Calls(calls.status(), called == null ? null : called.getName(), calls.secondsLeft()),
                location, address(), liveLink, shareText);
    }

    private void begin(long id, SosTrigger trigger, SosProfile profile) {
        this.id = id;
        this.trigger = trigger;
        this.profile = profile;
        liveLink = LiveLink.OFF;
        liveUrl = null;
        livePositionAt = 0;
        for (Contact contact : profile.contacts) recipients.add(new Recipient(contact));
        if (location != null && address() == null) expectAddress();
    }

    private void expectAddress() {
        addressDeadline = host.now() + ADDRESS_GRACE_MS;
        host.schedule(graceOver, ADDRESS_GRACE_MS);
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
            activate(0);
        } else {
            host.schedule(tick, 1000);
            publish();
        }
    }

    private void activate(int callsMade) {
        host.unschedule(tick);
        phase = Phase.ACTIVE;
        secondsLeft = 0;
        activatedAt = host.now();
        liveLink = LiveLink.CONNECTING;
        pumpAll(); // Before anything else, so nothing below can hold up the alert.
        host.openLiveLink(location, address());
        host.schedule(graceOver, LINK_GRACE_MS);
        calls.start(profile.contacts, callsMade);
        publish();
    }

    private void end() {
        host.unschedule(tick);
        host.unschedule(graceOver);
        host.unschedule(roomAgain);
        isWaitingForRoom = false;
        calls.reset();
        for (Recipient r : recipients) clearTimer(r);
        recipients.clear();
        outgoing.clear();
        phase = Phase.IDLE;
        publish();
    }

    private void onGraceOver() {
        pumpAll();
        publish();
    }

    private void onRoomAgain() {
        isWaitingForRoom = false;
        pumpAll();
        publish();
    }

    /** Those without an alert come first, in case there is not enough room for all. */
    private void pumpAll() {
        for (Recipient r : recipients) if (!r.alerted) pump(r);
        for (Recipient r : recipients) if (r.alerted) pump(r);
    }

    /** Sends whatever this person should have next, if anything. */
    private void pump(Recipient r) {
        if (phase != Phase.ACTIVE || r.inFlight != null || r.timer != null || r.noPermission) return;
        long now = host.now();
        boolean isFresh = location != null && location.isFresh(now);
        if (!r.alerted) {
            String text = texts.alert(profile, r.contact, location, now, host.batteryPercent(), liveUrl);
            send(r, text, new Outgoing(++lastToken, r, true, isFresh ? location : null, liveUrl != null, false));
            return;
        }
        if (now < addressDeadline) return; // It should come any moment, and then all fits in one message.
        String place = address();
        boolean sendLink = liveUrl != null && !r.hasLiveLink;
        boolean sendLocation = isFresh && wantsLocation(r, now);
        boolean sendAddress = place != null && !r.hasAddress && !isLinkExpected(now);
        if (!sendLink && !sendLocation && !sendAddress) return;
        String text = texts.update(profile, sendLocation ? location : null, place, now, sendLink ? liveUrl : null);
        send(r, text, new Outgoing(++lastToken, r, false, sendLocation ? location : null, sendLink, place != null));
    }

    private boolean isLinkExpected(long now) {
        return liveLink == LiveLink.CONNECTING && now - activatedAt < LINK_GRACE_MS;
    }

    /** Null if unknown, or known only for another place. */
    private String address() {
        boolean isHere = location != null && addressPlace != null
                && location.distanceTo(addressPlace) <= ADDRESS_VALID_METERS;
        return isHere ? address : null;
    }

    private boolean wantsLocation(Recipient r, long now) {
        if (r.sentLocation == null) return !isLinkExpected(now);
        // From here on SMS is only the stand-in for a live page that is not being updated.
        return now - livePositionAt >= LOCATION_UPDATE_INTERVAL_MS
                && now - r.sentLocationAt >= LOCATION_UPDATE_INTERVAL_MS
                && r.locationUpdates < MAX_LOCATION_UPDATES
                && location.distanceTo(r.sentLocation)
                        >= Math.max(LOCATION_UPDATE_DISTANCE_METERS, location.accuracyMeters);
    }

    private void send(Recipient r, String text, Outgoing message) {
        if (isWaitingForRoom) return;
        long wait = host.smsWaitMs(text);
        if (wait > 0) { // Then nobody else may take the room that this message is waiting for.
            isWaitingForRoom = true;
            host.schedule(roomAgain, wait);
            return;
        }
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
        pumpAll();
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
