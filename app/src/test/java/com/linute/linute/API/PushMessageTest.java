package com.linute.linute.API;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Icon;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.Configuration;
import androidx.work.WorkManager;
import androidx.work.testing.SynchronousExecutor;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.bumptech.glide.Glide;
import com.bumptech.glide.Priority;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.Options;
import com.bumptech.glide.load.data.DataFetcher;
import com.bumptech.glide.load.model.ModelLoader;
import com.bumptech.glide.load.model.ModelLoaderFactory;
import com.bumptech.glide.load.model.MultiModelLoaderFactory;
import com.bumptech.glide.signature.ObjectKey;
import com.google.firebase.messaging.RemoteMessage;
import com.linute.linute.AnonChat.AnonChatNotifications;
import com.linute.linute.LaunchActivity;
import com.linute.linute.LoginAndSignup.PreLoginActivity;
import com.linute.linute.MainContent.Chat.ChatRoom;
import com.linute.linute.MainContent.MainActivity;
import com.linute.linute.R;
import com.linute.linute.Socket.TaptSocket;
import com.linute.linute.TaptApplication;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowPendingIntent;
import org.robolectric.util.ReflectionHelpers;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import io.reactivex.rxjava3.plugins.RxJavaPlugins;
import okhttp3.OkHttpClient;
import okhttp3.Request;

