package com.linute.linute.Socket;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class TaptSocketHandshakeTest {

    @Test
    public void sendsTheTokenWhenThereIsOne() {
        Map<String, String> auth = new HashMap<>();
        TaptSocket.putDeviceToken(auth, "push-token");
        assertEquals("push-token", auth.get("deviceToken"));
    }

    // Right after a log out the token is empty until Firebase makes a new one. An empty
    // token in the handshake would overwrite the one the server already has.
    @Test
    public void leavesTheTokenOutWhenThereIsNone() {
        Map<String, String> auth = new HashMap<>();
        TaptSocket.putDeviceToken(auth, "");
        assertFalse(auth.containsKey("deviceToken"));
        TaptSocket.putDeviceToken(auth, null);
        assertFalse(auth.containsKey("deviceToken"));
    }

    @Test
    public void aNewTokenReplacesAndAnEmptyOneRemovesTheOldOne() {
        Map<String, String> auth = new HashMap<>();
        TaptSocket.putDeviceToken(auth, "old");
        TaptSocket.putDeviceToken(auth, "new");
        assertEquals("new", auth.get("deviceToken"));
        TaptSocket.putDeviceToken(auth, "");
        assertFalse(auth.containsKey("deviceToken"));
    }
}
