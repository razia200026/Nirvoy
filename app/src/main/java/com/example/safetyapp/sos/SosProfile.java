package com.example.safetyapp.sos;

import com.example.safetyapp.Contact;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Everything an SOS needs to know about the user, read from the phone's own storage. */
public final class SosProfile {

    /** Used until the user picks another value, so an accidental trigger can be cancelled. */
    public static final int DEFAULT_COUNTDOWN_SECONDS = 10;
    public static final String DEFAULT_MESSAGE = "Help me!";

    public final String userName;
    public final String message;
    public final List<Contact> contacts;
    public final int countdownSeconds;

    public SosProfile(String userName, String message, List<Contact> contacts, int countdownSeconds) {
        this.userName = userName == null ? "" : userName.trim();
        this.message = message == null || message.trim().isEmpty() ? DEFAULT_MESSAGE : message.trim();
        this.contacts = Collections.unmodifiableList(new ArrayList<>(contacts));
        this.countdownSeconds = Math.max(0, countdownSeconds);
    }
}
