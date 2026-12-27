package com.linute.linute.MainContent.Chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.ParcelCopy;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;

@RunWith(AndroidJUnit4.class)
public class ChatRoomTest {

    private static final User JO = new User("1", "Jo", "Doe", "jo.jpg");
    private static final User SAM = new User("2", "Sam", "Roe", "sam.jpg");
    private static final User KIM = new User("3", "Kim", "Poe", "kim.jpg");

    private static ArrayList<User> users(User... users) {
        return new ArrayList<>(Arrays.asList(users));
    }

    private static ChatRoom named(String name, User... users) {
        return new ChatRoom("room", ChatRoom.ROOM_TYPE_GROUP, name, null, users(users), "", false, 0, false, 0);
    }

    @Test
    public void keepsWhatItWasMadeWith() {
        ArrayList<User> users = users(JO, SAM);
        ChatRoom room = new ChatRoom("room", 1, "Name", "image.jpg", users, "hi", true, 5, true, 9);

        assertEquals("room", room.roomId);
        assertEquals(1, room.roomType);
        assertEquals("Name", room.roomName);
        assertEquals("image.jpg", room.roomImage);
        assertSame("the chat settings change this list", users, room.users);
        assertEquals("hi", room.lastMessage);
        assertTrue(room.hasUnread);
        assertEquals(5, room.time);
        assertTrue(room.isMuted);
        assertEquals(9, room.mutedUntil);
    }

    @Test
    public void theShortFormIsAnUnmutedDirectChat() {
        ChatRoom room = new ChatRoom("room", users(JO), "hi", true, 5);

        assertEquals("room", room.roomId);
        assertEquals("hi", room.lastMessage);
        assertTrue(room.hasUnread);
        assertEquals(5, room.time);
        assertTrue(room.isDM());
        assertNull(room.roomName);
        assertNull(room.roomImage);
        assertFalse(room.isMuted);
        assertEquals(0, room.mutedUntil);
    }

    @Test
    public void theTypeTellsADirectChatFromAGroup() {
        assertFalse(named("").isDM());
        ChatRoom direct = named("");
        direct.roomType = ChatRoom.ROOM_TYPE_DM;
        assertTrue(direct.isDM());
        assertEquals(0, ChatRoom.ROOM_TYPE_DM);
        assertEquals(1, ChatRoom.ROOM_TYPE_GROUP);
    }

    @Test
    public void showsTheGivenName() {
        assertEquals("Name", named("Name", JO).getRoomName());
    }

    @Test
    public void withoutANameShowsThePeople() {
        assertEquals("Jo Doe", named(null, JO).getRoomName());
        assertEquals("Jo Doe", named("", JO).getRoomName());
        assertEquals("Jo, Sam, Kim", named("", JO, SAM, KIM).getRoomName());
        assertEquals("", named("").getRoomName());
        assertNull("the name itself stays empty", named(null, JO).roomName);
    }

    /** What the chat settings do after a change of name. */
    @Test
    public void theNameCanChange() {
        ChatRoom room = named("Old", JO);
        room.roomName = "New";
        assertEquals("New", room.getRoomName());
    }

    @Test
    public void muteAndUnmute() {
        ChatRoom room = named("");

        room.setMute(true, 9);
        assertTrue(room.isMuted);
        assertEquals(9, room.mutedUntil);

        room.setMute(false, 0);
        assertFalse(room.isMuted);
        assertEquals(0, room.mutedUntil);
    }

    /** The id counts, so that a new message finds its room in the list. */
    @Test
    public void equalById() {
        ChatRoom room = named("Name", JO);
        ChatRoom sameId = new ChatRoom("room", null, "other", true, 7);
        ChatRoom otherId = new ChatRoom("other", users(JO), "", false, 0);

        assertEquals(room, sameId);
        assertEquals(room.hashCode(), sameId.hashCode());
        assertNotEquals(room, otherId);
        assertNotEquals(room, null);
        assertNotEquals(room, "room");
        assertEquals(1, Arrays.asList(otherId, room).indexOf(sameId));
    }

