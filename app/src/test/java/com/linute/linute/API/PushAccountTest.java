package com.linute.linute.API;

import static org.junit.Assert.assertEquals;

import android.app.NotificationManager;
import android.os.Bundle;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.firebase.messaging.RemoteMessage;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** A push that says which account it is for is shown to that account only. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class PushAccountTest {

    private static final String GLOBAL = "notification global";

    /** Every kind the app knows, and one it doesn't. */
    private static final String[] ACTIONS = {
            "messager",
            "commented status", "commented photo", "commented video",
            "also commented status", "also commented photo", "also commented video",
            "liked status", "liked photo", "liked video", "liked comment", "mentioned",
            "friend posted status", "friend posted photo", "friend posted video",
            "friend joined", "follower", "matched",
            GLOBAL, "something new",
    };

    @Rule
    public final FakeServer mServer = new FakeServer();

    @Before
    public void signIn() {
        FakeServer.preferences().edit().putString("userID", "me").putBoolean("isLoggedIn", true).commit();
        // Only the main screen sets it, and a push can start the app without one
        API_Methods.USER_ID = null;
        // Pictures are loaded without the fake server. They must not leave this computer.
        System.setProperty("https.proxyHost", "127.0.0.1");
        System.setProperty("https.proxyPort", "1");
    }

    @After
    public void allowPictures() {
        System.clearProperty("https.proxyHost");
        System.clearProperty("https.proxyPort");
    }

    /** How many notifications there are after this push. */
    private int shownAfter(String action, String to) throws Exception {
        NotificationManager manager = FakeServer.context().getSystemService(NotificationManager.class);
        manager.cancelAll();
        Bundle push = new Bundle();
        push.putString("action", action);
        push.putString("message", "hi");
        push.putString("room", "abc123");
        push.putString("event", "abc124");
        push.putString("user", "u1");
        push.putString("nid", "n1");
        if (to != null) push.putString("to", to);
        MyFirebaseMessagingService service =
                Robolectric.buildService(MyFirebaseMessagingService.class).create().get();
        // Not on the main thread, as from Firebase
        FutureTask<Void> arrival = new FutureTask<>(() -> service.onMessageReceived(new RemoteMessage(push)), null);
        new Thread(arrival).start();
        arrival.get(10, TimeUnit.SECONDS);
        return manager.getActiveNotifications().length;
    }

    private void assertNothingFor(String to) throws Exception {
        Map<String, ?> before = FakeServer.preferences().getAll();
        for (String action : ACTIONS) {
            assertEquals(action, 0, shownAfter(action, to));
            assertEquals(action, 0, API_Methods.CLIENT.dispatcher().runningCallsCount());
            mServer.assertNothingMore();
        }
        assertEquals(before, FakeServer.preferences().getAll());
    }

    @Test
    public void aPushForAnotherAccountDoesNothing() throws Exception {
        assertNothingFor("someone else");
        assertNothingFor("");
    }

    @Test
    public void aPushForAnAccountDoesNothingWhenNobodyIsSignedIn() throws Exception {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", false).commit();
        assertNothingFor("me");
        Utils.resetUserInformation(FakeServer.preferences());
        assertNothingFor("me");
    }

    @Test
    public void theAccountItIsForSeesIt() throws Exception {
        for (String action : ACTIONS) {
            assertEquals(action, 1, shownAfter(action, "me"));
            if (action.equals(GLOBAL)) mServer.next(); // tells the server that it came
        }
    }

    /** From a server that doesn't say it. */
    @Test
    public void withoutAnAccountItIsShownAsBefore() throws Exception {
        for (String action : ACTIONS) {
            assertEquals(action, 1, shownAfter(action, null));
            if (action.equals(GLOBAL)) mServer.next();
        }
    }

    /** The same, but this happens while the push waits for its picture. */
    private int shownWhenLoading(String to, Runnable whileLoading) throws Exception {
        try (ServerSocket pictures = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            System.setProperty("https.proxyPort", String.valueOf(pictures.getLocalPort()));
            FutureTask<Void> loading = new FutureTask<>(() -> {
                try (Socket picture = pictures.accept()) {
                    whileLoading.run();
                    pictures.close();
                } // Now loading fails, and the push goes on without a picture
                return null;
            });
            new Thread(loading).start();
            int shown = shownAfter("follower", to);
            loading.get(10, TimeUnit.SECONDS);
            return shown;
        }
    }

    private static void signOut() {
        Utils.resetUserInformation(FakeServer.preferences());
    }

    private static void switchAccount() {
        FakeServer.preferences().edit().putString("userID", "someone else").commit();
    }

    @Test
    public void nothingIsShownWhenTheAccountChangesWhileThePictureLoads() throws Exception {
        assertEquals(0, shownWhenLoading("me", PushAccountTest::switchAccount));
        signIn();
        assertEquals(0, shownWhenLoading("me", PushAccountTest::signOut));
        signIn();
        assertEquals(1, shownWhenLoading("me", () -> {}));
    }

    /** From a server that doesn't say whose it is: only signing out counts, as when it comes. */
    @Test
    public void withoutAnAccountOnlySigningOutWhileThePictureLoadsCounts() throws Exception {
        assertEquals(1, shownWhenLoading(null, PushAccountTest::switchAccount));
        signIn();
        assertEquals(0, shownWhenLoading(null, PushAccountTest::signOut));
    }
}
