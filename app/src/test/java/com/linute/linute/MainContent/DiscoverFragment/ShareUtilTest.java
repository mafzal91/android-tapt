package com.linute.linute.MainContent.DiscoverFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.LabeledIntent;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Environment;
import android.os.Parcelable;

import androidx.core.content.FileProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.BuildConfig;
import com.linute.linute.MainContent.SendTo.SendToActivity;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.BaseFeedClasses.BaseFeedAdapter;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowPendingIntent;
import org.robolectric.util.ReflectionHelpers;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * What {@link ShareUtil} does today, odd cases too. It remembers what it shared for as long as the
 * app runs, so each test needs its own ids.
 */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class, shadows = {ShareUtilTest.Scanner.class, ShareUtilTest.Videos.class},
        instrumentedPackages = "com.linute.linute.MainContent.DiscoverFragment")
public class ShareUtilTest {

    private static final Uri PICTURE = Uri.parse("content://pictures/1");
    private static final Uri SCANNED = Uri.parse("content://media/video/7");

    /** Answers when the test says so. */
    @Implements(MediaScannerConnection.class)
    public static class Scanner {
        static final List<String> asked = new ArrayList<>();
        static MediaScannerConnection.OnScanCompletedListener listener;

        @Implementation
        protected static void scanFile(Context context, String[] paths, String[] types,
                                       MediaScannerConnection.OnScanCompletedListener callback) {
            asked.add(Arrays.toString(paths) + Arrays.toString(types));
            listener = callback;
        }
    }

    /** Making a real video needs a phone. */
    @Implements(PostShare.class)
    public static class Videos {
        static BaseFeedItem.OnUriReadyListener listener;

        @Implementation
        protected static void shareVideoPost(Post post, Context context, BaseFeedItem.OnUriReadyListener callback) {
            listener = callback;
        }
    }

    private static class Item extends BaseFeedItem {
        final List<Context> asked = new ArrayList<>();
        OnUriReadyListener listener;

        Item(String id) {
            super(id);
        }

        @Override
        public void getShareUri(Context context, OnUriReadyListener callback) {
            asked.add(context);
            listener = callback;
        }
    }

    private final Activity mActivity = Robolectric.buildActivity(Activity.class).get();
    private final List<Integer> mProgress = new ArrayList<>();
    private final BaseFeedAdapter.ShareProgressListener mListener = mProgress::add;

    @Before
    public void setUp() {
        Scanner.asked.clear();
        Scanner.listener = null;
        Videos.listener = null;
        // It remembers its folders, and each test has other ones
        ReflectionHelpers.<Map<?, ?>>getStaticField(FileProvider.class, "sCache").clear();
    }

    @SuppressWarnings("deprecation")
    private static <T extends Parcelable> T extra(Intent intent, String name) {
        return intent.getParcelableExtra(name);
    }

    private Intent chooser() {
        return shadowOf(mActivity).getNextStartedActivity();
    }