/** What a push shows and what a tap on it opens. {@link PushAccountTest} has who may see it. */
@RunWith(AndroidJUnit4.class)
@Config(application = Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PushMessageTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    private final Context mContext = FakeServer.context();
    private final NotificationManager mNotifications = mContext.getSystemService(NotificationManager.class);
    /** The pictures that were asked for. */
    private final List<String> mPictures = new CopyOnWriteArrayList<>();
    /** What comes back. Null when loading fails. */
    private volatile byte[] mPicture;

    @Before
    public void setUp() {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true).commit();
        // Pictures must not leave this computer
        System.setProperty("https.proxyHost", "127.0.0.1");
        System.setProperty("https.proxyPort", "1");
        Glide.tearDown();
        Glide.get(mContext).getRegistry().replace(String.class, InputStream.class, new Pictures());
    }

    @After
    public void tearDown() {
        Glide.tearDown();
        System.clearProperty("https.proxyHost");
        System.clearProperty("https.proxyPort");
    }

    private class Pictures implements ModelLoaderFactory<String, InputStream>, ModelLoader<String, InputStream> {
        @NonNull
        @Override
        public ModelLoader<String, InputStream> build(@NonNull MultiModelLoaderFactory factories) {
            return this;
        }

        @Override
        public void teardown() {
        }

        @Override
        public boolean handles(@NonNull String url) {
            return true;
        }

        @Override
        public LoadData<InputStream> buildLoadData(@NonNull String url, int width, int height, @NonNull Options options) {
            // Never from a cache
            return new LoadData<>(new ObjectKey(new Object()), new DataFetcher<InputStream>() {
                @Override
                public void loadData(@NonNull Priority priority, @NonNull DataCallback<? super InputStream> callback) {
                    mPictures.add(url);
                    if (mPicture == null) callback.onLoadFailed(new IOException());
                    else callback.onDataReady(new ByteArrayInputStream(mPicture));
                }

                @Override
                public void cleanup() {
                }

                @Override
                public void cancel() {
                }

                @NonNull
                @Override
                public Class<InputStream> getDataClass() {
                    return InputStream.class;
                }

                @NonNull
                @Override
                public DataSource getDataSource() {
                    return DataSource.REMOTE;
                }
            });
        }
    }

    private interface Job {
        void run(MyFirebaseMessagingService service);
    }

    /** Not on the main thread, as from Firebase. */
    private static void inService(Job job) throws Exception {
        MyFirebaseMessagingService service = Robolectric.buildService(MyFirebaseMessagingService.class).create().get();
        FutureTask<Void> arrival = new FutureTask<>(() -> job.run(service), null);
        new Thread(arrival).start();
        arrival.get(10, TimeUnit.SECONDS);
    }

    private static void arrives(String... namesAndValues) throws Exception {
        Bundle push = new Bundle();
        for (int i = 0; i < namesAndValues.length; i += 2) push.putString(namesAndValues[i], namesAndValues[i + 1]);
        inService(service -> service.onMessageReceived(new RemoteMessage(push)));
    }

    private Notification shown(String... namesAndValues) throws Exception {
        mNotifications.cancelAll();
        arrives(namesAndValues);
        assertEquals(1, mNotifications.getActiveNotifications().length);
        return mNotifications.getActiveNotifications()[0].getNotification();
    }

    private int idOf(String... namesAndValues) throws Exception {
        shown(namesAndValues);
        return mNotifications.getActiveNotifications()[0].getId();
    }

    private static Intent opens(Notification notification) {
        ShadowPendingIntent tap = shadowOf(notification.contentIntent);
        assertTrue(tap.isActivityIntent());
        assertEquals(PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE, tap.getFlags());
        Intent intent = tap.getSavedIntent();
        assertEquals(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP, intent.getFlags());
        assertNull(intent.getAction());
        return intent;
    }

    private static void assertOpens(Class<?> screen, int extras, Intent intent) {
        assertEquals(screen.getName(), intent.getComponent().getClassName());
        assertEquals(extras, intent.getExtras() == null ? 0 : intent.getExtras().size());
    }

    // Names

    /** Firebase asks Android for it, also when the app isn't running. */
    @Test
    public void firebaseFindsTheService() {
        List<ResolveInfo> found = mContext.getPackageManager().queryIntentServices(
                new Intent("com.google.firebase.MESSAGING_EVENT").setPackage(mContext.getPackageName()), 0);
        assertEquals("com.linute.linute.API.MyFirebaseMessagingService", found.get(0).serviceInfo.name);
        assertFalse(found.get(0).serviceInfo.exported);
    }

    @Test
    public void theChannelKeepsItsName() throws Exception {
        assertEquals("tapt", shown("action", "follower", "message", "hi").getChannelId());
        assertEquals(1, mNotifications.getNotificationChannels().size());
        NotificationChannel channel = mNotifications.getNotificationChannel("tapt");
        assertEquals(mContext.getString(R.string.app_name), String.valueOf(channel.getName()));
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.getImportance());
    }

    /** Without it Android shows nothing. This can be the first push after the app was installed. */
    @Test
    public void theChannelIsAlsoThereForAnonymousChat() throws Exception {
        arrives("action", AnonChatNotifications.ACTION);
        assertNotNull(mNotifications.getNotificationChannel("tapt"));
    }

    // What is shown

    @Test
    public void showsTheMessage() throws Exception {
        Notification notification = shown("action", "follower", "message", "Jo follows you");
        assertEquals("Tapt", notification.extras.getString(Notification.EXTRA_TITLE));
        assertEquals("Jo follows you", notification.extras.getString(Notification.EXTRA_TEXT));
        assertEquals("Jo follows you", notification.extras.getString(Notification.EXTRA_BIG_TEXT));
        assertEquals(R.drawable.ic_stat_untitled_4_01, notification.getSmallIcon().getResId());
        assertEquals(Color.BLACK, notification.color);
        assertEquals(Notification.FLAG_AUTO_CANCEL, notification.flags & Notification.FLAG_AUTO_CANCEL);
        assertNull(notification.getLargeIcon());
    }

    /** The end of the id of the post or the chat, so that a newer push takes the place of an older one. */
    @Test
    public void theNumberComesFromThePostOrTheChat() throws Exception {
        assertEquals(0x1234abcd, idOf("action", "follower", "event", "5f000000000000001234abcd", "room", "7"));
        assertEquals(0xf234abcd, idOf("action", "messager", "room", "5f00000000000000f234abcd"));
        assertEquals(0, idOf("action", "follower"));
    }

    // What a tap opens

    @Test
    public void newsAboutAPostOpensThePost() throws Exception {
        for (String action : new String[]{
                "commented status", "commented photo", "commented video",
                "also commented status", "also commented photo", "also commented video",
                "liked status", "liked photo", "liked video", "liked comment", "mentioned",
                "friend posted status", "friend posted photo", "friend posted video"}) {
            Intent intent = opens(shown("action", action, "event", "abc", "user", "u1"));
            assertOpens(MainActivity.class, 2, intent);
            assertEquals(action, 0, intent.getIntExtra("NOTIFICATION", -1));
            assertEquals(action, "abc", intent.getStringExtra("event"));
        }
    }

    @Test
    public void newsAboutAPersonOpensTheProfile() throws Exception {
        for (String action : new String[]{"friend joined", "follower", "matched"}) {
            Intent intent = opens(shown("action", action, "event", "abc", "user", "u1"));
            assertOpens(MainActivity.class, 2, intent);
            assertEquals(action, 1, intent.getIntExtra("NOTIFICATION", -1));
            assertEquals(action, "u1", intent.getStringExtra("user"));
        }
    }

    @Test
    public void anythingNewOpensTheApp() throws Exception {
        for (String action : new String[]{"something new", "", "Follower"}) {
            assertOpens(LaunchActivity.class, 0, opens(shown("action", action, "event", "abc", "user", "u1")));
        }
    }

    @Test
    public void withoutALoginItAsksForOne() throws Exception {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", false).commit();
        for (String action : new String[]{"follower", "messager", "something new"}) {
            assertOpens(PreLoginActivity.class, 0, opens(shown("action", action, "room", "abc", "user", "u1")));
        }
    }

    @Test
    public void globalNewsOpensTheAppAndSaysThatItCame() throws Exception {
        Intent intent = opens(shown("action", "notification global", "nid", "n1"));
        assertOpens(LaunchActivity.class, 2, intent);
        assertTrue(intent.getBooleanExtra("report opened", false));
        assertEquals("n1", intent.getStringExtra("notifid"));
        mServer.assertSent("POST", "analytics/notification-global/",
                "{\"notification\":\"n1\",\"action\":\"delivered\",\"user\":\"me\"}");

        API_Methods.CLIENT = new OkHttpClient.Builder().addInterceptor(chain -> {
            throw new IOException();
        }).build();
        shown("action", "notification global", "nid", "n1");
    }

    @Test
    public void onlyGlobalNewsSaysThatItCame() throws Exception {
        shown("action", "follower", "nid", "n1");
        mServer.assertNothingMore();
    }

    // A message

    private static ChatRoom room(Intent intent) {
        assertOpens(MainActivity.class, 2, intent);
        assertEquals(3, intent.getIntExtra("NOTIFICATION", -1));
        return intent.getParcelableExtra("chatRoom");
    }

    @Test
    public void aMessageOpensItsChat() throws Exception {
        Notification notification = shown("action", "messager", "message", "hi", "room", "abc", "roomType", "0",
                "roomUsers", "[{\"id\":\"me\",\"firstName\":\"Me\"},{\"id\":\"u1\",\"firstName\":\"Jo\"}]",
                "roomProfileImage", "{\"original\":\"big\",\"thumbnail\":\"small\"}");
        assertEquals("Jo", notification.extras.getString(Notification.EXTRA_TITLE));
        ChatRoom room = room(opens(notification));
        assertEquals("abc", room.roomId);
        assertEquals(0, room.roomType);
        assertEquals("small", room.roomImage);
        assertEquals("only the others", 1, room.users.size());
        assertEquals("u1", room.users.get(0).userId);
        assertEquals("Jo", room.users.get(0).firstName);
        assertEquals("", room.users.get(0).lastName);
        assertEquals("", room.users.get(0).userImage);
        assertTrue(room.hasUnread);
        assertFalse(room.isMuted);
        assertEquals(0, room.time);
        assertEquals(0, room.mutedUntil);
    }

    @Test
    public void aGroupHasItsName() throws Exception {
        Notification notification = shown("action", "messager", "room", "abc", "roomNameOfGroup", "Finals", "roomUsers",
                "[{\"id\":\"u1\",\"firstName\":\"Jo\"},{\"id\":\"u2\",\"firstName\":\"Al\"}]");
        assertEquals("Finals", notification.extras.getString(Notification.EXTRA_TITLE));
        ChatRoom room = room(opens(notification));
        assertEquals("a group, when nothing is said", ChatRoom.ROOM_TYPE_GROUP, room.roomType);
        assertEquals(2, room.users.size());
        assertEquals("", room.roomImage);
        // Nothing to load
        assertTrue(mPictures.isEmpty());
    }

    @Test
    public void aMessageWithNothingInItOpensAnEmptyChat() throws Exception {
        Notification notification = shown("action", "messager");
        assertEquals("", notification.extras.getString(Notification.EXTRA_TITLE));
        ChatRoom room = room(opens(notification));
        assertEquals("", room.roomId);
        assertTrue(room.users.isEmpty());
    }

    /** Oddity: the tap then opens a chat without a room. */
    @Test
    public void aMessageThatCannotBeReadHasNoChat() throws Exception {
        for (String[] bad : new String[][]{{"roomUsers", "no list"}, {"roomUsers", "[{\"id\":\"u1\"}]"},
                {"roomUsers", "[{\"firstName\":\"Jo\"}]"}, {"roomProfileImage", "no picture"}, {"roomProfileImage", "{}"}}) {
            Notification notification = shown("action", "messager", "room", "abc", bad[0], bad[1]);
            assertEquals("Tapt", notification.extras.getString(Notification.EXTRA_TITLE));
            Intent intent = opens(notification);
            assertOpens(MainActivity.class, 1, intent);
            assertEquals(3, intent.getIntExtra("NOTIFICATION", -1));
        }
    }

    // Pictures

    private String pictureOf(String... namesAndValues) throws Exception {
        mPictures.clear();
        shown(namesAndValues);
        assertEquals("one picture, however often it is tried", 1, new HashSet<>(mPictures).size());
        return mPictures.get(0);
    }

    @Test
    public void loadsThePictureOfThePersonOrTheChat() throws Exception {
        assertEquals(Utils.getImageUrlOfUser("p.jpg"), pictureOf("action", "follower", "ownerProfileImage", "p.jpg"));
        assertEquals(Utils.getImageUrlOfUser("p.jpg"),
                pictureOf("action", "liked photo", "ownerProfileImage", "p.jpg", "privacy", "0"));
        assertEquals(Utils.getAnonImageUrl("p.jpg"),
                pictureOf("action", "liked photo", "ownerProfileImage", "p.jpg", "privacy", "1"));
        assertEquals("big", pictureOf("action", "messager", "roomProfileImage", "{\"original\":\"big\"}"));
        // Oddity: asks for a picture that can't be there
        assertEquals(Utils.getImageUrlOfUser("null"), pictureOf("action", "follower"));
    }

    private static byte[] picture(int width, int height) {
        Bitmap picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        picture.eraseColor(Color.GREEN);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        picture.compress(Bitmap.CompressFormat.PNG, 100, out);
        return out.toByteArray();
    }

    @Test
    public void thePictureIsRound() throws Exception {
        for (int[] size : new int[][]{{40, 40}, {800, 800}}) {
            mPicture = picture(size[0], size[1]);
            Icon icon = shown("action", "follower").getLargeIcon();
            assertNotNull(icon);
            Bitmap round = ((BitmapDrawable) icon.loadDrawable(mContext)).getBitmap();
            int end = round.getWidth() - 1;
            assertEquals(Color.GREEN, round.getPixel(end / 2, end / 2));
            assertEquals(Color.GREEN, round.getPixel(end / 2, 2));
            assertEquals(0, Color.alpha(round.getPixel(0, 0)));
            assertEquals(0, Color.alpha(round.getPixel(end, end)));
        }
    }

    // Pushes the server doesn't send

    private static void assertStops(Class<? extends Exception> with, String... namesAndValues) {
        ExecutionException e = assertThrows(ExecutionException.class, () -> arrives(namesAndValues));
        assertEquals(with, e.getCause().getClass());
    }

    /** Oddity: they end the app. */
    @Test
    public void aPushWithoutItsPartsEndsTheApp() {
        assertStops(NullPointerException.class, "message", "hi");
        assertStops(NumberFormatException.class, "action", "follower", "event", "no id");
        assertStops(NumberFormatException.class, "action", "follower", "event", "");
        assertStops(NumberFormatException.class, "action", "messager", "room", "abc", "roomType", "group");
        mPicture = "no picture".getBytes();
        assertStops(NullPointerException.class, "action", "follower");
        assertEquals(0, mNotifications.getActiveNotifications().length);
    }

    // While the app isn't running

    /** Android starts the process for the push. No screen has been open in it. */
    private void startProcess() {
        FakeServer.forgetDevice();
        TaptSocket.clear();
        API_Methods.USER_ID = null;
        WorkManagerTestInitHelper.initializeTestWorkManager(mContext,
                new Configuration.Builder().setExecutor(new SynchronousExecutor()).build());
    }

    private static void endProcess() {
        RxJavaPlugins.reset();
        ReflectionHelpers.setStaticField(SessionExpiry.class, "sAppContext", null);
    }

    @Test
    @Config(application = TaptApplication.class)
    public void aPushStartsTheApp() throws Exception {
        startProcess();
        try {
            Notification message = shown("action", "messager", "message", "hi", "room", "abc", "to", "me",
                    "roomUsers", "[{\"id\":\"u1\",\"firstName\":\"Jo\"}]");
            assertEquals("Jo", message.extras.getString(Notification.EXTRA_TITLE));
            assertNotNull(room(opens(message)));

            shown("action", "notification global", "nid", "n1", "to", "me");
            Request came = mServer.next();
            assertEquals(API_Methods.authorization("token"), came.header("authorization"));
            assertEquals("the phone isn't known yet", "", came.header("UUID"));
            assertNull(TaptSocket.getInstance());
        } finally {
            endProcess();
        }
    }

    @Test
    @Config(application = TaptApplication.class)
    public void aNewTokenStartsTheApp() throws Exception {
        startProcess();
        try {
            inService(service -> service.onNewToken("new"));
            assertEquals("new", FakeServer.preferences().getString("GCM_TOKEN", null));
            assertEquals("new", DeviceInfoSingleton.getInstance(mContext).getDeviceToken());
            assertEquals(1, WorkManager.getInstance(mContext).getWorkInfosForUniqueWork("register-push-device").get().size());
            assertNull(TaptSocket.getInstance());
        } finally {
            endProcess();
        }
    }
}
