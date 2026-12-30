package com.linute.linute.MainContent.SendTo;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.API.FakeServer;
import com.linute.linute.Socket.TaptSocket;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.net.URI;

import io.socket.client.Manager;
import io.socket.client.Socket;

/** Sharing a post with a chat opens a screen on top of the app. Both use the same live connection. */
@RunWith(AndroidJUnit4.class)
@Config(application = Application.class)
public class SendToActivityTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    private final Context mContext = ApplicationProvider.getApplicationContext();
    private TaptSocket mSocket;

    @Before
    public void setUp() {
        TaptSocket.clear();
        TaptSocket.initSocketConnection(mContext);
        mSocket = TaptSocket.getInstance();
        // A connection that never leaves this computer
        ReflectionHelpers.setField(mSocket, "mSocket", new Socket(new Manager(URI.create("http://tapt.test")), "/", null) {
            private boolean mOpen;

            @Override
            public Socket connect() {
                mOpen = true;
                return this;
            }

            @Override
            public Socket disconnect() {
                mOpen = false;
                return this;
            }

            @Override
            public boolean connected() {
                return mOpen;
            }
        });
    }

    @After
    public void tearDown() {
        TaptSocket.clear();
    }

    private ActivityController<SendToActivity> open() {
        return Robolectric.buildActivity(SendToActivity.class,
                new Intent(mContext, SendToActivity.class).putExtra(SendToActivity.EXTRA_POST_ID, "post"));
    }

    /** In the order in which Android goes from one screen to the next and back. */
    @Test
    public void theAppStaysConnectedDuringAndAfterSharing() {
        mSocket.connectSocket();

        ActivityController<SendToActivity> share = open().create().start().resume();
        mSocket.disconnectSocket();
        assertTrue("while sharing", mSocket.socketConnected());

        share.pause();
        mSocket.connectSocket();
        share.stop().destroy();
        assertTrue("after sharing", mSocket.socketConnected());

        mSocket.disconnectSocket();
        assertFalse("after the app is left", mSocket.socketConnected());
    }

    /** Another app's share sheet can be on top long enough for the app to have disconnected. */
    @Test
    public void sharingConnectsWhenNothingElseHas() {
        ActivityController<SendToActivity> share = open().create().start().resume();
        assertTrue(mSocket.socketConnected());
        share.pause().stop().destroy();
        assertFalse(mSocket.socketConnected());
    }
}
