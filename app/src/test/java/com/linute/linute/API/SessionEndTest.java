package com.linute.linute.API;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Looper;
import android.widget.Toast;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.LoginAndSignup.PreLoginActivity;
import com.linute.linute.Socket.TaptSocket;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

import java.net.URI;

import io.socket.client.Manager;
import io.socket.client.Socket;

/** What {@link SessionExpiry} does when a login ends, and which answers to the socket count. */
@RunWith(AndroidJUnit4.class)
@Config(application = Application.class)
public class SessionEndTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    private final Application mApp = (Application) FakeServer.context();
    private final SharedPreferences mTemp = mApp.getSharedPreferences(LinuteConstants.SHARED_TEMP_NAME, Context.MODE_PRIVATE);
    private int mDisconnected;

    @Before
    public void setUp() {
        SessionExpiry.init(mApp);
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true).commit();
        TaptSocket.clear();
        ShadowToast.reset();
    }

    @After
    public void tearDown() {
        ReflectionHelpers.setStaticField(SessionExpiry.class, "sAppContext", null);
        TaptSocket.clear();
    }

    private void openSocket() {
        TaptSocket.initSocketConnection(mApp);
        ReflectionHelpers.setField(TaptSocket.getInstance(), "mSocket",
                new Socket(new Manager(URI.create("http://tapt.test")), "/", null) {
                    @Override
                    public Socket disconnect() {
                        mDisconnected++;
                        return this;
                    }
                });
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void theLoginEndsAtOnceAndTheScreenFollows() {
        openSocket();
        mTemp.edit().putString("tempCode", "1").commit();
        SessionExpiry.expire();

        assertFalse(FakeServer.preferences().getBoolean("isLoggedIn", true));
        assertNull(FakeServer.preferences().getString("userToken", null));
        assertNull(mTemp.getString("tempCode", null));
        assertNull(shadowOf(mApp).getNextStartedActivity());
        assertEquals(0, mDisconnected);

        idle();
        assertEquals(1, mDisconnected);
        assertNull(TaptSocket.getInstance());
        assertEquals("Your session has expired. Please log in again.", ShadowToast.getTextOfLatestToast());
        assertEquals(Toast.LENGTH_LONG, ShadowToast.getLatestToast().getDuration());
        Intent next = shadowOf(mApp).getNextStartedActivity();
        assertEquals(PreLoginActivity.class.getName(), next.getComponent().getClassName());
        assertEquals(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK, next.getFlags());
    }

    @Test
    public void aLoginEndsOnlyOnce() {
        SessionExpiry.expire();
        SessionExpiry.expire();
        idle();
        assertEquals(PreLoginActivity.class.getName(),
                shadowOf(mApp).getNextStartedActivity().getComponent().getClassName());
        assertNull(shadowOf(mApp).getNextStartedActivity());
        assertEquals(1, ShadowToast.shownToastCount());
    }

    @Test
    public void nothingEndsWithoutALogin() {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", false).commit();
        mTemp.edit().putString("tempCode", "1").commit();
        SessionExpiry.expire();
        idle();
        assertEquals("token", FakeServer.preferences().getString("userToken", null));
        assertEquals("1", mTemp.getString("tempCode", null));
        assertEquals(0, ShadowToast.shownToastCount());
        assertNull(shadowOf(mApp).getNextStartedActivity());
    }

    /** Tests and tools can use the server without starting the whole app. */
    @Test
    public void nothingEndsBeforeTheAppHasStarted() {
        ReflectionHelpers.setStaticField(SessionExpiry.class, "sAppContext", null);
        SessionExpiry.expire();
        idle();
        assertTrue(FakeServer.preferences().getBoolean("isLoggedIn", false));
        assertNull(shadowOf(mApp).getNextStartedActivity());
    }

    // The socket

    private static JSONObject refusal(Object message, Object data) throws Exception {
        return new JSONObject().putOpt("message", message).putOpt("data", data);
    }

    @Test
    public void refusalsOfTheLogin() throws Exception {
        for (String code : new String[]{"TOKEN_EXPIRED", "TOKEN_INVALID"}) {
            assertTrue(SessionExpiry.isSocketAuthError(refusal("something", new JSONObject().put("code", code))));
            assertTrue(SessionExpiry.isSocketAuthError(refusal(null, new JSONObject().put("code", code))));
        }
        assertTrue(SessionExpiry.isSocketAuthError(refusal("Authentication error", null)));
        assertTrue(SessionExpiry.isSocketAuthError(refusal("Authentication error", new JSONArray())));
        assertTrue(SessionExpiry.isSocketAuthError(refusal("Authentication error", new JSONObject().put("code", "OTHER"))));
    }

    @Test
    public void everythingElseIsNoRefusal() throws Exception {
        assertFalse(SessionExpiry.isSocketAuthError(null));
        assertFalse(SessionExpiry.isSocketAuthError(new Exception("Authentication error")));
        assertFalse(SessionExpiry.isSocketAuthError("TOKEN_EXPIRED"));
        assertFalse(SessionExpiry.isSocketAuthError(new JSONObject()));
        assertFalse(SessionExpiry.isSocketAuthError(refusal("authentication error", new JSONObject())));
        assertFalse(SessionExpiry.isSocketAuthError(refusal("TOKEN_EXPIRED", new JSONObject().put("code", "token_expired"))));
        assertFalse(SessionExpiry.isSocketAuthError(refusal(null, "TOKEN_EXPIRED")));
    }
}
