package com.linute.linute.MainContent.Chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** The list of messages in an open chat. */
@RunWith(AndroidJUnit4.class)
@Config(qualifiers = "w392dp-h800dp")
public class ChatListTest {

    private final OkHttpClient mRealClient = API_Methods.CLIENT;
    private final AtomicInteger mLoaded = new AtomicInteger();
    private volatile int mMessages;

    private MainActivity mActivity;
    private ChatFragment mChat;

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
            boolean chat = chain.request().url().encodedPath().endsWith("/messages");
            if (chat) mLoaded.incrementAndGet();
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(chat ? 200 : 500).message("")
                    .body(ResponseBody.create(chat ? chat().toString() : "{}", MediaType.get("application/json"))).build();
        }).build();
    }

    @After
    public void tearDown() {
        API_Methods.CLIENT.dispatcher().executorService().shutdown();
        API_Methods.CLIENT = mRealClient;
    }

    /** Half of the messages are from one day, the others from three days later. */
    private JSONObject chat() {
        try {
            JSONArray messages = new JSONArray();
            for (int i = 0; i < mMessages; i++) {
                String day = i < mMessages / 2 ? "2020-03-02" : "2020-03-05";
                messages.put(new JSONObject().put("id", "m" + i).put("room", "room").put("text", "Message " + i)
                        .put("date", day + "T12:" + (10 + i) + ":00.000Z").put("type", 0)
                        .put("read", new JSONArray().put("me")).put("images", new JSONArray()).put("videos", new JSONArray())
                        .put("owner", user(i % 2 == 0 ? "them" : "me")));
            }
            return new JSONObject().put("messages", messages).put("skip", 0)
                    .put("room", new JSONObject().put("users", new JSONArray().put(user("them"))).put("type", 0)
                            .put("name", "").put("profileImage", new JSONObject().put("original", ""))
                            .put("unMuteAt", "").put("isMuted", false));
        } catch (JSONException e) {
            throw new AssertionError(e);
        }
    }

    private static JSONObject user(String id) throws JSONException {
        return new JSONObject().put("id", id).put("firstName", "Jo").put("lastName", "Doe").put("profileImage", "")
                .put("college", new JSONObject().put("name", "College"));
    }

    private void open(int messages) throws Exception {
        mMessages = messages;
        mActivity = Robolectric.buildActivity(MainActivity.class).setup().get();
        mActivity.getSupportFragmentManager().executePendingTransactions();
        mChat = ChatFragment.newInstance("room", "Jo", "Doe", "them");
        mActivity.addFragmentToContainer(mChat);
        mActivity.getSupportFragmentManager().executePendingTransactions();
        waitForLoad(1);
    }

    private void waitForLoad(int times) throws Exception {
        for (int i = 0; i < 500; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            if (mLoaded.get() >= times && API_Methods.CLIENT.dispatcher().runningCallsCount() == 0) break;
            Thread.sleep(10);
        }
        assertEquals(times, mLoaded.get());
        settle();
    }

    private static void settle() {
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS);
    }

    /** The keyboard takes away the lower part of the window. */
    private void setHeight(int height) {
        ViewGroup.LayoutParams params = mChat.getView().getLayoutParams();
        params.height = height;
        mChat.getView().setLayoutParams(params);
        settle();
    }

    private void openKeyboard() {
        setHeight(mChat.getView().getHeight() / 2);
    }

    private RecyclerView list() {
        return mChat.getView().findViewById(R.id.chat_list);
    }

    private int lastRow() {
        return list().getAdapter().getItemCount() - 1;
    }

    private int firstVisible() {
        return ((LinearLayoutManager) list().getLayoutManager()).findFirstVisibleItemPosition();
    }

    private int lastVisible() {
        return ((LinearLayoutManager) list().getLayoutManager()).findLastCompletelyVisibleItemPosition();
    }

    private List<String> dates() {
        List<String> dates = new ArrayList<>();
        RecyclerView list = list();
        for (int i = 0; i < list.getChildCount(); i++) {
            TextView date = list.getChildAt(i).findViewById(R.id.text_date);
            if (date != null) dates.add(date.getText().toString());
        }
        return dates;
    }

    @Test
    public void theKeyboardLeavesTheNewestMessageVisible() throws Exception {
        open(30);
        assertEquals(lastRow(), lastVisible());

        openKeyboard();
        assertEquals(lastRow(), lastVisible());
    }

    @Test
    public void alsoWhenAllMessagesFittedBefore() throws Exception {
        open(7);
        assertEquals(lastRow() + 1, list().getChildCount());
        assertEquals(lastRow(), lastVisible());

        openKeyboard();
        assertTrue("the messages may not fit any more", firstVisible() > 1);
        assertEquals(lastRow(), lastVisible());
    }

    /** On a phone the height can change more than once before the list has moved. */
    @Test
    public void alsoWhenTheKeyboardOpensInSteps() throws Exception {
        open(30);
        View chat = mChat.getView();
        int height = chat.getHeight();
        layOut(chat, height * 3 / 4);
        layOut(chat, height * 3 / 4);
        layOut(chat, height / 2);

        setHeight(height / 2);
        assertEquals(lastRow(), lastVisible());
    }

    /** Right away, before anything that was posted runs. */
    private static void layOut(View view, int height) {
        view.requestLayout();
        view.findViewById(R.id.chat_list).requestLayout();
        view.measure(View.MeasureSpec.makeMeasureSpec(view.getWidth(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(view.getLeft(), view.getTop(), view.getRight(), view.getTop() + height);
    }

    @Test
    public void whoReadsOlderMessagesStaysThere() throws Exception {
        open(30);
        list().scrollBy(0, -10000);
        settle();
        list().scrollBy(0, 70);
        settle();
        int height = mChat.getView().getHeight();
        int first = firstVisible();
        int top = list().getChildAt(0).getTop();
        assertFalse(lastVisible() == lastRow());

        openKeyboard();
        assertEquals(first, firstVisible());
        assertEquals(top, list().getChildAt(0).getTop());

        setHeight(height);
        assertEquals(first, firstVisible());
        assertEquals(top, list().getChildAt(0).getTop());
    }

    @Test
    public void whoCameBackDownSeesTheNewestAgain() throws Exception {
        open(30);
        list().scrollBy(0, -10000);
        settle();
        list().scrollBy(0, 10000);
        settle();

        openKeyboard();
        assertEquals(lastRow(), lastVisible());
    }

    @Test
    public void theDatesAreThereAgainAfterAnotherScreen() throws Exception {
        open(7);
        assertEquals(Arrays.asList("March 2", "March 5"), dates());

        mActivity.addFragmentToContainer(new Fragment());
        mActivity.getSupportFragmentManager().executePendingTransactions();
        settle();
        mActivity.getSupportFragmentManager().popBackStackImmediate();
        waitForLoad(2);
        assertEquals(Arrays.asList("March 2", "March 5"), dates());
    }
}
