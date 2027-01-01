package com.linute.linute.MainContent;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;
import android.provider.Settings;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.linute.linute.API.API_Methods;
import com.linute.linute.R;
import com.linute.linute.Socket.TaptSocket;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.util.ReflectionHelpers;

import io.socket.emitter.Emitter;

/** The banner for an update that arrives while the app is open. The server's text starts with the name. */
@RunWith(AndroidJUnit4.class)
public class UpdateBannerTest {

    @Before
    public void signIn() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean("isLoggedIn", true)
                .putString("userToken", "token").putString("userID", "me")
                .putString("collegeId", "college").putString("collegeName", "College").commit();
        Settings.Secure.putString(context.getContentResolver(), Settings.Secure.ANDROID_ID, "device");
        WorkManagerTestInitHelper.initializeTestWorkManager(context);
        TaptSocket.clear();
        // The line of banners lives as long as the app. One that waits behind a banner of the last
        // test may never show, because nothing else holds on to it
        ReflectionHelpers.setStaticField(
                Class.forName("com.linute.linute.UtilsAndHelpers.CustomSnackbarManager"), "sSnackbarManager", null);
        API_Methods.HOST = "127.0.0.1";
    }

    private static JSONObject update(String action, String text) throws JSONException {
        JSONObject jo = new JSONObject().put("id", "them").put("fullName", "Jo Doe").put("profileImage", "");
        return new JSONObject().put("id", "update").put("action", action).put("text", text)
                .put("date", "2026-11-28T12:00:00.000Z").put("user", jo)
                .put("friend", new JSONObject().put("followedBack", false))
                .put("event", new JSONObject().put("id", "post").put("type", 0).put("title", "Hello")
                        .put("date", "").put("privacy", 0).put("isAnonymousCommentsDisabled", false)
                        .put("anonymousImage", "").put("images", new JSONArray()).put("owner", jo));
    }

    private static String banner(JSONObject update) {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Emitter.Listener listener = ReflectionHelpers.getField(activity, "newActivity");
        listener.call(update.toString());
        shadowOf(Looper.getMainLooper()).idle();
        return ((TextView) activity.findViewById(R.id.snackbar_text)).getText().toString().trim();
    }

    @Test
    public void aNewFollowerIsNamedOnce() throws Exception {
        assertEquals("Jo Doe is now following you", banner(update("follower", "Jo Doe is now following you")));
    }

    @Test
    public void aLikeNamesThePersonOnce() throws Exception {
        assertEquals("Jo Doe liked your status", banner(update("liked status", "Jo Doe liked your status")));
    }
}
