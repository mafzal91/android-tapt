package com.linute.linute.MainContent.Global;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.provider.Settings;

import androidx.fragment.app.Fragment;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.linute.linute.API.API_Methods;
import com.linute.linute.MainContent.Global.Articles.Article;
import com.linute.linute.MainContent.Global.Articles.ArticleFragment;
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
import org.robolectric.util.ReflectionHelpers;

import java.net.URI;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import io.reactivex.rxjava3.schedulers.Schedulers;
import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/** A tap on an article in Global. */
@RunWith(AndroidJUnit4.class)
public class OpenArticleTest {

    private static final String SOURCE = "https://example.com/news";

    private final List<JSONObject> mViews = new CopyOnWriteArrayList<>();
    private Application mApplication;
    private MainActivity mActivity;
    private GlobalFragment mGlobal;

    @Before
    public void openGlobal() {
        mApplication = ApplicationProvider.getApplicationContext();
        mApplication.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean("isLoggedIn", true)
                .putString("userToken", "token").putString("userID", "me")
                .putString("collegeId", "college").putString("collegeName", "College").commit();
        Settings.Secure.putString(mApplication.getContentResolver(), Settings.Secure.ANDROID_ID, "device");
        WorkManagerTestInitHelper.initializeTestWorkManager(mApplication);
        API_Methods.HOST = "127.0.0.1";

        TaptSocket.clear();
        TaptSocket.initSocketConnection(mApplication);
        // never connects, and keeps the views the app sends
        ReflectionHelpers.setField(TaptSocket.getInstance(), "mSocket",
                new Socket(new Manager(URI.create("http://tapt.test")), "/", null) {
                    @Override
                    public Socket connect() {
                        return this;
                    }

                    @Override
                    public Emitter emit(String event, Object... args) {
                        if (event.equals(API_Methods.VERSION + ":posts:impressions")) mViews.add((JSONObject) args[0]);
                        return this;
                    }
                });

        mActivity = Robolectric.buildActivity(MainActivity.class).setup().get();
        mGlobal = new GlobalFragment();
        mActivity.addFragmentToContainer(mGlobal);
        assertSame(mGlobal, shown());
        shadowOf(mApplication).clearNextStartedActivities();
        mViews.clear();
    }

    @After
    public void tearDown() {
        TaptSocket.clear();
    }

    private Fragment shown() {
        mActivity.getSupportFragmentManager().executePendingTransactions();
        return mActivity.getSupportFragmentManager().findFragmentById(R.id.mainActivity_fragment_holder);
    }

    private static Article article(boolean showSource, String source) throws JSONException {
        return new Article(new JSONObject()
                .put("id", "article").put("title", "Title").put("description", "").put("author", "Author")
                .put("date", "2026-11-28T12:00:00.000Z").put("source", source).put("showSource", showSource)
                .put("content", new JSONArray())
                .put("event", new JSONObject().put("id", "post").put("numberOfLikes", 2).put("numberOfComments", 1)
                        .put("isLiked", true).put("numberOfImpressions", 7).put("numberOfShares", 5)));
    }

    /** The view belongs to the article's post, and is counted once wherever the article opens. */
    private void assertOneView() throws Exception {
        assertViews(1);
    }

    private void assertViews(int count) throws Exception {
        // Views are sent one after the other on this thread, so all of them are out after this
        CountDownLatch sent = new CountDownLatch(1);
        Schedulers.single().scheduleDirect(sent::countDown);
        assertTrue(sent.await(10, TimeUnit.SECONDS));

        assertEquals(count, mViews.size());
        for (JSONObject view : mViews) {
            assertEquals("me", view.getString("user"));
            assertEquals("[\"post\"]", view.getJSONArray("events").toString());
            assertEquals("nothing else is sent", 2, view.length());
        }
    }

    private void assertSourcesOpened(int count) {
        for (int i = 0; i < count; i++) {
            assertEquals(SOURCE, shadowOf(mApplication).getNextStartedActivity().getDataString());
        }
        assertNull("no more than that", shadowOf(mApplication).getNextStartedActivity());
    }

    private void assertArticleOpened() throws Exception {
        assertSame(ArticleFragment.class, shown().getClass());
        assertNull(shadowOf(mApplication).getNextStartedActivity());
        assertOneView();
    }

    @Test
    public void opensTheSourceInTheBrowser() throws Exception {
        mGlobal.goToTrend(article(true, SOURCE));

        Intent browser = shadowOf(mApplication).getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW, browser.getAction());
        assertEquals(SOURCE, browser.getDataString());
        assertNull("only once", shadowOf(mApplication).getNextStartedActivity());
        assertSame("Global stays behind it", mGlobal, shown());
        assertOneView();
    }

    @Test
    public void quickTapsOpenTheSourceOnce() throws Exception {
        Article article = article(true, SOURCE);
        mGlobal.goToTrend(article);
        mGlobal.goToTrend(article);
        shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS);
        mGlobal.goToTrend(article);

        assertSourcesOpened(1);
        assertSame("nor does the article open", mGlobal, shown());
        assertOneView();
    }

    @Test
    public void aSecondVisitOpensTheSourceAgain() throws Exception {
        Article article = article(true, SOURCE);
        mGlobal.goToTrend(article);
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS);
        mGlobal.goToTrend(article);

        assertSourcesOpened(2);
        assertViews(2);
    }

    @Test
    public void opensTheArticle() throws Exception {
        mGlobal.goToTrend(article(false, SOURCE));
        assertArticleOpened();
    }

    @Test
    public void opensTheArticle_whenTheSourceIsNoWebAddress() throws Exception {
        mGlobal.goToTrend(article(true, "Example News"));
        assertArticleOpened();
    }

    @Test
    public void opensTheArticle_onAPhoneWithoutABrowser() throws Exception {
        shadowOf(mApplication).checkActivities(true);
        mGlobal.goToTrend(article(true, SOURCE));
        assertArticleOpened();
    }
}
