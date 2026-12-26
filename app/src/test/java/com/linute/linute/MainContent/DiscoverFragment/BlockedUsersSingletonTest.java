package com.linute.linute.MainContent.DiscoverFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONArray;
import org.json.JSONException;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.HashSet;

/** Runs with Android's own org.json, because the one from Maven reads some values differently. */
@RunWith(AndroidJUnit4.class)
public class BlockedUsersSingletonTest {

    private BlockedUsersSingleton mUsers;

    /** A fresh one each time, so that the tests don't share a list. */
    @Before
    public void setUp() throws Exception {
        Constructor<BlockedUsersSingleton> constructor = BlockedUsersSingleton.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        mUsers = constructor.newInstance();
    }

    @Test
    public void withoutAListFromTheServerNothingIsRemembered() {
        mUsers.add("1");
        mUsers.remove("1");

        assertFalse(mUsers.contains("1"));
        assertNull(mUsers.getBlockedList());
    }

    @Test
    public void joinsBothLists() throws Exception {
        mUsers.setBlockedList(new JSONArray("['1', '2']"), new JSONArray("['2', '3']"));

        assertEquals(new HashSet<>(Arrays.asList("1", "2", "3")), mUsers.getBlockedList());
        assertTrue(mUsers.contains("3"));
        assertFalse(mUsers.contains("4"));
    }

    @Test
    public void addsAndRemoves() throws Exception {
        mUsers.setBlockedList(new JSONArray(), new JSONArray());

        mUsers.add("1");
        assertTrue(mUsers.contains("1"));

        mUsers.remove("1");
        assertFalse(mUsers.contains("1"));
        mUsers.remove("unknown");
    }

    @Test
    public void aNewListReplacesTheOldOne() throws Exception {
        mUsers.setBlockedList(new JSONArray("['1']"), new JSONArray());
        mUsers.setBlockedList(new JSONArray("['2']"), new JSONArray());

        assertFalse(mUsers.contains("1"));
        assertTrue(mUsers.contains("2"));
    }

    @Test
    public void aMissingIdIsAllowed() throws Exception {
        assertFalse(mUsers.contains(null));
        mUsers.setBlockedList(new JSONArray("['1']"), new JSONArray());
        assertFalse(mUsers.contains(null));

        mUsers.add(null);
        assertTrue(mUsers.contains(null));
        mUsers.remove(null);
        assertFalse(mUsers.contains(null));
    }

    @Test
    public void aNullInTheListBecomesTheWordNull() throws Exception {
        mUsers.setBlockedList(new JSONArray("[null, 5]"), new JSONArray());

        assertEquals(new HashSet<>(Arrays.asList("null", "5")), mUsers.getBlockedList());
    }

    /** The old list is gone, and what came before the bad entry stays. */
    @Test
    public void aBadEntryStopsHalfway() throws Exception {
        mUsers.setBlockedList(new JSONArray("['old']"), new JSONArray());
        JSONArray bad = new JSONArray("['1', '2', '3']") {
            @Override
            public String getString(int index) throws JSONException {
                if (index == 1) throw new JSONException("bad entry");
                return super.getString(index);
            }
        };

        assertThrows(JSONException.class, () -> mUsers.setBlockedList(bad, new JSONArray("['4']")));

        assertEquals(new HashSet<>(Arrays.asList("1")), mUsers.getBlockedList());
    }

    @Test
    public void theAppSharesOne() {
        assertNotNull(BlockedUsersSingleton.getBlockedListSingletion());
        assertSame(BlockedUsersSingleton.getBlockedListSingletion(), BlockedUsersSingleton.getBlockedListSingletion());
    }
}
