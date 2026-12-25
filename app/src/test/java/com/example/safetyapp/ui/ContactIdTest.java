package com.example.safetyapp.ui;

import static org.junit.Assert.assertEquals;

import com.example.safetyapp.Contact;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** The IDs decide who is alerted and called first. */
public class ContactIdTest {

    @Test
    public void aNewContactComesLast() {
        assertEquals("c00", newIdWith());
        assertEquals("c01", newIdWith("c00"));
        assertEquals("c08", newIdWith("c00", "c07", "c03"));
        assertEquals("IDs of earlier versions come before all of these", "c00", newIdWith("-OaBcDeF"));
    }

    @Test
    public void afterTheLastIdTheFirstFreeOneIsUsed() {
        assertEquals("c00", newIdWith("c98", "c99"));
        assertEquals("c02", newIdWith("c00", "c01", "c03", "c99"));
    }

    private static String newIdWith(String... taken) {
        List<Contact> contacts = new ArrayList<>();
        for (String id : taken) {
            Contact contact = new Contact("Somebody", "+8801711111111");
            contact.setId(id);
            contacts.add(contact);
        }
        return ContactsFragment.newId(contacts);
    }
}
