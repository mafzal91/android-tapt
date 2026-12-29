package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.API.API_Methods;
import com.linute.linute.MainContent.DiscoverFragment.Post;
import com.linute.linute.MainContent.FeedDetailFragment.Comment;
import com.linute.linute.R;
import com.linute.linute.Socket.TaptSocket;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

import java.net.URI;
import java.util.TimerTask;

import io.socket.client.Ack;
import io.socket.client.AckWithTimeout;
import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/** Blocking someone from the menu of a post or a comment. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class BlockHelperTest {

    private Activity mActivity;
    private String mEvent;
    private JSONObject mSent;
    private AckWithTimeout mAck;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
                .putString("userToken", "token").commit();
        mActivity = Robolectric.buildActivity(Activity.class).setup().get();

        TaptSocket.clear();
        TaptSocket.initSocketConnection(context);
        // never connects, and keeps what the app sends
        ReflectionHelpers.setField(TaptSocket.getInstance(), "mSocket",
                new Socket(new Manager(URI.create("http://tapt.test")), "/", null) {
                    @Override
                    public Emitter emit(String event, Object[] args, Ack ack) {
                        mEvent = event;
                        mSent = (JSONObject) args[0];
                        mAck = (AckWithTimeout) ack;
                        return this;
                    }
                });
        ShadowToast.reset();
    }

    @After
    public void tearDown() {
        TaptSocket.clear();
    }

    @Test
    public void anonymousPost_blocksItsAuthor() throws Exception {
        confirm(BlockHelper.blockUserFromPostDialog(mActivity, post(1)));
        assertSent("author", "event", "p1");
    }

    @Test
    public void anonymousComment_blocksItsAuthor() throws Exception {
        confirm(BlockHelper.blockUserFromCommentDialog(mActivity, comment(1)));
        assertSent("author", "comment", "c1");
    }

    @Test
    public void namedPostOrComment_blocksThePerson() throws Exception {
        confirm(BlockHelper.blockUserFromPostDialog(mActivity, post(0)));
        assertSent("real", "user", "u1");

        confirm(BlockHelper.blockUserFromCommentDialog(mActivity, comment(0)));
        assertSent("real", "user", "u1");
    }

    @Test
    public void theQuestionNamesThePerson_orSaysThatTheyAreAnonymous() {
        assertQuestion("Block this Anon?", BlockHelper.blockUserFromPostDialog(mActivity, post(1)));
        assertQuestion("Block Jo Doe?", BlockHelper.blockUserFromPostDialog(mActivity, post(0)));
        assertQuestion("Block this Anon?", BlockHelper.blockUserFromCommentDialog(mActivity, comment(1)));
        assertQuestion("Block Jo Doe?", BlockHelper.blockUserFromCommentDialog(mActivity, comment(0)));
    }

    private static void assertQuestion(String title, AlertDialog dialog) {
        assertFalse("whoever asked for it shows it", dialog.isShowing());
        dialog.show();
        assertEquals(title, shadowOf(dialog).getTitle());
        assertEquals("You will not see any posts or comments from this user", shadowOf(dialog).getMessage());
        assertEquals("Block", dialog.getButton(DialogInterface.BUTTON_POSITIVE).getText());
        assertEquals("Cancel", dialog.getButton(DialogInterface.BUTTON_NEGATIVE).getText());
        dialog.dismiss();
    }

    @Test
    public void cancel_sendsNothing() {
        AlertDialog dialog = BlockHelper.blockUserFromPostDialog(mActivity, post(1));
        dialog.show();
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertNull(mEvent);
    }

    @Test
    public void whenItWorked_showsNoError() throws Exception {
        confirm(BlockHelper.blockUserFromPostDialog(mActivity, post(1)));
        answer(new JSONObject("{\"ok\":true,\"anonymous\":true,\"blocked\":true}"));
        assertNull(ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void whenRefused_showsTheServersReason() throws Exception {
        confirm(BlockHelper.blockUserFromPostDialog(mActivity, post(1)));
        answer(new JSONObject("{\"ok\":false,\"code\":\"CONTENT_NOT_FOUND\",\"error\":\"No such post\"}"));
        assertEquals("No such post", ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void whenNotStored_orAnsweredWithNothing_showsAnError() throws Exception {
        String error = mActivity.getString(R.string.error_communicating_server);

        confirm(BlockHelper.blockUserFromPostDialog(mActivity, post(1)));
        answer(new JSONObject("{\"ok\":true,\"blocked\":false}"));
        assertEquals(error, ShadowToast.getTextOfLatestToast());

        ShadowToast.reset();
        confirm(BlockHelper.blockUserFromPostDialog(mActivity, post(1)));
        answer();
        assertEquals(error, ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void whenThereIsNoAnswer_saysThereIsNoConnection() {
        confirm(BlockHelper.blockUserFromCommentDialog(mActivity, comment(1)));
        mAck.onTimeout();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(mActivity.getString(R.string.bad_connection_text), ShadowToast.getTextOfLatestToast());
    }

    /** A lost connection says so without stopping the timer. */
    @Test
    public void whenThereIsNoAnswer_saysItOnlyOnce() {
        confirm(BlockHelper.blockUserFromPostDialog(mActivity, post(1)));
        assertEquals(10_000L, (long) ReflectionHelpers.getField(mAck, "timeout"));
        mAck.onTimeout();
        assertThrows("the timer is stopped", IllegalStateException.class, () -> mAck.schedule(new TimerTask() {
            @Override
            public void run() {
            }
        }));
    }

    @Test
    public void whenTheAnswerIsNotJson_showsAnError() {
        for (Object answer : new Object[]{null, "no", 5}) {
            ShadowToast.reset();
            confirm(BlockHelper.blockUserFromPostDialog(mActivity, post(1)));
            answer(answer);
            assertEquals(mActivity.getString(R.string.error_communicating_server), ShadowToast.getTextOfLatestToast());
        }
    }

    private void confirm(AlertDialog dialog) {
        dialog.show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void answer(Object... args) {
        mAck.call(args);
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void assertSent(String kind, String idName, String id) throws Exception {
        assertEquals(API_Methods.VERSION + ":users:block:" + kind, mEvent);
        assertEquals(2, mSent.length());
        assertTrue(mSent.getBoolean("block"));
        assertEquals(id, mSent.getString(idName));
    }

    private static Post post(int privacy) {
        try {
            return new Post(content("p1", privacy)
                    .put("type", 0).put("title", "hi").put("date", "")
                    .put("isAnonymousCommentsDisabled", false));
        } catch (JSONException e) {
            throw new AssertionError(e);
        }
    }

    private static Comment comment(int privacy) {
        try {
            return new Comment(content("c1", privacy).put("text", "hi").put("userMentions", new JSONArray()));
        } catch (JSONException e) {
            throw new AssertionError(e);
        }
    }

    // the server leaves the owner of anonymous content empty
    private static JSONObject content(String id, int privacy) throws JSONException {
        JSONObject owner = new JSONObject();
        if (privacy == 0) owner.put("id", "u1").put("fullName", "Jo Doe").put("profileImage", "");
        return new JSONObject().put("id", id).put("privacy", privacy).put("owner", owner)
                .put("anonymousImage", "").put("images", new JSONArray());
    }
}
