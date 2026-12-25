package com.example.safetyapp.sos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.app.Application;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Which of the ten places on the server a live page gets. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class LivePlacesTest {

    private SosStore store;

    @Before
    public void setUp() {
        store = SosStore.get(RuntimeEnvironment.getApplication());
        store.setUser("user-1");
    }

    @After
    public void tearDown() {
        store.clear();
    }

    @Test
    public void pagesTakeTurns() {
        assertEquals(0, store.livePlaceFor("a"));
        for (int i = 0; i < 12; i++) store.setLivePage(store.livePlaceFor("page " + i), "page " + i);
        assertEquals("page 10", store.livePageIn(0));
        assertEquals("page 11", store.livePageIn(1));
        assertEquals("the oldest one", "page 2", store.livePageIn(store.livePlaceFor("page 12")));
    }

    @Test
    public void aPageThatIsOpenedAgainKeepsItsPlace() {
        for (int i = 0; i < 5; i++) store.setLivePage(store.livePlaceFor("page " + i), "page " + i);
        assertEquals(2, store.livePlaceFor("page 2"));
    }

    @Test
    public void theNextUserStartsWithoutPages() {
        store.setLivePage(3, "a");
        store.setUser("user-2");
        assertNull(store.livePageIn(3));
        assertEquals(0, store.livePlaceFor("b"));
    }

    @Test
    public void aFreePlaceIsBetterThanTheOldestPage() {
        assertEquals(0, LiveLocationSession.choosePlace(new long[10]));
        assertEquals(2, LiveLocationSession.choosePlace(new long[]{5, 3, 0, 4, 0, 6, 7, 8, 9, 10}));
        assertEquals(1, LiveLocationSession.choosePlace(new long[]{5, 3, 11, 4, 12, 6, 7, 8, 9, 10}));
    }
}
