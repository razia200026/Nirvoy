package com.example.safetyapp.sos;

import java.util.Collections;
import java.util.List;

/** A read-only picture of the running SOS, for the screen and the notification. */
public final class SosState {

    public enum Phase { IDLE, COUNTDOWN, ACTIVE }

    public enum Delivery { WAITING, SENDING, SENT, DELIVERED, RETRYING, NO_PERMISSION }

    public enum LiveLink { OFF, CONNECTING, ON, FAILED }

    public static final class Person {
        public final String name;
        public final Delivery delivery;

        Person(String name, Delivery delivery) {
            this.name = name;
            this.delivery = delivery;
        }
    }

    public static final SosState IDLE = new SosState(0, Phase.IDLE, null, 0,
            Collections.<Person>emptyList(), null, LiveLink.OFF, "");

    /** Identifies one SOS: the time it was triggered. */
    public final long id;
    public final Phase phase;
    public final SosTrigger trigger;
    public final int secondsLeft;
    public final List<Person> people;
    public final SosLocation location;
    public final LiveLink liveLink;
    /** The alert as it would be written now, for sharing through other apps. */
    public final String shareText;

    SosState(long id, Phase phase, SosTrigger trigger, int secondsLeft, List<Person> people,
             SosLocation location, LiveLink liveLink, String shareText) {
        this.id = id;
        this.phase = phase;
        this.trigger = trigger;
        this.secondsLeft = secondsLeft;
        this.people = Collections.unmodifiableList(people);
        this.location = location;
        this.liveLink = liveLink;
        this.shareText = shareText;
    }

    /** How many contacts' phones or networks have accepted the alert. */
    public int alertedCount() {
        int count = 0;
        for (Person person : people) {
            if (person.delivery == Delivery.SENT || person.delivery == Delivery.DELIVERED) count++;
        }
        return count;
    }

    public boolean needsSmsPermission() {
        for (Person person : people) {
            if (person.delivery == Delivery.NO_PERMISSION) return true;
        }
        return false;
    }
}