    /** Checks the share sheet that opened, and gives back what it hands to other apps. */
    private Uri assertShares(String type, String id) {
        Intent chooser = chooser();
        assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
        assertEquals("Share", chooser.getStringExtra(Intent.EXTRA_TITLE));

        Intent send = extra(chooser, Intent.EXTRA_INTENT);
        assertEquals(Intent.ACTION_SEND, send.getAction());
        assertEquals(type, send.getType());
        assertTrue((send.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);

        // Tapt's own chats are in the list too
        Parcelable[] initial = chooser.getParcelableArrayExtra(Intent.EXTRA_INITIAL_INTENTS);
        assertEquals(1, initial.length);
        LabeledIntent tapt = (LabeledIntent) initial[0];
        assertEquals(SendToActivity.class.getName(), tapt.getComponent().getClassName());
        assertEquals(id, tapt.getStringExtra(SendToActivity.EXTRA_POST_ID));
        assertEquals("Messenger", tapt.getNonLocalizedLabel());
        assertEquals(BuildConfig.APPLICATION_ID, tapt.getSourcePackage());
        assertEquals(R.mipmap.ic_launcher, tapt.getIconResource());

        PendingIntent intent = callback();
        assertEquals(intent.getIntentSender(), sender(chooser));
        ShadowPendingIntent callback = shadowOf(intent);
        assertTrue(callback.isBroadcastIntent());
        assertEquals(ShareReceiver.REQ_CODE, callback.getRequestCode());
        assertEquals(PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT, callback.getFlags());
        assertEquals(id, callback.getSavedIntent().getStringExtra(ShareReceiver.EXTRA_POST_ID));
        return extra(send, Intent.EXTRA_STREAM);
    }

    /** What tells the server which app was picked. */
    private PendingIntent callback() {
        return PendingIntent.getBroadcast(mActivity, ShareReceiver.REQ_CODE,
                new Intent(mActivity, ShareReceiver.class), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_MUTABLE);
    }

    /** The name of this extra depends on the Android version. */
    @SuppressWarnings("deprecation")
    private static IntentSender sender(Intent chooser) {
        for (String name : chooser.getExtras().keySet()) {
            Object value = chooser.getExtras().get(name);
            if (value instanceof IntentSender) return (IntentSender) value;
        }
        return null;
    }

    private static Post video(String id) {
        Post post = new Post(id);
        post.setType(Post.POST_TYPE_VIDEO);
        return post;
    }

    // Pictures

    @Test
    public void sharesAPicture() {
        Item item = new Item("picture");
        ShareUtil.share(item, mActivity, mListener);
        assertEquals(List.of(mActivity), item.asked);
        assertNull(chooser());

        item.listener.onUriProgress(10);
        item.listener.onUriProgress(130);
        item.listener.onUriReady(PICTURE);
        assertEquals(List.of(10, 100, 100), mProgress);
        assertEquals(PICTURE, assertShares("image/jpg", "picture"));
        assertTrue(Scanner.asked.isEmpty());
    }

    @Test
    public void aSecondTimeItIsReadyRightAway() {
        Item item = new Item("twice");
        ShareUtil.share(item, mActivity, mListener);
        item.listener.onUriReady(PICTURE);
        chooser();
        mProgress.clear();

        // Another copy of the same post
        Item copy = new Item("twice");
        ShareUtil.share(copy, mActivity, mListener);
        assertTrue(copy.asked.isEmpty());
        assertEquals(List.of(100), mProgress);
        assertEquals(PICTURE, assertShares("image/jpg", "twice"));
    }

    /** Otherwise the server would hear about the first post each time. */
    @Test
    public void theAnswerIsAboutTheLatestPost() {
        for (String id : new String[]{"first", "second"}) {
            Item item = new Item(id);
            ShareUtil.share(item, mActivity, mListener);
            item.listener.onUriReady(PICTURE);
            assertShares("image/jpg", id);
        }
    }

    /** Other apps can't open a file of ours. */
    @Test
    public void aFileGoesThroughOurProvider() {
        File file = new File(Environment.getExternalStorageDirectory(), "Pictures/Tapt/IMG_1.jpg");
        Item item = new Item("file");
        ShareUtil.share(item, mActivity, mListener);
        item.listener.onUriReady(Uri.fromFile(file));
        assertEquals(Uri.parse("content://" + BuildConfig.APPLICATION_ID + ".fileprovider/tapt_pictures/IMG_1.jpg"),
                assertShares("image/jpg", "file"));
    }

    @Test
    public void aFailureIsMinusOneAndCanBeTriedAgain() {
        Item item = new Item("fails");
        ShareUtil.share(item, mActivity, mListener);
        item.listener.onUriFail(new Exception("no picture"));
        item.listener.onUriFail(null);
        assertEquals(List.of(-1, -1), mProgress);
        assertNull(chooser());

        ShareUtil.share(item, mActivity, mListener);
        assertEquals(2, item.asked.size());
    }

    // Videos

    @Test
    public void aVideoIsScannedFirst() {
        Post post = video("video");
        ShareUtil.share(post, mActivity, mListener);
        Videos.listener.onUriReady(Uri.parse("/Pictures/Tapt/VID_1.mp4"));
        assertEquals(List.of(100), mProgress);
        assertEquals(List.of("[/Pictures/Tapt/VID_1.mp4][video/mp4]"), Scanner.asked);
        assertNull(chooser());

        Scanner.listener.onScanCompleted("/Pictures/Tapt/VID_1.mp4", SCANNED);
        assertEquals(SCANNED, assertShares("video/mp4", "video"));

        ShareUtil.share(post, mActivity, mListener);
        assertEquals(SCANNED, assertShares("video/mp4", "video"));
        assertEquals(1, Scanner.asked.size());
    }

    /** Oddity: if Android can't scan the video, sharing crashes, and so does each later try. */
    @Test
    public void aVideoThatCannotBeScanned() {
        Post post = video("unscanned");
        ShareUtil.share(post, mActivity, mListener);
        Videos.listener.onUriReady(Uri.parse("/VID_2.mp4"));
        assertThrows(NullPointerException.class, () -> Scanner.listener.onScanCompleted("/VID_2.mp4", null));
        assertThrows(NullPointerException.class, () -> ShareUtil.share(post, mActivity, mListener));
        assertNull(chooser());
    }

    // Something is missing

    /** Oddity: the same when there is no folder for the picture. */
    @Test
    public void nothingWasSaved() {
        Item item = new Item("unsaved");
        ShareUtil.share(item, mActivity, mListener);
        assertThrows(NullPointerException.class, () -> item.listener.onUriReady(null));
        assertThrows(NullPointerException.class, () -> ShareUtil.share(item, mActivity, mListener));
        assertEquals(1, item.asked.size());

        ShareUtil.share(video("unsaved video"), mActivity, mListener);
        assertThrows(NullPointerException.class, () -> Videos.listener.onUriReady(null));
        assertTrue(Scanner.asked.isEmpty());
        assertNull(chooser());
    }

    /** After the question for the permission nobody listens. Oddity: that only works the first time. */
    @Test
    public void withoutAListener() {
        Item item = new Item("quiet");
        ShareUtil.share(item, mActivity, null);
        item.listener.onUriProgress(10);
        item.listener.onUriReady(PICTURE);
        assertShares("image/jpg", "quiet");
        assertThrows(NullPointerException.class, () -> ShareUtil.share(item, mActivity, null));
        assertNull(chooser());
    }

    /** Oddity: nobody is told. */
    @Test
    @Config(sdk = 24)
    public void nothingHappensWithoutThePermission() {
        Item item = new Item("permission");
        ShareUtil.share(item, mActivity, mListener);
        assertTrue(item.asked.isEmpty() && mProgress.isEmpty());

        shadowOf(mActivity).grantPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        ShareUtil.share(item, mActivity, mListener);
        assertEquals(1, item.asked.size());
    }

    /** Screens pass getContext(), which is null once they are gone. */
    @Test
    public void withoutAContext() {
        Item item = new Item("gone");
        ShareUtil.share(item, null, mListener);
        assertEquals(1, item.asked.size());
        assertThrows(NullPointerException.class, () -> item.listener.onUriReady(PICTURE));
        assertEquals(List.of(100), mProgress);

        // It was made, so the next try has it
        ShareUtil.share(item, mActivity, mListener);
        assertEquals(PICTURE, assertShares("image/jpg", "gone"));
    }
}
