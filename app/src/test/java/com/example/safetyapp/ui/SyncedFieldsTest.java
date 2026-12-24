package com.example.safetyapp.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.os.Bundle;
import android.widget.EditText;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Collections;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class SyncedFieldsTest {

    private EditText name;
    private EditText address;
    private SyncedFields fields;

    @Before
    public void setUp() {
        name = new EditText(RuntimeEnvironment.getApplication());
        address = new EditText(RuntimeEnvironment.getApplication());
        fields = withFields();
    }

    @Test
    public void newerValuesAreShown() {
        fields.onStored("name", "Munna");
        fields.onStored("name", "Munna K.");
        assertEquals("Munna K.", name.getText().toString());
        assertTrue(fields.changes().isEmpty());
    }

    @Test
    public void onlyWhatTheUserChangedIsWritten() {
        fields.onStored("name", "Munna");
        fields.onStored("address", "Dhaka");
        address.setText("Khulna");
        fields.onStored("name", "Munna K."); // Both were changed on another phone.
        fields.onStored("address", "Sylhet");
        assertEquals("Khulna", address.getText().toString());
        assertEquals(Collections.singletonMap("address", "Khulna"), fields.changes());
    }

    @Test
    public void emptiedFieldIsRemoved() {
        fields.onStored("address", "Dhaka");
        address.setText("");
        assertEquals(Collections.singletonMap("address", null), fields.changes());
    }

    @Test
    public void turningThePhoneKeepsTheChanges() {
        fields.onStored("name", "Munna");
        fields.onStored("address", "Dhaka");
        address.setText("");
        turnPhone();
        fields.onStored("name", "Munna K.");
        fields.onStored("address", "Dhaka");
        assertEquals("Munna K.", name.getText().toString());
        assertEquals(Collections.singletonMap("address", null), fields.changes());
    }

    @Test
    public void turningThePhoneTooEarlyErasesNothing() {
        turnPhone(); // The stored values have not arrived yet.
        fields.onStored("name", "Munna");
        assertEquals("Munna", name.getText().toString());
        assertTrue(fields.changes().isEmpty());
    }

    private SyncedFields withFields() {
        SyncedFields result = new SyncedFields();
        result.add("name", name);
        result.add("address", address);
        return result;
    }

    /** Android puts back the texts by itself, so the fields can stay the same ones here. */
    private void turnPhone() {
        Bundle state = new Bundle();
        fields.saveState(state);
        fields = withFields();
        fields.restoreState(state);
    }
}
