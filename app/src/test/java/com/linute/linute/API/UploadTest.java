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
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.provider.MediaStore;

import androidx.concurrent.futures.CallbackToFutureAdapter;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.Configuration;
import androidx.work.Data;
import androidx.work.ForegroundInfo;
import androidx.work.ListenableWorker.Result;
import androidx.work.NetworkType;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.impl.model.WorkSpec;
import androidx.work.impl.model.WorkSpecDao;
import androidx.work.testing.SynchronousExecutor;
import androidx.work.testing.TestListenableWorkerBuilder;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.linute.linute.LoginAndSignup.PreLoginActivity;
import com.linute.linute.MainContent.MainActivity;
import com.linute.linute.MainContent.Uploading.PendingUploadPost;
import com.linute.linute.MainContent.Uploading.UploadRetryReceiver;
import com.linute.linute.MainContent.Uploading.UploadWorker;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowPendingIntent;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;

/** What {@link UploadWorker} sends, keeps and says. The real WorkManager runs it in the device tests. */
@RunWith(AndroidJUnit4.class)
@Config(application = Application.class, shadows = UploadTest.Pictures.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class UploadTest {

    private static final int PROGRESS = 1;
    private static final int DONE = 2;

    /** Reads the picture as a phone does. Robolectric would make one up. */
    @Implements(MediaStore.Images.Media.class)
    public static class Pictures {
        @Implementation
        protected static Bitmap getBitmap(ContentResolver resolver, Uri uri) {
            return Shadow.directlyOn(MediaStore.Images.Media.class, "getBitmap",
                    ClassParameter.from(ContentResolver.class, resolver), ClassParameter.from(Uri.class, uri));
        }
    }

    /** What happens while the server has the request. */
    private interface Meanwhile {
        void run(Request request) throws IOException;
    }

    @Rule
    public final FakeServer mServer = new FakeServer();

    private final Context mContext = FakeServer.context();
    private final NotificationManager mNotifications = mContext.getSystemService(NotificationManager.class);
    private final File mUploads = new File(mContext.getFilesDir(), "uploads");
    private final List<ForegroundInfo> mForeground = new ArrayList<>();
    private UploadWorker mWorker;
    private File mSaved;
    private File mImage;
    private File mVideo;

    @Before
    public void setUp() throws Exception {
        WorkManagerTestInitHelper.initializeTestWorkManager(mContext,
                new Configuration.Builder().setExecutor(new SynchronousExecutor()).build());
        mImage = picture(new File(mContext.getCacheDir(), "picture.png"));
        mVideo = new File(mContext.getCacheDir(), "video.mp4");
        Files.write(mVideo.toPath(), "a video".getBytes());
    }

    @After
    public void tearDown() {
        for (File dir : new File[]{mUploads, mContext.getCacheDir()}) {
            File[] files = dir.listFiles();
            if (files != null) for (File file : files) file.delete();
            dir.delete();
        }
    }

    private static File picture(File file) throws IOException {
        file.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(file)) {
            Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        return file;
    }

    private static ArrayList<String> list(String... values) {
        return new ArrayList<>(List.of(values));
    }

    private PendingUploadPost post(int type) {
        PendingUploadPost post = new PendingUploadPost("id", "college", 1, 2, "title", type,
                Uri.fromFile(mImage).toString(), type == 2 ? mVideo.getPath() : null,
                list("sticker"), list("filter"), "owner", "mine", "trend");
        post.setShareParams(list("person"), list("shared"));
        return post;
    }

    private Result run(PendingUploadPost post) throws Exception {
        return run(post.toJson(), true);
    }

    private Result run(String saved, boolean foreground) throws Exception {
        mUploads.mkdirs();
        mSaved = File.createTempFile("post", ".json", mUploads);
        Files.write(mSaved.toPath(), saved.getBytes("UTF-8"));
        mWorker = TestListenableWorkerBuilder.from(mContext, UploadWorker.class)
                .setInputData(new Data.Builder().putString("post", mSaved.getPath()).build())
                .setForegroundUpdater((context, id, info) -> {
                    mForeground.add(info);
                    if (!foreground) throw new IllegalStateException("in the background");
                    return CallbackToFutureAdapter.getFuture(done -> done.set(null));
                })
                .build();
        return mWorker.doWork();
    }

    /** Does something while the server has the request, and then answers that all is well. */
    private void meanwhile(Meanwhile meanwhile) {
        API_Methods.CLIENT = new OkHttpClient.Builder().addInterceptor(chain -> {
            meanwhile.run(chain.request());
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("")
                    .body(ResponseBody.create("{}", null)).build();
        }).build();
    }

    private Notification shown(int id) {
        return shadowOf(mNotifications).getNotification(id);
    }

    private static void assertSays(String title, String text, Notification notification) {
        assertNotNull("no notification", notification);
        assertEquals(title, String.valueOf(shadowOf(notification).getContentTitle()));
        assertEquals(text, String.valueOf(shadowOf(notification).getContentText()));
    }

    private void assertFailed() {
        assertEquals("only the failure", 1, shadowOf(mNotifications).size());
        assertSays("File failed to upload", "Tap to retry", shown("id".hashCode()));
        assertFalse(mSaved.exists());
        assertTrue("kept for the retry", mImage.exists());
    }

    // What is sent

    private String expected(int type, String more) {
        Bitmap picture = BitmapFactory.decodeFile(mImage.getPath());
        return "{\"id\":\"id\",\"college\":\"college\",\"privacy\":1,\"isAnonymousCommentsDisabled\":2,"
                + "\"title\":\"title\",\"memes\":[\"sticker\"],\"filters\":[\"filter\"],\"trends\":[\"shared\"],"
                + "\"users\":[\"person\"],\"geo\":{\"coordinates\":[0,0]},\"type\":" + type + ",\"owner\":\"owner\","
                + "\"images\":[\"" + (type == 0 ? Utils.encodeImageBase64HighRes(picture) : Utils.encodeImageBase64(picture))
                + "\"]" + more + "}";
    }

    /** With the login the post was made with. Someone else can be logged in by now. */
    @Test
    public void sendsEveryField() throws Exception {
        assertEquals(Result.success(), run(post(2)));
        mServer.assertSentAs("mine", "POST", "events/", expected(2, ",\"trend\":\"trend\",\"videos\":[\"YSB2aWRlbw==\"]"));
        mServer.assertNothingMore();
    }

    @Test
    public void aStatusIsSentAsASharperPicture() throws Exception {
        for (int type : new int[]{0, 1}) {
            run(post(type));
            mServer.assertSentAs("mine", "POST", "events/", expected(type, ",\"trend\":\"trend\""));
        }
    }

    @Test
    public void sendsAPostWithoutExtras() throws Exception {
        run(new PendingUploadPost(null, null, 0, 0, null, 1, Uri.fromFile(mImage).toString(), null, null, null,
                null, "mine", null));
        JSONObject sent = new JSONObject(FakeServer.body(mServer.next()));
        for (String name : new String[]{"id", "college", "title", "owner"}) {
            assertTrue(name, sent.has(name) && sent.isNull(name));
        }
        for (String name : new String[]{"memes", "filters", "trends", "users"}) {
            assertEquals(name, 0, sent.getJSONArray(name).length());
        }
        assertFalse(sent.has("trend"));
        assertFalse(sent.has("videos"));
    }

    // When it worked

    @Test
    public void saysWhatWasPosted() throws Exception {
        String[] names = {"Status", "Image", "Video", "Post"};
        for (int type = 0; type < names.length; type++) {
            mNotifications.cancelAll();
            assertEquals(Result.success(), run(post(type)));
            assertEquals(1, shadowOf(mNotifications).size());
            Notification done = shown(DONE);
            assertSays("Upload complete", names[type] + " has been posted", done);
            assertEquals(R.drawable.ic_stat_untitled_4_01, done.getSmallIcon().getResId());
            assertEquals(Notification.FLAG_AUTO_CANCEL, done.flags & Notification.FLAG_AUTO_CANCEL);
            assertEquals(0, done.extras.getInt(Notification.EXTRA_PROGRESS_MAX));
            assertFalse(done.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE));
            assertFalse(mSaved.exists());
        }
    }

    private Intent opens(Notification notification) {
        ShadowPendingIntent opens = shadowOf(notification.contentIntent);
        assertTrue(opens.isActivityIntent());
        assertEquals(PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE,
                opens.getFlags());
        Intent intent = opens.getSavedIntent();
        assertEquals(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP, intent.getFlags());
        return intent;
    }

    @Test
    public void openingItShowsThePost() throws Exception {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true).commit();
        run(post(1));
        Intent intent = opens(shown(DONE));
        assertEquals(MainActivity.class.getName(), intent.getComponent().getClassName());
        assertEquals(3, intent.getExtras().size());
        assertEquals("id", intent.getStringExtra("event"));
        assertEquals(LinuteConstants.FEED_DETAIL, intent.getIntExtra("NOTIFICATION", -1));
        assertFalse(intent.getBooleanExtra("show_update", true));
    }

    @Test
    public void openingItWithoutALoginAsksForOne() throws Exception {
        run(post(1));
        Intent intent = opens(shown(DONE));
        assertEquals(PreLoginActivity.class.getName(), intent.getComponent().getClassName());
        assertNull(intent.getExtras());
    }

    @Test
    public void onlyAPrivateCopyIsDeleted() throws Exception {
        run(post(1));
        assertTrue(mImage.exists());

        mImage = picture(new File(mUploads, "copy.png"));
        run(post(1));
        assertFalse(mImage.exists());
    }

    // When it failed

    @Test
    public void aRefusedPostCanBeTriedAgain() throws Exception {
        mImage = picture(new File(mUploads, "copy.png"));
        mServer.answer(500, "{}");
        // Not a failure for WorkManager, which would drop the posts behind it
        assertEquals(Result.success(), run(post(2)));
        assertFailed();

        Notification failed = shown("id".hashCode());
        assertEquals(R.drawable.ic_stat_untitled_4_01, failed.getSmallIcon().getResId());
        assertEquals(Notification.FLAG_AUTO_CANCEL, failed.flags & Notification.FLAG_AUTO_CANCEL);
        assertFalse(failed.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE));
        ShadowPendingIntent retry = shadowOf(failed.contentIntent);
        assertTrue(retry.isBroadcastIntent());
        assertEquals("id".hashCode(), retry.getRequestCode());
        assertEquals(PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE,
                retry.getFlags());
        assertEquals(UploadRetryReceiver.class.getName(), retry.getSavedIntent().getComponent().getClassName());

        assertTrue(jobs().isEmpty());
        new UploadRetryReceiver().onReceive(mContext, retry.getSavedIntent());
        assertEquals(1, jobs().size());
        assertEquals(FakeServer.sorted(post(2).toJson()), FakeServer.sorted(read(savedPosts()[0])));
    }

    @Test
    public void aRetryWithoutAPostDoesNothing() throws Exception {
        new UploadRetryReceiver().onReceive(mContext, new Intent());
        assertTrue(jobs().isEmpty());
    }

    /** A large video doesn't fit in memory as text. */
    @Test
    public void aPostThatCannotBeSentCanBeTriedAgain() throws Exception {
        for (Throwable problem : new Throwable[]{new IOException(), new OutOfMemoryError()}) {
            mNotifications.cancelAll();
            meanwhile(request -> {
                if (problem instanceof Error) throw (Error) problem;
                throw (IOException) problem;
            });
            assertEquals(Result.success(), run(post(1)));
            assertFailed();
        }
    }

    @Test
    public void aMissingFileIsAFailure() throws Exception {
        mVideo.delete();
        assertEquals(Result.success(), run(post(2)));
        assertFailed();

        mNotifications.cancelAll();
        mImage.delete();
        assertEquals(Result.success(), run(post(1)));
        assertSays("File failed to upload", "Tap to retry", shown("id".hashCode()));
        mServer.assertNothingMore();
    }

    /** Android stopped it, because the network went away or it took too long. It runs again later. */
    @Test
    public void aStoppedUploadSaysNothing() throws Exception {
        meanwhile(request -> {
            mWorker.stop(WorkInfo.STOP_REASON_CONSTRAINT_CONNECTIVITY);
            throw new IOException();
        });
        assertEquals(Result.retry(), run(post(1)));
        assertEquals(0, shadowOf(mNotifications).size());
        assertTrue(mSaved.exists());
    }

    @Test
    public void aStoppedUploadThatArrivedIsDone() throws Exception {
        meanwhile(request -> mWorker.stop(WorkInfo.STOP_REASON_CONSTRAINT_CONNECTIVITY));
        assertEquals(Result.success(), run(post(1)));
        assertTrue(mWorker.isStopped());
        assertSays("Upload complete", "Image has been posted", shown(DONE));
    }

    @Test
    public void aFileThatCannotBeReadIsForgotten() throws Exception {
        for (String saved : new String[]{"", "not json"}) {
            assertEquals(Result.success(), run(saved, true));
            assertFalse(mSaved.exists());
        }
        // Gone by now
        assertEquals(Result.success(), mWorker.doWork());
        assertEquals(0, shadowOf(mNotifications).size());
        assertTrue(mForeground.isEmpty());
        mServer.assertNothingMore();
    }

    /** Oddity: nobody is told, and for WorkManager this is a failure, which drops the posts behind it. */
    @Test
    public void aBrokenPictureStopsTheJob() throws Exception {
        Files.write(mImage.toPath(), "no picture".getBytes());
        assertThrows(NullPointerException.class, () -> run(post(1)));
        assertEquals(0, shadowOf(mNotifications).size());
        assertTrue(mSaved.exists());
        mServer.assertNothingMore();
    }

    // Meanwhile

    @Test
    public void staysInTheForeground() throws Exception {
        run(post(1));
        assertEquals(1, mForeground.size());
        ForegroundInfo info = mForeground.get(0);
        assertEquals(PROGRESS, info.getNotificationId());
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, info.getForegroundServiceType());
        Notification preparing = info.getNotification();
        assertSays("Preparing for upload", "", preparing);
        assertTrue(preparing.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE));
        assertEquals(android.R.drawable.stat_sys_upload, preparing.getSmallIcon().getResId());
        assertEquals(0, preparing.flags & Notification.FLAG_AUTO_CANCEL);
        assertNull(preparing.contentIntent);
        Bitmap icon = ((BitmapDrawable) preparing.getLargeIcon().loadDrawable(mContext)).getBitmap();
        assertEquals("the shape of the picture", icon.getWidth(), 2 * icon.getHeight());

        // Older phones ask before it starts
        ForegroundInfo first = mWorker.getForegroundInfo();
        assertEquals(PROGRESS, first.getNotificationId());
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, first.getForegroundServiceType());
        assertSays("Preparing for upload", "", first.getNotification());
    }

    @Test
    public void uploadsAlsoWhenTheForegroundIsRefused() throws Exception {
        List<Notification> seen = new ArrayList<>();
        meanwhile(request -> seen.add(shown(PROGRESS)));
        assertEquals(Result.success(), run(post(1).toJson(), false));
        assertSays("Preparing for upload", "", seen.get(0));
        assertNull(shown(PROGRESS));
        assertSays("Upload complete", "Image has been posted", shown(DONE));
    }

    @Test
    public void saysHowFarItIs() throws Exception {
        for (String text : new String[]{"1 file remaining", "2 files remaining"}) {
            UploadWorker.enqueue(mContext, post(1));
            meanwhile(request -> {
                request.body().writeTo(new Buffer());
                Notification progress = shown(PROGRESS);
                assertSays("Uploading content", text, progress);
                assertEquals(100, progress.extras.getInt(Notification.EXTRA_PROGRESS));
                assertEquals(100, progress.extras.getInt(Notification.EXTRA_PROGRESS_MAX));
                assertFalse(progress.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE));
            });
            run(post(1));
            assertNull(shown(PROGRESS));
            assertNotNull(shown(DONE));
        }
    }

    /** It is told for every 2KB, far more often than Android shows. */
    @Test
    public void saysEachPercentOnce() throws Exception {
        meanwhile(request -> {
            assertTrue("one step", request.body().contentLength() <= 2048);
            request.body().writeTo(new Buffer());
            assertNotNull(shown(PROGRESS));
            mNotifications.cancel(PROGRESS);
            request.body().writeTo(new Buffer());
            assertNull(shown(PROGRESS));
        });
        assertEquals(Result.success(), run(post(1)));
        assertNotNull(shown(DONE));
    }

    @Test
    public void theNotificationsMakeNoSound() throws Exception {
        run(post(1));
        NotificationChannel channel = mNotifications.getNotificationChannel("uploads");
        assertEquals("Uploads", String.valueOf(channel.getName()));
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.getImportance());
        assertEquals("uploads", shown(DONE).getChannelId());
    }

    // The queue

    private List<WorkInfo> jobs() throws Exception {
        return WorkManager.getInstance(mContext).getWorkInfosForUniqueWork("uploads").get();
    }

    private File[] savedPosts() {
        return mUploads.listFiles((dir, name) -> name.startsWith("post") && name.endsWith(".json"));
    }

    private static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), "UTF-8");
    }

    @Test
    public void aPostWaitsForANetworkInAFile() throws Exception {
        PendingUploadPost post = new PendingUploadPost("id", null, 0, 0, "\u00e9\uD83D\uDE00", 1, "p", null, null, null, "o", "t", null);
        UploadWorker.enqueue(mContext, post);
        WorkInfo job = jobs().get(0);
        assertEquals(WorkInfo.State.ENQUEUED, job.getState());
        assertEquals(NetworkType.CONNECTED, job.getConstraints().getRequiredNetworkType());
        // WorkManager keeps this name on the phone
        assertTrue(job.getTags().contains("com.linute.linute.MainContent.Uploading.UploadWorker"));

        assertEquals(1, savedPosts().length);
        assertEquals(FakeServer.sorted(post.toJson()), FakeServer.sorted(read(savedPosts()[0])));
        Object database = ReflectionHelpers.callInstanceMethod(WorkManager.getInstance(mContext), "getWorkDatabase");
        WorkSpecDao saved = ReflectionHelpers.callInstanceMethod(database, "workSpecDao");
        WorkSpec spec = saved.getWorkSpec(job.getId().toString());
        assertEquals(savedPosts()[0].getPath(), spec.input.getString("post"));
        assertTrue(spec.expedited);
        mServer.assertNothingMore();
    }

    @Test
    public void postsGoOneAfterTheOther() throws Exception {
        UploadWorker.enqueue(mContext, post(1));
        UploadWorker.enqueue(mContext, post(1));
        assertEquals(2, savedPosts().length);
        List<WorkInfo> jobs = jobs();
        assertEquals(2, jobs.size());
        WorkInfo first = jobs.get(jobs.get(0).getState() == WorkInfo.State.ENQUEUED ? 0 : 1);
        WorkInfo second = jobs.get(jobs.get(0).getState() == WorkInfo.State.ENQUEUED ? 1 : 0);
        assertEquals(WorkInfo.State.ENQUEUED, first.getState());
        assertEquals(WorkInfo.State.BLOCKED, second.getState());
    }

    @Test
    public void aPostThatCannotBeSavedIsNotQueued() throws Exception {
        assertTrue(mUploads.createNewFile());
        UploadWorker.enqueue(mContext, post(1));
        assertTrue(jobs().isEmpty());
    }
}
