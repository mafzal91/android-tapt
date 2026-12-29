package com.linute.linute.MainContent.Global.Articles;

import static org.junit.Assert.assertSame;

import android.content.Context;
import android.os.Bundle;
import android.os.Parcel;
import android.provider.Settings;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.linute.linute.API.API_Methods;
import com.linute.linute.MainContent.DiscoverFragment.DiscoverHolderFragment;
import com.linute.linute.MainContent.MainActivity;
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
import org.robolectric.android.controller.ActivityController;

/** Android closes the app in the background while an article is open, and somebody comes back to it. */
@RunWith(AndroidJUnit4.class)
public class ArticleRestoreTest {

    @Before
    public void signIn() {
        Context context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean("isLoggedIn", true)
                .putString("userToken", "token").putString("userID", "me")
                .putString("collegeId", "college").putString("collegeName", "College").commit();
        Settings.Secure.putString(context.getContentResolver(), Settings.Secure.ANDROID_ID, "device");
        WorkManagerTestInitHelper.initializeTestWorkManager(context);
        TaptSocket.clear();
        API_Methods.HOST = "127.0.0.1";
    }

    private static Article article() throws JSONException {
        return new Article(new JSONObject()
                .put("id", "article").put("title", "Title").put("description", "").put("author", "Author")
                .put("date", "2026-11-28T12:00:00.000Z").put("source", "Example News").put("content", new JSONArray())
                .put("event", new JSONObject().put("id", "post").put("numberOfLikes", 2).put("numberOfComments", 1)
                        .put("isLiked", true).put("numberOfImpressions", 7).put("numberOfShares", 5)));
    }

    @Test
    public void theAppOpensOnTheFeed() throws Exception {
        ActivityController<MainActivity> old = Robolectric.buildActivity(MainActivity.class).setup();
        old.get().addFragmentToContainer(ArticleFragment.newInstance(article()));
        assertSame(ArticleFragment.class, shown(old.get()));

        Bundle state = new Bundle();
        old.pause().stop().saveInstanceState(state).destroy();
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup(asSavedByAndroid(state)).get();

        assertSame(DiscoverHolderFragment.class, shown(activity));
    }

    private static Class<?> shown(MainActivity activity) {
        activity.getSupportFragmentManager().executePendingTransactions();
        return activity.getSupportFragmentManager().findFragmentById(R.id.mainActivity_fragment_holder).getClass();
    }

    /** Only a trip through a parcel makes new objects. */
    private static Bundle asSavedByAndroid(Bundle state) {
        Parcel parcel = Parcel.obtain();
        parcel.writeBundle(state);
        parcel.setDataPosition(0);
        Bundle copy = parcel.readBundle(MainActivity.class.getClassLoader());
        parcel.recycle();
        return copy;
    }
}
