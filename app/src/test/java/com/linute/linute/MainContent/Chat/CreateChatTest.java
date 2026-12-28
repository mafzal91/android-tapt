package com.linute.linute.MainContent.Chat;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.linute.linute.API.API_Methods;
import com.linute.linute.MainContent.MainActivity;
import com.linute.linute.R;
import com.linute.linute.Socket.TaptSocket;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;

/** The people and groups to pick from for a new chat. */
@RunWith(AndroidJUnit4.class)
@Config(qualifiers = "w392dp-h800dp")
public class CreateChatTest {

    private final OkHttpClient mRealClient = API_Methods.CLIENT;
    private CreateChatFragment mScreen;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean("isLoggedIn", true)
                .putString("userToken", "token").putString("userID", "me")
                .putString("collegeId", "college").putString("collegeName", "College").commit();
        Settings.Secure.putString(context.getContentResolver(), Settings.Secure.ANDROID_ID, "device");
        WorkManagerTestInitHelper.initializeTestWorkManager(context);
        TaptSocket.clear();
        API_Methods.HOST = "127.0.0.1";
        API_Methods.CLIENT = new OkHttpClient.Builder().addInterceptor(chain -> {
            boolean search = chain.request().url().encodedPath().endsWith("/rooms/search/");
            String answer = "{}";
            if (search) {
                Buffer body = new Buffer();
                chain.request().body().writeTo(body);
                try {
                    answer = found(new JSONObject(body.readUtf8())).toString();
                } catch (JSONException e) {
                    throw new IOException(e);
                }
            }
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(search ? 200 : 500).message("")
                    .body(ResponseBody.create(answer, MediaType.get("application/json"))).build();
        }).build();
    }

    @After
    public void tearDown() {
        API_Methods.CLIENT.dispatcher().executorService().shutdown();
        API_Methods.CLIENT = mRealClient;
    }

    /** Like the server: groups come only with the people who are picked already. */
    private static JSONObject found(JSONObject asked) throws JSONException {
        JSONArray people = new JSONArray(), groups = new JSONArray();
        for (String name : new String[]{"Ana", "Ben"}) {
            if (name.startsWith(asked.optString("fullName"))) people.put(person(name));
        }
        if (asked.getJSONArray("users").length() > 0) {
            groups.put(group("Quiet", new JSONArray()));
            groups.put(group("Busy", new JSONArray().put(new JSONObject().put("text", "Hello"))));
        }
        return new JSONObject().put("users", people).put("rooms", groups);
    }

    private static JSONObject person(String name) throws JSONException {
        return new JSONObject().put("id", name).put("firstName", name).put("lastName", "Doe").put("profileImage", "")
                .put("college", JSONObject.NULL);
    }

    private static JSONObject group(String name, JSONArray messages) throws JSONException {
        return new JSONObject().put("id", name).put("name", name).put("messages", messages)
                .put("users", new JSONArray().put(person("Ana")).put(person("Ben")))
                .put("profileImage", new JSONObject().put("thumbnail", ""))
                .put("isMuted", false).put("unMuteAt", JSONObject.NULL);
    }

    private void waitForAnswer() throws Exception {
        for (int i = 0; i < 500; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            if (API_Methods.CLIENT.dispatcher().runningCallsCount() == 0) break;
            Thread.sleep(10);
        }
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS);
    }

    private RecyclerView list() {
        return mScreen.getView().findViewById(R.id.search_users);
    }

    private List<String> names() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < list().getChildCount(); i++) {
            TextView name = list().getChildAt(i).findViewById(R.id.search_users_list_name);
            if (name != null) names.add(name.getText().toString());
        }
        return names;
    }

    private void tap(String name) throws Exception {
        for (int i = 0; i < list().getChildCount(); i++) {
            View row = list().getChildAt(i);
            TextView text = row.findViewById(R.id.search_users_list_name);
            if (text != null && name.contentEquals(text.getText())) {
                row.performClick();
                break;
            }
        }
        waitForAnswer();
    }

    /** A group can have no messages, or none that this user may see. */
    @Test
    public void aGroupWithoutMessagesIsInTheList() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.getSupportFragmentManager().executePendingTransactions();
        mScreen = new CreateChatFragment();
        activity.addFragmentToContainer(mScreen);
        activity.getSupportFragmentManager().executePendingTransactions();
        waitForAnswer();
        assertEquals(Arrays.asList("Ana Doe", "Ben Doe"), names());

        tap("Ana Doe");
        assertEquals(Arrays.asList("Quiet", "Busy", "Ana Doe", "Ben Doe"), names());

        // And the search goes on
        ((TextView) mScreen.getView().findViewById(R.id.search_users_entry)).setText("Ben");
        waitForAnswer();
        assertEquals(Arrays.asList("Quiet", "Busy", "Ben Doe"), names());
    }
}
