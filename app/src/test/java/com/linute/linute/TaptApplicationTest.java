package com.linute.linute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Application;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.API.API_Methods;
import com.linute.linute.API.SessionExpiry;
import com.linute.linute.AnonChat.AnonChatNotifications;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;
import com.linute.linute.UtilsAndHelpers.SystemBars;
import com.linute.linute.UtilsAndHelpers.VideoClasses.SingleVideoPlaybackManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import io.reactivex.rxjava3.exceptions.UndeliverableException;
import io.reactivex.rxjava3.plugins.RxJavaPlugins;

/** What is ready before anything else in the app runs, also when a push or an upload starts it. */
@RunWith(AndroidJUnit4.class)
@Config(application = TaptApplication.class)
public class TaptApplicationTest {

    private final Application mApp = ApplicationProvider.getApplicationContext();
    private final String mHost = API_Methods.HOST;
    private final String mVersion = API_Methods.VERSION;
    private final Thread mThread = Thread.currentThread();
    private final Thread.UncaughtExceptionHandler mHandler = mThread.getUncaughtExceptionHandler();
    private final List<Throwable> mCrashes = new ArrayList<>();

    @Before
    public void setUp() {
        mThread.setUncaughtExceptionHandler((thread, e) -> {
            assertSame(mThread, thread);
            mCrashes.add(e);
        });
    }

    @After
    public void tearDown() {
        mThread.setUncaughtExceptionHandler(mHandler);
        RxJavaPlugins.reset();
        API_Methods.HOST = mHost;
        API_Methods.VERSION = mVersion;
        ReflectionHelpers.setStaticField(SessionExpiry.class, "sAppContext", null);
        ReflectionHelpers.setStaticField(AnonChatNotifications.class, "app", null);
        ReflectionHelpers.setStaticField(SingleVideoPlaybackManager.class, "mSingleVideoPlaybackManager", null);
    }

    @Test
    public void androidFindsIt() {
        assertEquals("com.linute.linute.TaptApplication", mApp.getApplicationInfo().className);
    }

    @Test
    public void everythingIsReady() {
        assertSame(mApp, ReflectionHelpers.getStaticField(SessionExpiry.class, "sAppContext"));
        assertSame(mApp, ReflectionHelpers.getStaticField(AnonChatNotifications.class, "app"));
        assertNotNull(SingleVideoPlaybackManager.getInstance());

        ArrayList<Object> callbacks = ReflectionHelpers.getField(mApp, "mActivityLifecycleCallbacks");
        int bars = 0;
        for (Object callback : callbacks) if (callback instanceof SystemBars) bars++;
        assertEquals(1, bars);
    }

    /** The builds have the same address for both, unless a developer sets another one. */
    @Test
    public void knowsTheServer() {
        for (boolean isLive : new boolean[]{true, false}) {
            API_Methods.HOST = API_Methods.VERSION = "";
            mApp.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, 0)
                    .edit().putBoolean("is_live", isLive).commit();
            mApp.onCreate();
            assertEquals(isLive ? API_Methods.HOST_LIVE : API_Methods.HOST_DEV, API_Methods.HOST);
            assertEquals(isLive ? API_Methods.VERSION_LIVE : API_Methods.VERSION_DEV, API_Methods.VERSION);
        }
    }

    /** RxJava wraps what nobody waits for any more, but not what is a mistake in the app. */
    @Test
    public void anErrorAfterTheScreenClosedIsNoCrash() {
        RxJavaPlugins.onError(new IOException());
        RxJavaPlugins.onError(new UndeliverableException(new RuntimeException()));
        assertTrue(mCrashes.isEmpty());

        IllegalStateException mistake = new IllegalStateException();
        RxJavaPlugins.onError(mistake);
        assertEquals(List.of(mistake), mCrashes);
    }
}
