package com.example.safetyapp.sos;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** A read-only picture of the running SOS, for the screen and the notification. */
public final class SosState {

    public enum Phase { IDLE, COUNTDOWN, ACTIVE }

    public enum Delivery { WAITING, SENDING, SENT, DELIVERED, RETRYING, NO_PERMISSION }

    public enum LiveLink { OFF, CONNECTING, ON, FAILED }

    /** OFF means that the user does not want calls, or that Android does not allow them. */
    public enum CallStatus { OFF, WAITING, CALLING, STOPPED, DONE }

    public static final class Person {
        public final String name;
        public final String phone;
        public final Delivery delivery;
        /** How often this person has been called. */
        public final int calls;

        Person(String name, String phone, Delivery delivery, int calls) {
            this.name = name;
            this.phone = phone;
            this.delivery = delivery;
            this.calls = calls;
        }

        /** The network has accepted the alert, or this person's phone has already confirmed it. */
        public boolean isAlerted() {
            return delivery == Delivery.SENT || delivery == Delivery.DELIVERED;
        }
    }

    /** The calls to the contacts, one after another. */
    public static final class Calls {
        static final Calls NONE = new Calls(CallStatus.OFF, null, 0);

        public final CallStatus status;
        /** Who is being called or comes next. Null if nobody. */
        @Nullable
        public final String name;
        /** Until the next call. */
        public final int secondsLeft;

        Calls(CallStatus status, @Nullable String name, int secondsLeft) {
            this.status = status;
            this.name = name;
            this.secondsLeft = secondsLeft;
        }
    }

    public static final SosState IDLE = new SosState(0, Phase.IDLE, null, 0,
            Collections.<Person>emptyList(), Calls.NONE, null, null, LiveLink.OFF, "");

    /** Identifies one SOS: the time it was triggered. */
    public final long id;
    public final Phase phase;
    public final SosTrigger trigger;
    public final int secondsLeft;
    public final List<Person> people;
    public final Calls calls;
    @Nullable
    public final SosLocation location;
    /** The position in words. Null if it is not known, for example without internet. */
    @Nullable
    public final String address;
    public final LiveLink liveLink;
    /** The alert as it would be written now, for sharing through other apps. */
    public final String shareText;

    SosState(long id, Phase phase, SosTrigger trigger, int secondsLeft, List<Person> people, Calls calls,
             @Nullable SosLocation location, @Nullable String address, LiveLink liveLink, String shareText) {
        this.id = id;
        this.phase = phase;
        this.trigger = trigger;
        this.secondsLeft = secondsLeft;
        this.people = Collections.unmodifiableList(people);
        this.calls = calls;
        this.location = location;
        this.address = address;
        this.liveLink = liveLink;
        this.shareText = shareText;
    }

    public int alertedCount() {
        int count = 0;
        for (Person person : people) if (person.isAlerted()) count++;
        return count;
    }

    public boolean needsSmsPermission() {
        for (Person person : people) {
            if (person.delivery == Delivery.NO_PERMISSION) return true;
        }
        return false;
    }
}
