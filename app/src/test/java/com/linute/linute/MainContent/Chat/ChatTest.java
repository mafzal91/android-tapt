package com.linute.linute.MainContent.Chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.MainContent.DiscoverFragment.Post;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Date;

@RunWith(AndroidJUnit4.class)
public class ChatTest {

    private static final Date DATE = new Date(1000);

    private static Chat message(boolean read, boolean isOwner) {
        return new Chat("room", DATE, "owner", "id", "hi 👋", read, isOwner);
    }

    @Test
    public void keepsWhatItWasMadeWith() {
        Chat chat = message(true, true);

        assertEquals("room", chat.getRoomId());
        assertSame(DATE, chat.getDate());
        assertEquals("owner", chat.getOwnerId());
        assertEquals("id", chat.getMessageId());
        assertEquals("hi 👋", chat.getMessage());
        assertTrue(chat.isRead());
        assertFalse(message(false, true).isRead());
    }

    @Test
    public void theOwnerDecidesTheSide() {
        assertEquals(Chat.TYPE_MESSAGE_ME, message(true, true).getType());
        assertEquals(Chat.TYPE_MESSAGE_OTHER_PERSON, message(true, false).getType());
    }

    @Test
    public void startsAsPostedText() {
        Chat chat = message(true, true);

        assertEquals(Chat.MESSAGE_TEXT, chat.getMessageType());
        assertEquals(Chat.ChatState.Posted, chat.getState());
        assertNull(chat.getImageId());
        assertNull(chat.getVideoId());
        assertNull(chat.getPost());
    }

    /** The row that shows somebody is typing. */
    @Test
    public void aRowWithoutAMessageIsEmpty() {
        Chat typing = new Chat(Chat.TYPE_ACTION_TYPING);

        assertEquals(Chat.TYPE_ACTION_TYPING, typing.getType());
        assertNull(typing.getRoomId());
        assertNull(typing.getDate());
        assertEquals("", typing.getOwnerId());
        assertEquals("", typing.getMessageId());
        assertEquals("", typing.getMessage());
        assertFalse(typing.isRead());
        assertEquals(Chat.MESSAGE_TEXT, typing.getMessageType());
        assertEquals(Chat.ChatState.Posted, typing.getState());
    }

    /** A photo can go out without a title, or before the room is known. An unreadable date stays empty. */
    @Test
    public void roomDateAndTextCanBeMissing() {
        Chat chat = new Chat(null, null, "", "id", null, false, true);

        assertNull(chat.getRoomId());
        assertNull(chat.getDate());
        assertNull(chat.getMessage());
    }

    @Test
    public void canChangeAfterwards() throws Exception {
        Chat chat = message(false, true);
        Post post = new Post(new JSONObject()
                .put("id", "p1").put("type", 0).put("title", "").put("date", "").put("privacy", 1)
                .put("owner", new JSONObject()).put("anonymousImage", "").put("images", new JSONArray())
                .put("isAnonymousCommentsDisabled", false));

        chat.setType(Chat.TYPE_SYSTEM_MESSAGE);
        chat.setMessageType(Chat.MESSAGE_VIDEO);
        chat.setImageId("image");
        chat.setVideoId("video");
        chat.setPost(post);
        chat.setIsRead(true);
        chat.setState(Chat.ChatState.Failed);

        assertEquals(Chat.TYPE_SYSTEM_MESSAGE, chat.getType());
        assertEquals(Chat.MESSAGE_VIDEO, chat.getMessageType());
        assertEquals("image", chat.getImageId());
        assertEquals("video", chat.getVideoId());
        assertSame(post, chat.getPost());
        assertTrue(chat.isRead());
        assertEquals(Chat.ChatState.Failed, chat.getState());
    }

    /** The adapter picks its rows by these numbers. */
    @Test
    public void theNumbersStay() {
        assertEquals(0, Chat.TYPE_MESSAGE_ME);
        assertEquals(1, Chat.TYPE_MESSAGE_OTHER_PERSON);
        assertEquals(2, Chat.TYPE_ACTION_TYPING);
        assertEquals(3, Chat.TYPE_DATE_HEADER);
        assertEquals(4, Chat.TYPE_SYSTEM_MESSAGE);

        assertEquals(0, Chat.MESSAGE_TEXT);
        assertEquals(1, Chat.MESSAGE_IMAGE);
        assertEquals(2, Chat.MESSAGE_VIDEO);
        assertEquals(3, Chat.MESSAGE_SHARE_IMAGE);
        assertEquals(4, Chat.MESSAGE_SHARE_VIDEO);
    }
}
