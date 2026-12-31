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
import org.robolectric.util.ReflectionHelpers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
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
    /** The server answers once this is open. */
    private CountDownLatch mAnswer = new CountDownLatch(0);
    /** The same for older messages. */
    private CountDownLatch mOlder = new CountDownLatch(0);
    /** What the server answers for older messages. 0 is no connection. */
    private volatile int mOlderCode = 200;
    private volatile String mSecondDay = "2020-03-05";
    /** The college of the other person, as the server sends it. */
    private volatile Object mTheirCollege = new JSONObject(Collections.singletonMap("name", "College"));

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
            String skip = chain.request().url().queryParameter("skip"), limit = chain.request().url().queryParameter("limit");
            if (chat) {
                try {
                    (skip == null ? mAnswer : mOlder).await();
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
                mLoaded.incrementAndGet();
            }
            int code = !chat ? 500 : skip == null ? 200 : mOlderCode;
            if (code == 0) throw new IOException("no connection");
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(code).message("")
                    .body(ResponseBody.create(chat ? chat(skip, limit).toString() : "{}", MediaType.get("application/json"))).build();
        }).build();
    }

    @After
    public void tearDown() {
        API_Methods.CLIENT.dispatcher().executorService().shutdown();
        API_Methods.CLIENT = mRealClient;
    }

    /**
     * The newest 20 messages, or the ones that are asked for. Half of the messages in the chat are from one day, the
     * others from another day.
     */
    private JSONObject chat(String skip, String limit) {
        int first = skip == null ? Math.max(mMessages - 20, 0) : Integer.parseInt(skip);
        int end = Math.min(first + (limit == null ? 20 : Integer.parseInt(limit)), mMessages);
        try {
            JSONArray messages = new JSONArray();
            for (int i = first; i < end; i++) {
                String day = i < mMessages / 2 ? "2020-03-02" : mSecondDay;
                messages.put(message(i, day + "T12:" + (10 + i) + ":00.000Z"));
            }
            return new JSONObject().put("messages", messages).put("skip", first)
                    .put("room", new JSONObject().put("users", new JSONArray().put(user("them").put("college", mTheirCollege))).put("type", 0)
                            .put("name", "").put("profileImage", new JSONObject().put("original", ""))
                            .put("unMuteAt", "").put("isMuted", false));
        } catch (JSONException e) {
            throw new AssertionError(e);
        }
    }

    private static JSONObject message(int i, String date) throws JSONException {
        return new JSONObject().put("id", "m" + i).put("room", "room").put("text", "Message " + i).put("date", date)
                .put("type", 0).put("read", new JSONArray().put("me")).put("images", new JSONArray())
                .put("videos", new JSONArray()).put("owner", user(i % 2 == 0 ? "them" : "me"));
    }

    private static JSONObject user(String id) throws JSONException {
        return new JSONObject().put("id", id).put("firstName", "Jo").put("lastName", "Doe").put("profileImage", "")
                .put("college", new JSONObject().put("name", "College"));
    }

    @Test
    public void loadsWithSomeoneWithoutACollege() throws Exception {
        mTheirCollege = JSONObject.NULL;
        open(4);
        assertEquals(rowsFrom(0), rows());
        List<User> users = ReflectionHelpers.getField(mChat, "mUsers");
        assertEquals("", users.get(0).collegeName);
    }

    @Test
    public void readsTheCollegeOfTheOtherPerson() throws Exception {
        open(4);
        List<User> users = ReflectionHelpers.getField(mChat, "mUsers");
        assertEquals("College", users.get(0).collegeName);
    }

    private void open(int messages) throws Exception {
        start(messages);
        waitForLoad(1);
    }

    private void start(int messages) {
        mMessages = messages;
        mActivity = Robolectric.buildActivity(MainActivity.class).setup().get();
        mActivity.getSupportFragmentManager().executePendingTransactions();
        mChat = ChatFragment.newInstance("room", "Jo", "Doe", "them");
        mActivity.addFragmentToContainer(mChat);
        mActivity.getSupportFragmentManager().executePendingTransactions();
    }

    private void waitForLoad(int times) throws Exception {
        for (int i = 0; i < 500; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            if (mLoaded.get() >= times && API_Methods.CLIENT.dispatcher().runningCallsCount() == 0) break;
            Thread.sleep(10);
        }
        settle();
        assertEquals(times, mLoaded.get());
    }

    private static void settle() {
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS);
    }

    /** The keyboard takes away the lower part of the window, sometimes in more than one step. */
    private void setHeight(int height) {
        ViewGroup.LayoutParams params = mChat.getView().getLayoutParams();
        params.height = height;
        mChat.getView().setLayoutParams(params);
    }

    private void openKeyboard() {
        int height = mChat.getView().getHeight();
        for (int step = 1; step <= 5; step++) {
            setHeight(height - height / 10 * step);
            shadowOf(Looper.getMainLooper()).idle();
        }
        settle();
    }

    /** Looks at the list after each single layout, before anything could put it right. */
    private List<String> placesWithoutTheNewest() {
        List<String> wrong = new ArrayList<>();
        list().addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            if (lastRow() > 0 && lastVisible() != lastRow()) wrong.add((b - t) + " high: " + lastVisible() + " of " + lastRow());
        });
        return wrong;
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

    /** All of the list, also what is not on the screen: the messages, and the dates between them. */
    private List<String> rows() {
        List<Chat> chats = ReflectionHelpers.getField(mChat, "mChatList");
        List<String> rows = new ArrayList<>();
        for (Chat chat : chats) rows.add(chat.getMessage());
        return rows;
    }

    /** The messages up to the last one, each day with its date line above its first message. */
    private List<String> rowsFrom(int first) {
        List<String> rows = new ArrayList<>();
        for (int i = first; i < mMessages; i++) {
            if (i == first || i == mMessages / 2) rows.add(i < mMessages / 2 ? "March 2" : "March 5");
            rows.add("Message " + i);
        }
        return rows;
    }

    /** Where the lower end of each message on the screen is. */
    private Map<String, Integer> places() {
        Map<String, Integer> places = new HashMap<>();
        RecyclerView list = list();
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            int position = list.getChildAdapterPosition(row);
            if (position > 0 && row.findViewById(R.id.text_date) == null) {
                places.put(ReflectionHelpers.<List<Chat>>getField(mChat, "mChatList").get(position - 1).getMessage(), row.getBottom());
            }
        }
        return places;
    }

    private void waitFor(int answers) throws Exception {
        for (int i = 0; i < 500 && mLoaded.get() < answers; i++) Thread.sleep(10);
        assertEquals(answers, mLoaded.get());
    }

    private static final List<String> NONE = Collections.emptyList();

    @Test
    public void theNewestMessageStaysVisibleWhileTheKeyboardOpens() throws Exception {
        open(30);
        assertEquals(lastRow(), lastVisible());
        List<String> wrong = placesWithoutTheNewest();

        openKeyboard();
        assertEquals(lastRow(), lastVisible());
        assertEquals(NONE, wrong);
    }

    @Test
    public void alsoWhenAllMessagesFittedBefore() throws Exception {
        open(7);
        assertEquals(lastRow() + 1, list().getChildCount());
        assertEquals(lastRow(), lastVisible());
        List<String> wrong = placesWithoutTheNewest();

        openKeyboard();
        assertTrue("the messages may not fit any more", firstVisible() > 1);
        assertEquals(lastRow(), lastVisible());
        assertEquals(NONE, wrong);
    }

    /** After a cold start the messages can come before, while or after the keyboard opens. */
    @Test
    public void alsoWhenTheMessagesComeMeanwhile() throws Exception {
        for (int stepsBefore = 0; stepsBefore <= 5; stepsBefore++) {
            mLoaded.set(0);
            mAnswer = new CountDownLatch(1);
            start(7);
            shadowOf(Looper.getMainLooper()).idle();
            List<String> wrong = placesWithoutTheNewest();
            int height = mChat.getView().getHeight();
            for (int step = 1; step <= 5; step++) {
                if (step == stepsBefore + 1) answerNow();
                setHeight(height - height / 10 * step);
                shadowOf(Looper.getMainLooper()).idle();
            }
            if (stepsBefore == 5) answerNow();
            waitForLoad(1);

            assertEquals(stepsBefore + " steps before", lastRow(), lastVisible());
            assertEquals(stepsBefore + " steps before", NONE, wrong);
        }
    }

    /** The answer is there, but the main thread hasn't handled it yet. */
    private void answerNow() throws Exception {
        mAnswer.countDown();
        for (int i = 0; i < 500 && (mLoaded.get() == 0 || API_Methods.CLIENT.dispatcher().runningCallsCount() > 0); i++) Thread.sleep(10);
    }

    /** The lowest message they see stays right above the keyboard. */
    @Test
    public void whoReadsOlderMessagesStaysThere() throws Exception {
        open(30);
        list().scrollBy(0, -10000);
        waitForLoad(2); // the older ones
        list().scrollBy(0, 70);
        settle();
        int height = mChat.getView().getHeight();
        int first = firstVisible();
        int top = list().getChildAt(0).getTop();
        int last = lastVisible();
        assertFalse(last == lastRow());
        List<Integer> seen = new ArrayList<>();
        list().addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> seen.add(lastVisible()));

        openKeyboard();
        assertTrue(seen.size() >= 5);
        assertEquals(Collections.nCopies(seen.size(), last), seen);

        setHeight(height);
        settle();
        assertEquals("back as it was", first, firstVisible());
        assertEquals(top, list().getChildAt(0).getTop());
    }

    @Test
    public void whoCameBackDownSeesTheNewestAgain() throws Exception {
        open(30);
        list().scrollBy(0, -10000);
        waitForLoad(2); // the older ones
        list().scrollBy(0, 10000);
        settle();
        List<String> wrong = placesWithoutTheNewest();

        openKeyboard();
        assertEquals(lastRow(), lastVisible());
        assertEquals(NONE, wrong);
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

    /** The older messages can end in the middle of a day, or with a day. */
    @Test
    public void olderMessagesComeAboveTheOthers() throws Exception {
        for (int messages : new int[]{30, 40}) {
            mLoaded.set(0);
            mOlder = new CountDownLatch(1);
            open(messages);
            assertEquals(rowsFrom(messages - 20), rows());
            list().scrollBy(0, -10000);
            settle();
            Map<String, Integer> before = places();
            assertTrue(before.size() > 3);

            mOlder.countDown();
            waitForLoad(2);
            assertEquals(rowsFrom(0), rows());
            Map<String, Integer> after = places();
            after.keySet().retainAll(before.keySet());
            assertEquals("nothing moves for the reader", before, after);
        }
    }

    /** They go to another screen while older messages load, and come back. The old page can come before or after the new list. */
    @Test
    public void anOlderPageFromBeforeAReloadIsDropped() throws Exception {
        for (boolean pageFirst : new boolean[]{true, false}) {
            mLoaded.set(0);
            mAnswer = new CountDownLatch(0);
            mOlder = new CountDownLatch(1);
            open(30);
            list().scrollBy(0, -10000);
            settle();
            mActivity.addFragmentToContainer(new Fragment());
            mActivity.getSupportFragmentManager().executePendingTransactions();
            settle();
            mAnswer = new CountDownLatch(1);
            mActivity.getSupportFragmentManager().popBackStackImmediate();
            shadowOf(Looper.getMainLooper()).idle();

            // Both answers are there before the main thread handles one of them
            (pageFirst ? mOlder : mAnswer).countDown();
            waitFor(2);
            Thread.sleep(200);
            (pageFirst ? mAnswer : mOlder).countDown();
            waitFor(3);
            for (int i = 0; i < 20; i++) {
                settle();
                Thread.sleep(10);
            }
            assertEquals("page first: " + pageFirst, rowsFrom(10), rows());

            // And it can still be loaded
            list().scrollBy(0, -10000);
            waitForLoad(4);
            assertEquals("page first: " + pageFirst, rowsFrom(0), rows());
        }
    }

    /** The new list has arrived, but is not on the screen yet, and someone scrolls to the top of the old one. */
    @Test
    public void theOldListDoesNotAskForOlderMessagesOfTheNewOne() throws Exception {
        open(30);
        mActivity.addFragmentToContainer(new Fragment());
        mActivity.getSupportFragmentManager().executePendingTransactions();
        settle();
        mAnswer = new CountDownLatch(1);
        mActivity.getSupportFragmentManager().popBackStackImmediate();
        settle();

        mAnswer.countDown();
        waitFor(2);
        for (int i = 0; i < 500 && API_Methods.CLIENT.dispatcher().runningCallsCount() > 0; i++) Thread.sleep(10);
        list().scrollBy(0, -10000); // the main thread has not handled the answer
        waitForLoad(3);
        assertEquals(rowsFrom(10), rows());

        list().scrollBy(0, -10000);
        waitForLoad(4);
        assertEquals(rowsFrom(0), rows());
    }

    @Test
    public void olderMessagesLoadAgainAfterAFailure() throws Exception {
        for (int code : new int[]{0, 500}) {
            mLoaded.set(0);
            mOlderCode = code;
            open(30);
            list().scrollBy(0, -10000);
            waitForLoad(2);
            assertEquals("code " + code, rowsFrom(10), rows());

            mOlderCode = 200;
            list().scrollBy(0, 10000);
            settle();
            list().scrollBy(0, -10000);
            waitForLoad(3);
            assertEquals("code " + code, rowsFrom(0), rows());
        }
    }

    /** The same day of the month is another day in another month. */
    @Test
    public void eachDayHasItsDateLine() throws Exception {
        mSecondDay = "2020-04-02";
        open(4);
        List<String> rows = new ArrayList<>(Arrays.asList("March 2", "Message 0", "Message 1", "April 2", "Message 2", "Message 3"));
        assertEquals(rows, rows());

        receive(4, "2020-05-02T12:00:00.000Z");
        receive(6, "2020-05-02T12:01:00.000Z");
        rows.addAll(Arrays.asList("May 2", "Message 4", "Message 6"));
        assertEquals(rows, rows());

        // From another phone of the user
        receive(7, "2020-06-02T12:00:00.000Z");
        rows.addAll(Arrays.asList("June 2", "Message 7"));
        assertEquals(rows, rows());
    }

    /** The chat stays open over midnight. The line above yesterday's messages said "Today" until then. */
    @Test
    public void myFirstMessageOfADayHasADateLine() throws Exception {
        open(4);
        List<Chat> chats = ReflectionHelpers.getField(mChat, "mChatList");
        Chat old = chats.get(3), today = new Chat("room", old.getDate(), "me", "-1", "Today", true, true);
        today.setType(Chat.TYPE_DATE_HEADER);
        chats.set(3, today);

        for (String text : new String[]{"Hello", "Again"}) {
            ReflectionHelpers.callInstanceMethod(mChat, "attemptSend", ReflectionHelpers.ClassParameter.from(String.class, text));
            settle();
        }
        assertEquals(Arrays.asList("March 2", "Message 0", "Message 1", "March 5", "Message 2", "Message 3", "Today", "Hello", "Again"), rows());
        assertEquals(Arrays.asList("March 2", "March 5", "Today"), dates());
        assertEquals(lastRow(), lastVisible());
    }

    private void receive(int i, String date) throws Exception {
        ReflectionHelpers.callInstanceMethod(mChat, "addMessage", ReflectionHelpers.ClassParameter.from(JSONObject.class, message(i, date)));
        settle();
    }
}
