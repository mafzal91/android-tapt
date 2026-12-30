package com.linute.linute.MainContent.DiscoverFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.API.API_Methods;
import com.linute.linute.API.FakeServer;
import com.linute.linute.Socket.TaptSocket;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/** The share sheet says which app somebody picked, and the server hears it. */
@RunWith(AndroidJUnit4.class)
@Config(application = Application.class)
public class ShareReceiverTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    private final Context mContext = ApplicationProvider.getApplicationContext();
    private final List<String> mSent = new ArrayList<>();

    @Before
    public void setUp() {
        TaptSocket.clear();
        TaptSocket.initSocketConnection(mContext);
        ReflectionHelpers.setField(TaptSocket.getInstance(), "mSocket",
                new Socket(new Manager(URI.create("http://tapt.test")), "/", null) {
                    @Override
                    public Emitter emit(String event, Object... args) {
                        assertEquals(1, args.length);
                        JSONObject body = (JSONObject) args[0];
                        mSent.add(event + " " + body.length() + " " + body.opt("post") + " " + body.opt("type"));
                        return this;
                    }
                });
    }

    @After
    public void tearDown() {
        TaptSocket.clear();
    }

    private void receive(Intent intent) {
        new ShareReceiver().onReceive(mContext, intent);
    }

    /** The share sheet can still hold the old name while the app is updated. */
    @Test
    public void keepsItsNames() throws Exception {
        ActivityInfo found = mContext.getPackageManager().getReceiverInfo(new ComponentName(mContext,
                "com.linute.linute.MainContent.DiscoverFragment.ShareReceiver"), 0);
        assertEquals(ShareReceiver.class.getName(), found.name);
        assertFalse(found.exported);
        assertEquals("pos_id", ShareReceiver.EXTRA_POST_ID);
        assertEquals(25, ShareReceiver.REQ_CODE);
    }

    @Test
    public void saysWhichAppWasPicked() {
        receive(new Intent().putExtra("pos_id", "p1")
                .putExtra(Intent.EXTRA_CHOSEN_COMPONENT, new ComponentName("some.app", "some.app.Screen")));
        assertEquals(List.of(API_Methods.VERSION + ":posts:social 2 p1 some.app"), mSent);
    }

    @Test
    public void saysWhenItIsNotKnown() {
        receive(new Intent().putExtra("pos_id", "p1"));
        receive(new Intent());
        assertEquals(List.of(API_Methods.VERSION + ":posts:social 2 p1 undefined",
                API_Methods.VERSION + ":posts:social 1 null undefined"), mSent);
    }

    /** Android can close the app while the share sheet is open, and start it again only for the answer. */
    @Test
    public void withoutAConnectionNothingIsSent() {
        TaptSocket.clear();
        receive(new Intent().putExtra("pos_id", "p1"));
        assertNull("not opened just for this", TaptSocket.getInstance());
        assertEquals(List.of(), mSent);
    }
}
