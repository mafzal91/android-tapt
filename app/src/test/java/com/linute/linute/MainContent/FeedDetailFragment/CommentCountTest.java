package com.linute.linute.MainContent.FeedDetailFragment;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Looper;
import android.provider.Settings;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.linute.linute.API.API_Methods;
import com.linute.linute.MainContent.DiscoverFragment.Post;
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
import org.robolectric.shadows.ShadowDialog;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** The number of comments on an open post. */
@RunWith(AndroidJUnit4.class)
public class CommentCountTest {

    private final OkHttpClient mRealClient = API_Methods.CLIENT;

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
            String path = chain.request().url().encodedPath();
            boolean known = path.contains("/events/post") || path.contains("/comments/first");
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(known ? 200 : 500).message("")
                    .body(ResponseBody.create(post().toString(), MediaType.get("application/json"))).build();
        }).build();
    }

    @After
    public void tearDown() {
        API_Methods.CLIENT.dispatcher().executorService().shutdown();
        API_Methods.CLIENT = mRealClient;
    }

    private static JSONObject post() {
        try {
            return new JSONObject().put("id", "post").put("type", Post.POST_TYPE_STATUS)
                    .put("title", "Hello").put("privacy", 0).put("date", "")
                    .put("images", new JSONArray()).put("videos", new JSONArray())
                    .put("owner", new JSONObject().put("id", "them").put("fullName", "Jo Doe").put("profileImage", ""))
                    .put("anonymousImage", "").put("isAnonymousCommentsDisabled", false).put("isCommentsDisabled", false)
                    .put("numberOfLikes", 0).put("numberOfComments", 2).put("isLiked", false)
                    .put("comments", new JSONArray().put(comment("first")).put(comment("second")));
        } catch (JSONException e) {
            throw new AssertionError(e);
        }
    }

    private static JSONObject comment(String id) throws JSONException {
        return new JSONObject().put("id", id).put("text", id).put("privacy", 0).put("date", "")
                .put("anonymousImage", "").put("userMentions", new JSONArray()).put("images", new JSONArray())
                .put("owner", new JSONObject().put("id", "me").put("fullName", "Me").put("profileImage", ""));
    }

    @Test
    public void deletingACommentLowersTheNumber() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.getSupportFragmentManager().executePendingTransactions();
        FeedDetailPage page = FeedDetailPage.newInstance(new Post(post()));
        activity.addFragmentToContainer(page);
        activity.getSupportFragmentManager().executePendingTransactions();
        waitForNumber(page, "2");
        waitForRows(page, 3);

        page.deleteComment(1, "first");
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(DialogInterface.BUTTON_POSITIVE).performClick();

        waitForRows(page, 2);
        waitForNumber(page, "1");
    }

    private void waitForRows(FeedDetailPage page, int rows) throws Exception {
        RecyclerView list = page.getView().findViewById(R.id.feed_detail_recyc);
        for (int i = 0; i < 300 && list.getAdapter().getItemCount() != rows; i++) idle();
        assertEquals(rows, list.getAdapter().getItemCount());
    }

    private void waitForNumber(FeedDetailPage page, String number) throws Exception {
        String shown = null;
        for (int i = 0; i < 100 && !number.equals(shown); i++) {
            idle();
            TextView text = page.getView().findViewById(R.id.postNumComments);
            shown = text == null ? null : text.getText().toString();
        }
        assertEquals(number, shown);
    }

    private void idle() throws Exception {
        shadowOf(Looper.getMainLooper()).idle();
        Thread.sleep(10);
    }
}
