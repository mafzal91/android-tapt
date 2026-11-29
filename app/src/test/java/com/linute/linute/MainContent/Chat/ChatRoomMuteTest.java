package com.linute.linute.MainContent.Chat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ChatRoomMuteTest {

    @Test
    public void epochMillisAreRead() {
        assertEquals(1795922994651L, ChatRoom.parseMutedUntil("1795922994651"));
    }

    @Test
    public void notMuted() {
        assertEquals(0, ChatRoom.parseMutedUntil("null"));
        assertEquals(0, ChatRoom.parseMutedUntil(null));
    }

    // What the server sends for a 1, 8 or 24 hour mute today
    @Test
    public void isoDateDoesNotThrow() {
        assertEquals(0, ChatRoom.parseMutedUntil("2026-11-29T04:29:54.651Z"));
    }
}
