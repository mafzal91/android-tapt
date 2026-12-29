package com.linute.linute.API;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.Configuration;
import androidx.work.ListenableWorker.Result;
import androidx.work.NetworkType;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.testing.SynchronousExecutor;
import androidx.work.testing.TestListenableWorkerBuilder;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import com.linute.linute.Socket.TaptSocket;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadow.api.Shadow;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;

/** How the push token gets from Firebase to the phone and the server, in {@link PushDevices} and {@link PushRegistration}. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class, shadows = PushTokenTest.Messaging.class,
        instrumentedPackages = "com.google.firebase.messaging")
public class PushTokenTest {

    /** Stands in for Firebase, which would ask Google for a token. */
    @Implements(FirebaseMessaging.class)
    public static class Messaging {
        static Task<String> token;
        static int deleted;

        @Implementation
        protected static FirebaseMessaging getInstance() {
            return Shadow.newInstanceOf(FirebaseMessaging.class);
        }

        @Implementation
        protected Task<String> getToken() {
            return token;
        }

        @Implementation
        protected Task<Void> deleteToken() {
            deleted++;
            return Tasks.forResult(null);
        }
    }

    @Rule
    public final FakeServer mServer = new FakeServer();

    private final Context mContext = FakeServer.context();
    private int mDone;

    @Before
    public void setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(mContext,
                new Configuration.Builder().setExecutor(new SynchronousExecutor()).build());
        // A build has Firebase only when it has its settings file. Here each test decides.
        FirebaseApp.clearInstancesForTest();
        Messaging.token = null;
        Messaging.deleted = 0;
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true).putString("GCM_TOKEN", "saved").commit();
        TaptSocket.clear();
    }

    @After
    public void tearDown() {
        FirebaseApp.clearInstancesForTest();
        TaptSocket.clear();
    }

    private void useFirebase(Task<String> token) {
        FirebaseApp.initializeApp(mContext, new FirebaseOptions.Builder()
                .setApplicationId("1:1:android:1").setApiKey("none").setProjectId("none").build());
        Messaging.token = token;
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static String savedToken() {
        return FakeServer.preferences().getString("GCM_TOKEN", null);
    }

    private List<WorkInfo> jobs() throws Exception {
        return WorkManager.getInstance(mContext).getWorkInfosForUniqueWork("register-push-device").get();
    }

    private Result run() {
        return TestListenableWorkerBuilder.from(mContext, PushDevices.RegisterWorker.class).build().doWork();
    }

    // The job

    /** WorkManager keeps this name on the phone. With another one, a waiting job would be lost. */
    @Test
    public void theJobKeepsItsNames() {
        assertEquals("com.linute.linute.API.PushDevices$RegisterWorker", PushDevices.RegisterWorker.class.getName());
        assertEquals("register-push-device", PushDevices.REGISTER_WORK);
        assertEquals("pushDeviceSentAt", PushDevices.LAST_SENT);
        assertEquals("GCM_TOKEN", QuickstartPreferences.OUR_TOKEN);
        assertEquals(24 * 60 * 60 * 1000L, PushDevices.REFRESH_INTERVAL);
    }

    @Test
    public void theJobWaitsForANetworkAndOnlyTheLatestCounts() throws Exception {
        PushDevices.register(mContext);
        WorkInfo first = jobs().get(0);
        assertEquals(WorkInfo.State.ENQUEUED, first.getState());
        assertEquals(NetworkType.CONNECTED, first.getConstraints().getRequiredNetworkType());
        assertTrue(first.getTags().contains(PushDevices.RegisterWorker.class.getName()));

        PushDevices.register(mContext);
        assertEquals(1, jobs().size());
        assertFalse(first.getId().equals(jobs().get(0).getId()));
        mServer.assertNothingMore();

        WorkManagerTestInitHelper.getTestDriver(mContext).setAllConstraintsMet(jobs().get(0).getId());
        mServer.assertSent("PUT", "devices/", "{\"deviceToken\":\"saved\",\"udid\":\"device\",\"platform\":\"android\"}");
        mServer.assertNothingMore();
    }

    @Test
    public void theJobSendsTheTokenAndRemembersWhen() throws Exception {
        long before = System.currentTimeMillis();
        assertEquals(Result.success(), run());
        mServer.assertSent("PUT", "devices/", "{\"deviceToken\":\"saved\",\"udid\":\"device\",\"platform\":\"android\"}");
        long sent = FakeServer.preferences().getLong("pushDeviceSentAt", 0);
        assertTrue(sent >= before && sent <= System.currentTimeMillis());
    }

    /** Oddity: Android can have no id for the phone. Then a header is empty, and WorkManager drops the job. */
    @Test
    public void theJobFailsOnAPhoneWithoutAnId() {
        FakeServer.useDevice(null);
        assertThrows(NullPointerException.class, this::run);
        mServer.assertNothingMore();
        assertFalse(FakeServer.preferences().contains("pushDeviceSentAt"));
    }

    @Test
    public void aRefusedJobIsTriedAgainOnlyIfTheServerIsAtFault() {
        for (int status : new int[]{400, 401, 404, 499}) {
            mServer.answer(status, "{}");
            assertEquals(status + "", Result.failure(), run());
        }
        for (int status : new int[]{500, 503}) {
            mServer.answer(status, "{}");
            assertEquals(status + "", Result.retry(), run());
        }
        API_Methods.CLIENT = new OkHttpClient.Builder().addInterceptor(chain -> {
            throw new IOException();
        }).build();
        assertEquals(Result.retry(), run());
        assertFalse(FakeServer.preferences().contains("pushDeviceSentAt"));
    }

    @Test
    public void theJobDoesNothingWithoutALoginOrToken() {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", false).commit();
        assertEquals(Result.success(), run());

        for (String key : new String[]{"userToken", "GCM_TOKEN"}) {
            for (String value : new String[]{null, ""}) {
                FakeServer.preferences().edit().putBoolean("isLoggedIn", true)
                        .putString("userToken", "token").putString("GCM_TOKEN", "saved").putString(key, value).commit();
                assertEquals(key + value, Result.success(), run());
            }
        }
        mServer.assertNothingMore();
        assertFalse(FakeServer.preferences().contains("pushDeviceSentAt"));
    }

    // Once a day

    private void sentAgo(long millis) {
        FakeServer.preferences().edit().putLong("pushDeviceSentAt", System.currentTimeMillis() - millis).commit();
    }

    @Test
    public void refreshesOnceADay() throws Exception {
        sentAgo(TimeUnit.HOURS.toMillis(23));
        PushDevices.refreshIfStale(mContext);
        assertTrue(jobs().isEmpty());

        sentAgo(TimeUnit.HOURS.toMillis(25));
        FakeServer.preferences().edit().putBoolean("isLoggedIn", false).commit();
        PushDevices.refreshIfStale(mContext);
        assertTrue(jobs().isEmpty());

        FakeServer.preferences().edit().putBoolean("isLoggedIn", true).commit();
        PushDevices.refreshIfStale(mContext);
        assertEquals(1, jobs().size());
        assertEquals("saved", savedToken());
    }

    @Test
    public void refreshingGetsTheNewestToken() throws Exception {
        useFirebase(Tasks.forResult("new"));
        TaptSocket.initSocketConnection(mContext);
        PushDevices.refreshIfStale(mContext);
        assertTrue(jobs().isEmpty());
        idle();
        assertEquals(1, jobs().size());
        assertTokenIs("new");
        assertEquals("new", TaptSocket.getInstance().getOptions().auth.get("deviceToken"));
    }

    @Test
    public void withoutANewTokenTheOldOneIsSent() throws Exception {
        useFirebase(Tasks.forException(new IOException()));
        PushDevices.refreshIfStale(mContext);
        idle();
        assertEquals("saved", savedToken());
        assertEquals(1, jobs().size());
    }

    private void assertTokenIs(String token) {
        assertEquals(token, savedToken());
        assertEquals(token, DeviceInfoSingleton.getInstance(mContext).getDeviceToken());
    }

    @Test
    public void savingATokenWithoutASocket() {
        PushDevices.saveToken(mContext, "new");
        assertTokenIs("new");
        assertNull(TaptSocket.getInstance());
    }

    // Signing out

    @Test
    public void signingOutTakesThePhoneOffTheAccount() throws Exception {
        useFirebase(null);
        TaptSocket.initSocketConnection(mContext);
        PushDevices.saveToken(mContext, "mine");
        sentAgo(5);

        PushDevices.unregister(mContext);
        mServer.assertSent("DELETE", "devices/", "{\"udid\":\"device\"}");
        assertFalse(FakeServer.preferences().contains("pushDeviceSentAt"));
        assertEquals(1, Messaging.deleted);
        assertTokenIs("");
        assertFalse(TaptSocket.getInstance().getOptions().auth.containsKey("deviceToken"));
        // The caller ends the login
        assertEquals("token", FakeServer.preferences().getString("userToken", null));
    }

    @Test
    public void signingOutWithoutFirebaseKeepsTheToken() throws Exception {
        PushDevices.unregister(mContext);
        mServer.next();
        assertEquals(0, Messaging.deleted);
        assertEquals("saved", savedToken());
    }

    @Test
    public void signingOutWithoutALoginSendsNothing() {
        for (String token : new String[]{null, ""}) {
            FakeServer.preferences().edit().putString("userToken", token).commit();
            sentAgo(5);
            PushDevices.unregister(mContext);
            assertFalse(FakeServer.preferences().contains("pushDeviceSentAt"));
        }
        assertTrue(mServer.isDone());
        mServer.assertNothingMore();
    }

    // The first token, when the app starts

    @Test
    public void startingWithoutFirebaseGoesOnAtOnce() {
        PushRegistration.register(mContext, () -> mDone++);
        assertEquals(1, mDone);
        assertEquals("saved", savedToken());

        FakeServer.preferences().edit().remove("GCM_TOKEN").commit();
        PushRegistration.register(mContext, () -> {
            assertEquals("", savedToken());
            mDone++;
        });
        assertEquals(2, mDone);
    }

    @Test
    public void startingSavesTheTokenBeforeGoingOn() {
        useFirebase(Tasks.forResult("first"));
        PushRegistration.register(mContext, () -> {
            assertTokenIs("first");
            assertEquals(Looper.getMainLooper(), Looper.myLooper());
            mDone++;
        });
        assertEquals(0, mDone);
        idle();
        assertEquals(1, mDone);
    }

    @Test
    public void startingGoesOnWithoutAToken() {
        useFirebase(Tasks.forException(new IOException()));
        PushRegistration.register(mContext, () -> mDone++);
        idle();
        assertEquals(1, mDone);
        assertEquals("saved", savedToken());
    }
}