    /** The list builds this room, without people, when a message arrives. */
    @Test
    public void aNewMessageOnlyChangesTheMessage() {
        ChatRoom room = new ChatRoom("room", 1, "Name", "image.jpg", users(JO), "old", false, 5, true, 9);
        ChatRoom news = new ChatRoom("room", 0, "", "", null, "new", true, 7, false, 0);
        assertNull(news.users);

        room.merge(news);

        assertEquals("new", room.lastMessage);
        assertEquals(7, room.time);
        assertTrue(room.hasUnread);
        assertEquals(1, room.roomType);
        assertEquals("Name", room.roomName);
        assertEquals("image.jpg", room.roomImage);
        assertEquals(1, room.users.size());
        assertTrue(room.isMuted);
        assertEquals(9, room.mutedUntil);
    }

    /** ChatFragment makes one when somebody writes after the room could not be looked up. */
    @Test
    public void theIdCanBeMissingUntilRoomsAreCompared() {
        ChatRoom room = new ChatRoom(null, 0, null, null, users(JO), null, false, 0, false, 0);

        assertNull(room.roomId);
        assertNull(room.lastMessage);
        assertEquals("Jo Doe", room.getRoomName());
        assertThrows(NullPointerException.class, () -> room.equals(named("")));
        assertThrows(NullPointerException.class, room::hashCode);
        assertFalse(named("").equals(room));
    }

    @Test
    public void survivesAParcel() {
        ChatRoom copy = ParcelCopy.of(
                new ChatRoom("room", 1, "Name", "image.jpg", users(JO, SAM), "hi", true, 5, false, 9));

        assertEquals("room", copy.roomId);
        assertEquals(1, copy.roomType);
        assertEquals("Name", copy.roomName);
        assertEquals("image.jpg", copy.roomImage);
        assertEquals(2, copy.users.size());
        assertEquals("1", copy.users.get(0).userId);
        assertEquals("Sam", copy.users.get(1).firstName);
        assertEquals("hi", copy.lastMessage);
        assertTrue(copy.hasUnread);
        assertEquals(5, copy.time);
        assertFalse(copy.isMuted);
        assertEquals(9, copy.mutedUntil);
        assertEquals(2, ChatRoom.CREATOR.newArray(2).length);
    }

    @Test
    public void survivesAParcelWhenMostIsMissing() {
        ChatRoom copy = ParcelCopy.of(new ChatRoom(null, 0, null, null, null, null, false, 0, true, 0));

        assertNull(copy.roomId);
        assertNull(copy.roomName);
        assertNull(copy.roomImage);
        assertNull(copy.users);
        assertNull(copy.lastMessage);
        assertFalse(copy.hasUnread);
        assertTrue(copy.isMuted);
    }

    @Test
    public void readsTheIdAndThePeople() throws Exception {
        ChatRoom room = ChatRoom.fromJSON(json());

        assertEquals("room", room.roomId);
        assertEquals(1, room.users.size());
        User user = room.users.get(0);
        assertEquals("1", user.userId);
        assertEquals("Jo", user.firstName);
        assertEquals("Doe", user.lastName);
        assertEquals("jo.jpg", user.userImage);
        assertEquals("", room.lastMessage);
        assertFalse(room.hasUnread);
        assertEquals(0, room.time);
    }

    /** Oddity: a group read this way looks like a direct chat and has no name, picture or mute. */
    @Test
    public void leavesOutTheRest() throws Exception {
        ChatRoom room = ChatRoom.fromJSON(json().put("type", 1).put("name", "Name").put("isMuted", true));

        assertTrue(room.isDM());
        assertNull(room.roomName);
        assertNull(room.roomImage);
        assertFalse(room.isMuted);
    }

    @Test
    public void needsTheIdAndCompletePeople() throws Exception {
        for (String key : new String[]{"id", "users"}) {
            JSONObject json = json();
            json.remove(key);
            assertThrows(key, JSONException.class, () -> ChatRoom.fromJSON(json));
        }
        for (String key : new String[]{"id", "firstName", "lastName", "profileImage"}) {
            JSONObject json = json();
            json.getJSONArray("users").getJSONObject(0).remove(key);
            assertThrows(key, JSONException.class, () -> ChatRoom.fromJSON(json));
        }
    }

    private static JSONObject json() throws JSONException {
        return new JSONObject().put("id", "room").put("users", new JSONArray().put(new JSONObject()
                .put("id", "1").put("firstName", "Jo").put("lastName", "Doe").put("profileImage", "jo.jpg")));
    }
}
