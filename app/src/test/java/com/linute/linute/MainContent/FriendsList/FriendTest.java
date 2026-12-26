package com.linute.linute.MainContent.FriendsList;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Runs with Android's own org.json, because the one from Maven reads some values differently. */
@RunWith(AndroidJUnit4.class)
public class FriendTest {

    @Test
    public void readsBothPeople() throws Exception {
        Friend friend = new Friend(new JSONObject("{"
                + "'user': {'id': '1', 'fullName': 'Jo Doe', 'profileImage': 'jo.jpg'},"
                + "'owner': {'id': '2', 'fullName': 'Sam Poe', 'profileImage': 'sam.jpg'}}"));

        assertEquals("1", friend.getUserId());
        assertEquals("Jo Doe", friend.getUserName());
        assertEquals("jo.jpg", friend.getUserProfile());
        assertEquals("2", friend.getOwnerId());
        assertEquals("Sam Poe", friend.getOwnerName());
        assertEquals("sam.jpg", friend.getOwnerProfile());
    }

    /** Also when there is only an id instead of the person. */
    @Test
    public void aMissingPersonLeavesNulls() throws Exception {
        Friend friend = new Friend(new JSONObject("{'user': '1'}"));

        assertNull(friend.getUserId());
        assertNull(friend.getUserName());
        assertNull(friend.getUserProfile());
        assertNull(friend.getOwnerId());
        assertNull(friend.getOwnerName());
        assertNull(friend.getOwnerProfile());
    }

    @Test
    public void aMissingValueLeavesOnlyThatOneNull() throws Exception {
        Friend friend = new Friend(new JSONObject(
                "{'user': {'id': '1', 'profileImage': null}, 'owner': {'fullName': 'Sam Poe'}}"));

        assertEquals("1", friend.getUserId());
        assertNull(friend.getUserName());
        assertEquals("a null becomes the word null", "null", friend.getUserProfile());
        assertNull(friend.getOwnerId());
        assertEquals("Sam Poe", friend.getOwnerName());
    }

    @Test
    public void theHelpersReturnNullInsteadOfFailing() throws Exception {
        JSONObject json = new JSONObject("{'text': 'a', 'object': {}}");

        assertEquals("a", Friend.getString(json, "text"));
        assertNull(Friend.getString(json, "missing"));
        assertEquals(0, Friend.getJsonObject(json, "object").length());
        assertNull(Friend.getJsonObject(json, "text"));
    }
}
