package com.linute.linute.MainContent.TaptUser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.test.core.app.ApplicationProvider;

import com.linute.linute.API.API_Methods;
import com.linute.linute.API.DeviceInfoSingleton;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.BaseFragment;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;
import com.linute.linute.UtilsAndHelpers.VideoClasses.SingleVideoPlaybackManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Someone else's profile when the server doesn't return it. */
@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class)
public class ProfileNotAvailableTest {

    private static final String PROFILE = "{\"id\":\"them\",\"firstName\":\"Jo\",\"lastName\":\"Doe\"}";
    private static final int NO_CONNECTION = 0;

    private final OkHttpClient mRealClient = API_Methods.CLIENT;
    private final AtomicInteger mAnswered = new AtomicInteger();
    private volatile int mProfileCode;
    private volatile String mProfileBody;
    private volatile int mPostsCode;

    private FragmentActivity mActivity;
    private TaptUserProfileFragment mFragment;
    private View mRoot;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
                .putString("userToken", "token").putString("userID", "me").commit();
        Settings.Secure.putString(context.getContentResolver(), Settings.Secure.ANDROID_ID, "device");
        // Neither may depend on which test ran before
        ReflectionHelpers.setStaticField(DeviceInfoSingleton.class, "mDeviceInfoSingleton", null);
        SingleVideoPlaybackManager.initManager(context);

        API_Methods.CLIENT = new OkHttpClient.Builder().addInterceptor(chain -> {
            boolean profile = chain.request().url().pathSegments().contains("users");
            int code = profile ? mProfileCode : mPostsCode;
            String body = profile ? mProfileBody : "{\"skip\":0,\"events\":[]}";
            mAnswered.incrementAndGet();
            if (code == NO_CONNECTION) throw new IOException("no connection");
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(code).message("").body(ResponseBody.create(body, MediaType.get("application/json"))).build();
        }).build();
    }

    @After
    public void tearDown() {
        API_Methods.CLIENT.dispatcher().executorService().shutdown();
        API_Methods.CLIENT = mRealClient;
    }

    private void open(int profileCode, String profileBody, int postsCode) throws Exception {
        start(profileCode, profileBody, postsCode);
        waitForBoth(2);
    }

    private void start(int profileCode, String profileBody, int postsCode) {
        answer(profileCode, profileBody, postsCode);
        ActivityController<FragmentActivity> controller = Robolectric.buildActivity(FragmentActivity.class);
        controller.get().setTheme(R.style.AppTheme);
        controller.setup();
        mActivity = controller.get();
        mFragment = TaptUserProfileFragment.newInstance("Jo Doe", "them");
        mActivity.getSupportFragmentManager().beginTransaction()
                .add(android.R.id.content, mFragment).commitNow();
        mRoot = mFragment.getView();
    }

    private void answer(int profileCode, String profileBody, int postsCode) {
        mProfileCode = profileCode;
        mProfileBody = profileBody;
        mPostsCode = postsCode;
    }

    private void waitForBoth(int answers) throws Exception {
        for (int i = 0; i < 500; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            if (mAnswered.get() >= answers && API_Methods.CLIENT.dispatcher().runningCallsCount() == 0) break;
            Thread.sleep(10);
        }
        assertEquals(answers, mAnswered.get());
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void assertShown(boolean notAvailable) {
        assertFalse(((SwipeRefreshLayout) mRoot.findViewById(R.id.profilefrag2_swipe_refresh)).isRefreshing());
        assertEquals(notAvailable ? View.VISIBLE : View.GONE, mRoot.findViewById(R.id.profile_not_available).getVisibility());
        assertEquals(notAvailable ? View.INVISIBLE : View.VISIBLE, mRoot.findViewById(R.id.prof_frag_rec).getVisibility());
    }

    @Test
    public void aProfileTheServerNoLongerReturnsSaysSo() throws Exception {
        open(404, "{}", 200);
        assertShown(true);
        assertEquals("This profile isn't available",
                ((TextView) mRoot.findViewById(R.id.profile_not_available)).getText().toString());
        assertEquals(0, ShadowToast.shownToastCount());
    }

    @Test
    public void alsoWhenItsPostsFail() throws Exception {
        open(404, "{}", 404);
        assertShown(true);
    }

    @Test
    public void anotherFailureAfterwardsShowsThePostsAgain() throws Exception {
        open(404, "{}", 200);
        answer(500, "oops", 200);
        // what pulling down does
        mFragment.setFragmentState(BaseFragment.FragmentState.NEEDS_UPDATING);
        mFragment.onResume();
        waitForBoth(4);
        assertShown(false);
    }

    @Test
    public void leavingBeforeTheFailureShowsNothing() throws Exception {
        start(500, "oops", 200);
        // The answers are in, but the main thread hasn't handled them yet
        for (int i = 0; i < 500 && API_Methods.CLIENT.dispatcher().runningCallsCount() > 0; i++) Thread.sleep(10);
        mActivity.getSupportFragmentManager().beginTransaction().remove(mFragment).commitNow();
        waitForBoth(2);
        assertEquals(0, ShadowToast.shownToastCount());
    }

    @Test
    public void aServerErrorStopsTheSpinner() throws Exception {
        open(500, "oops", 200);
        assertShown(false);
        assertEquals(1, ShadowToast.shownToastCount());
    }

    @Test
    public void anUnreadableAnswerStopsTheSpinner() throws Exception {
        open(200, "<html>", 200);
        assertShown(false);
        assertEquals(1, ShadowToast.shownToastCount());
    }

    @Test
    public void noConnectionStopsTheSpinner() throws Exception {
        open(NO_CONNECTION, "", NO_CONNECTION);
        assertShown(false);
        assertTrue(ShadowToast.shownToastCount() > 0);
    }

    @Test
    public void aProfileThatLoadsIsShown() throws Exception {
        open(200, PROFILE, 200);
        assertShown(false);
        assertEquals(0, ShadowToast.shownToastCount());
    }
}
