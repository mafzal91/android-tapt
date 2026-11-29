package com.linute.linute.MainContent.Chat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ChatRoomMuteTest {

    @Test
    public void notMuted() {
        assertEquals(0, ChatRoom.mutedUntil(false, "null"));
        assertEquals(0, ChatRoom.mutedUntil(false, null));
    }

    @Test
    public void timedMuteKeepsItsEndTime() {
        assertEquals(1795922994651L, ChatRoom.mutedUntil(true, "1795922994651"));
    }

    // "Until I Unmute" is stored as 0, which the app would otherwise read as not muted.
    @Test
    public void muteUntilUnmutedIsNotZero() {
        assertEquals(ChatRoom.MUTED_UNTIL_UNMUTED, ChatRoom.mutedUntil(true, "0"));
    }

    @Test
    public void mutedWithNoEndTimeIsMutedUntilUnmuted() {
        assertEquals(ChatRoom.MUTED_UNTIL_UNMUTED, ChatRoom.mutedUntil(true, "null"));
        assertEquals(ChatRoom.MUTED_UNTIL_UNMUTED, ChatRoom.mutedUntil(true, null));
    }
}
