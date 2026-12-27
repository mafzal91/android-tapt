package com.linute.linute.API;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Intent;
import android.os.Looper;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.LoginAndSignup.PreLoginActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.HashMap;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Which refusals end the login. */
@RunWith(AndroidJUnit4.class)
@Config(application = Application.class)
public class SessionExpiryAnswersTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    private int mCode = 401;

    /** Happens while a call is on its way. */
    private Runnable mMeanwhile = () -> { };

    @Before
    public void signIn() {
        SessionExpiry.init(FakeServer.context());
        API_Methods.CLIENT = new OkHttpClient.Builder().addInterceptor(SessionExpiry.INTERCEPTOR).addInterceptor(chain -> {
            mMeanwhile.run();
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(mCode).message("").body(ResponseBody.create("{}", MediaType.get("application/json"))).build();
        }).build();
        signInWith("token");
    }

    @After
    public void forget() {
        ReflectionHelpers.setStaticField(SessionExpiry.class, "sAppContext", null);
    }

    private static void signInWith(String token) {
        FakeServer.preferences().edit().putString("userToken", token).putBoolean("isLoggedIn", true).commit();
    }

    private static void call(String token) throws Exception {
        API_Methods.postWithProgress("things", API_Methods.getMainHeader(token), new HashMap<>(), (bytes, length) -> { }).close();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static boolean isLoggedIn() {
        return FakeServer.preferences().getBoolean("isLoggedIn", false);
    }

    private static Intent nextScreen() {
        return shadowOf((Application) FakeServer.context()).getNextStartedActivity();
    }

    private static void assertSignedOut() {
        assertFalse(isLoggedIn());
        assertNull(FakeServer.preferences().getString("userToken", null));
        assertEquals(PreLoginActivity.class.getName(), nextScreen().getComponent().getClassName());
    }

    private static void assertSignedInWith(String token) {
        assertTrue(isLoggedIn());
        assertEquals(token, FakeServer.preferences().getString("userToken", null));
        assertNull(nextScreen());
    }

    @Test
    public void a401_endsTheLogin() throws Exception {
        call("token");
        assertSignedOut();
    }

    @Test
    public void a401_withoutAToken_endsTheLogin() throws Exception {
        signInWith(null);
        call("");
        assertSignedOut();
    }

    @Test
    public void aLate401_leavesTheNextLoginAlone() throws Exception {
        mMeanwhile = () -> signInWith("next");
        call("token");
        assertSignedInWith("next");
    }

    @Test
    public void a401_forACallThatWaitedSinceAnEarlierLogin_leavesThisOneAlone() throws Exception {
        signInWith("next");
        call("token");
        assertSignedInWith("next");
        call("next");
        assertSignedOut();
    }

    @Test
    public void otherAnswers_doNotEndIt() throws Exception {
        for (int code : new int[]{200, 403, 404, 410, 500}) {
            mCode = code;
            call("token");
            assertSignedInWith("token");
        }
    }
}
