package com.linute.linute.MainContent.Chat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;

public class ChatRoomNameTest {

    private static String directRoomName(String firstName, String lastName) {
        ArrayList<User> users = new ArrayList<>(
                Collections.singletonList(new User("id", firstName, lastName, "")));
        // Tests run as an old Android, where User wraps names in invisible direction marks
        return new ChatRoom("room", users, "", false, 0).getRoomName()
                .replaceAll("[\\u200E\\u202C]", "");
    }

    // A push notification's room has no last names
    @Test
    public void noTrailingSpaceWithoutALastName() {
        assertEquals("Sam", directRoomName("Sam", ""));
    }

    @Test
    public void fullNameWhenThereIsOne() {
        assertEquals("Sam Example", directRoomName("Sam", "Example"));
    }
}
