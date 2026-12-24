package com.example.safetyapp.sos;

import com.example.safetyapp.Contact;

import java.util.Collections;
import java.util.List;

/**
 * Calls the contacts one after another: an SMS is easily missed, a ringing phone is not.
 *
 * Android does not tell whether a call was answered, or only by a mailbox. So this goes on until the
 * user stops it, with at most two calls per contact: a phone set to silent often lets the second call
 * from the same number through.
 *
 * Part of the SOS engine and, like it, free of Android classes.
 */
final class CallChain {

    /** Lets the SMS and the live link go out first: on some networks a call blocks the internet. */
    static final int FIRST_DELAY_SECONDS = 15;
    static final int NEXT_DELAY_SECONDS = 10;
    static final int ROUNDS = 2;
    /** The phone needs a moment to report a new call. After this long, there is none. */
    static final int START_LIMIT_SECONDS = 10;
    /** The network check can be wrong on some phones, so after this long it is ignored. */
    static final int NO_SERVICE_LIMIT_SECONDS = 5 * 60;

    private final SosEngine.Host host;
    private final Runnable onChanged;
    private final Runnable tick = this::onTick;

    private List<Contact> contacts = Collections.emptyList();
    private SosState.CallStatus status = SosState.CallStatus.OFF;
    private int made;
    private int secondsLeft;
    private boolean wasInCall;
    /** Seconds in which the new call did not start, or in which there was no network for one. */
    private int waited;

    /** @param onChanged called whenever something the user can see is different */
    CallChain(SosEngine.Host host, Runnable onChanged) {
        this.host = host;
        this.onChanged = onChanged;
    }

    /** @param callsMade more than 0 if an interrupted SOS carries on */
    void start(List<Contact> people, int callsMade) {
        contacts = people;
        made = callsMade;
        if (!host.wantsCalls() || !host.canCall() || people.isEmpty()) return;
        if (made >= total()) status = SosState.CallStatus.DONE;
        else waitFor(FIRST_DELAY_SECONDS);
    }

    /** The user wants no more calls. One that is running can only be ended in the phone app. */
    void stop() {
        host.unschedule(tick);
        if (status != SosState.CallStatus.OFF) status = SosState.CallStatus.STOPPED;
    }

    /** The user wants the calls after all, now. */
    void resume() {
        if (status == SosState.CallStatus.WAITING || status == SosState.CallStatus.CALLING) return;
        if (!host.canCall() || contacts.isEmpty()) return;
        if (made >= total()) made = 0;
        waitFor(1);
    }

    /** The SOS is over. */
    void reset() {
        host.unschedule(tick);
        contacts = Collections.emptyList();
        status = SosState.CallStatus.OFF;
        made = 0;
    }

    SosState.CallStatus status() {
        return status;
    }

    int made() {
        return made;
    }

    int secondsLeft() {
        return secondsLeft;
    }

    /** How often this contact has been called, counting the call that is running. */
    int callsTo(int index) {
        return contacts.isEmpty() ? 0 : made / contacts.size() + (index < made % contacts.size() ? 1 : 0);
    }

    /** Who is being called or comes next. Null if nobody. */
    Contact current() {
        if (status == SosState.CallStatus.WAITING) return contacts.get(made % contacts.size());
        if (status == SosState.CallStatus.CALLING) return contacts.get((made - 1) % contacts.size());
        return null;
    }

    private int total() {
        return contacts.size() * ROUNDS;
    }

    private void waitFor(int seconds) {
        status = SosState.CallStatus.WAITING;
        secondsLeft = seconds;
        waited = 0;
        host.unschedule(tick);
        host.schedule(tick, 1000);
    }

    private void onTick() {
        if (status == SosState.CallStatus.CALLING) watchCall();
        else approachNextCall();
    }

    private void watchCall() {
        host.schedule(tick, 1000);
        if (host.isInCall()) {
            wasInCall = true;
            return;
        }
        if (!wasInCall && ++waited < START_LIMIT_SECONDS) return;
        if (made >= total()) {
            host.unschedule(tick);
            status = SosState.CallStatus.DONE;
        } else {
            waitFor(NEXT_DELAY_SECONDS);
        }
        onChanged.run();
    }

    private void approachNextCall() {
        host.schedule(tick, 1000);
        // Somebody calls back, or the user talks to the police. That must not be interrupted.
        if (host.isInCall()) {
            if (secondsLeft == NEXT_DELAY_SECONDS) return;
            secondsLeft = NEXT_DELAY_SECONDS;
        } else if (secondsLeft > 1) {
            secondsLeft--;
        } else if (host.hasMobileService() || ++waited > NO_SERVICE_LIMIT_SECONDS) {
            call(contacts.get(made % contacts.size()));
        } else {
            return; // No network at the moment.
        }
        onChanged.run();
    }

    private void call(Contact contact) {
        status = SosState.CallStatus.CALLING;
        made++;
        wasInCall = false;
        waited = 0;
        host.placeCall(contact.getPhone());
    }
}
