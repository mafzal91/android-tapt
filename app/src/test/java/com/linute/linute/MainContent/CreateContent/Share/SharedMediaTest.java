package com.linute.linute.MainContent.CreateContent.Share;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.ClipData;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.MainContent.CreateContent.Share.ShareRules.Kind;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowContentResolver;
import org.robolectric.shadows.ShadowMediaMetadataRetriever;
import org.robolectric.shadows.util.DataSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** What {@link SharedMedia} does today, odd cases too. */
@RunWith(AndroidJUnit4.class)
@Config(application = Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SharedMediaTest {

    private static final Uri A = Uri.parse("content://other.app/a");
    private static final Uri B = Uri.parse("content://other.app/b");

    private final Application mApp = ApplicationProvider.getApplicationContext();
    private final File mDir = new File(mApp.getFilesDir(), "shared");

    // Reading the intent

    private static Intent send(Uri uri) {
        return new Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uri);
    }

    private static Intent sendMultiple(Uri... uris) {
        return new Intent(Intent.ACTION_SEND_MULTIPLE)
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, new ArrayList<>(Arrays.asList(uris)));
    }

    private static ClipData clip(Uri... uris) {
        ClipData clip = ClipData.newPlainText("", "only words");
        for (Uri uri : uris) clip.addItem(new ClipData.Item(uri));
        return clip;
    }

    @Test
    public void readsWhatWasShared() {
        assertEquals(List.of(A), SharedMedia.streams(send(A)));
        assertEquals(List.of(B, A), SharedMedia.streams(sendMultiple(B, null, A)));
    }

    @Test
    public void otherIntentsHaveNothing() {
        assertEquals(List.of(), SharedMedia.streams(new Intent()));
        assertEquals(List.of(), SharedMedia.streams(new Intent(Intent.ACTION_SEND)));
        assertEquals(List.of(), SharedMedia.streams(new Intent(Intent.ACTION_SEND_MULTIPLE)));
        assertEquals(List.of(), SharedMedia.streams(sendMultiple()));
        assertEquals(List.of(), SharedMedia.streams(send(A).setAction(Intent.ACTION_VIEW)));
    }

    @Test
    public void theClipIsOnlyUsedWhenThereIsNothingElse() {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setClipData(clip(B, A));
        assertEquals(List.of(B, A), SharedMedia.streams(intent));

        intent = send(A);
        intent.setClipData(clip(B));
        assertEquals(List.of(A), SharedMedia.streams(intent));

        intent = new Intent();
        intent.setClipData(clip());
        assertEquals(List.of(), SharedMedia.streams(intent));
    }

    // The type

    /** Answers with the last part of the address, or fails. */
    public static class Provider extends ContentProvider {
        @Override
        public String getType(Uri uri) {
            if (uri.getPath().equals("/fails")) throw new IllegalStateException();
            return uri.getPath().equals("/unknown") ? null : "image" + uri.getPath();
        }

        @Override
        public boolean onCreate() {
            return true;
        }

        @Override
        public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
            return null;
        }

        @Override
        public Uri insert(Uri uri, ContentValues values) {
            return null;
        }

        @Override
        public int delete(Uri uri, String where, String[] args) {
            return 0;
        }

        @Override
        public int update(Uri uri, ContentValues values, String where, String[] args) {
            return 0;
        }
    }

    @Test
    public void asksTheOtherAppForTheType() {
        ShadowContentResolver.registerProviderInternal("types", new Provider());
        assertEquals("image/png", SharedMedia.typeOf(mApp, Uri.parse("content://types/png")));
        assertNull(SharedMedia.typeOf(mApp, Uri.parse("content://types/unknown")));
        assertNull(SharedMedia.typeOf(mApp, Uri.parse("content://types/fails")));
    }

    // Copying

    private static byte[] png(int size) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, out);
        return out.toByteArray();
    }

    private void provide(Uri uri, InputStream in) {
        shadowOf(mApp.getContentResolver()).registerInputStream(uri, in);
    }

    private void provideVideo(Uri uri, String duration) {
        ShadowMediaMetadataRetriever.addMetadata(DataSource.toDataSource(mApp, uri),
                MediaMetadataRetriever.METADATA_KEY_DURATION, duration);
    }

    private void assertRefused(int message, Uri uri, Kind kind) {
        SharedMedia.ShareException e = assertThrows(SharedMedia.ShareException.class,
                () -> SharedMedia.importMedia(mApp, uri, kind, null));
        assertEquals(message, e.messageRes);
        assertNull(e.getMessage());
    }

    private String[] copies() {
        return mDir.list();
    }

    @Test
    public void copiesAPicture() throws Exception {
        byte[] picture = Arrays.copyOf(png(4), 200_000); // more than one round of copying
        picture[150_000] = 7;
        boolean[] closed = {false};
        provide(A, new ByteArrayInputStream(picture) {
            @Override
            public void close() {
                closed[0] = true;
            }
        });
        long before = System.currentTimeMillis();
        File file = SharedMedia.importMedia(mApp, A, Kind.IMAGE, "image/png");

        assertEquals(mDir, file.getParentFile());
        assertTrue(file.getName(), file.getName().matches("share-\\d+\\.png"));
        long time = Long.parseLong(file.getName().replaceAll("\\D", ""));
        assertTrue(time >= before && time <= System.currentTimeMillis());
        assertArrayEquals(picture, Files.readAllBytes(file.toPath()));
        assertTrue(closed[0]);
    }

    @Test
    public void onlyTheNewestCopyStays() throws Exception {
        assertTrue(mDir.mkdirs());
        assertTrue(new File(mDir, "share-1.jpg").createNewFile());
        provide(A, new ByteArrayInputStream(png(4)));
        File file = SharedMedia.importMedia(mApp, A, Kind.IMAGE, null);
        assertArrayEquals(new String[]{file.getName()}, copies());
        assertTrue(file.getName().endsWith(".jpg"));
    }

    @Test
    public void somethingElseIsNoPicture() {
        provide(A, new ByteArrayInputStream("words".getBytes()));
        assertRefused(R.string.share_unreadable, A, Kind.IMAGE);
        assertEquals(0, copies().length);
    }

    /** Fails after the first bytes. */
    private static InputStream broken(Exception e) {
        return new InputStream() {
            private boolean mStarted;

            @Override
            public int read() {
                return 1;
            }

            @Override
            public int read(byte[] bytes, int from, int length) throws IOException {
                if (!mStarted) {
                    mStarted = true;
                    return 10;
                }
                if (e instanceof IOException) throw (IOException) e;
                throw (RuntimeException) e;
            }
        };
    }

    @Test
    public void aCopyThatFailsIsDeleted() {
        for (Exception e : new Exception[]{new IOException(), new SecurityException()}) {
            provide(A, broken(e));
            assertRefused(R.string.share_unreadable, A, Kind.IMAGE);
            assertEquals(e.toString(), 0, copies().length);
        }
    }

    @Test
    public void nothingToRead() {
        shadowOf(mApp.getContentResolver()).registerInputStreamSupplier(A, () -> null);
        assertRefused(R.string.share_unreadable, A, Kind.IMAGE);
        shadowOf(mApp.getContentResolver()).registerInputStreamSupplier(B, () -> {
            throw new SecurityException();
        });
        assertRefused(R.string.share_unreadable, B, Kind.IMAGE);
        assertEquals(0, copies().length);
    }

    @Test
    public void noFolderForTheCopy() throws Exception {
        assertTrue(mDir.createNewFile());
        provide(A, new ByteArrayInputStream(png(4)));
        assertRefused(R.string.share_unreadable, A, Kind.IMAGE);
    }

    @Test
    public void copiesAVideoOfTheRightLength() throws Exception {
        provideVideo(A, "2000");
        provide(A, new ByteArrayInputStream(new byte[]{1, 2, 3}));
        File file = SharedMedia.importMedia(mApp, A, Kind.VIDEO, "video/webm");
        assertTrue(file.getName().endsWith(".webm"));
        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(file.toPath()));
    }

    /** The check comes first, so the copy from before is still there. */
    @Test
    public void aVideoOfTheWrongLengthIsNotCopied() throws Exception {
        assertTrue(mDir.mkdirs());
        assertTrue(new File(mDir, "share-1.jpg").createNewFile());
        for (String duration : new String[]{"0", "1750", "30500"}) {
            provideVideo(A, duration);
            assertRefused(R.string.share_video_length, A, Kind.VIDEO);
        }
        for (String duration : new String[]{null, "", "long"}) {
            provideVideo(A, duration);
            assertRefused(R.string.share_unreadable, A, Kind.VIDEO);
        }
        ShadowMediaMetadataRetriever.addException(DataSource.toDataSource(mApp, B), new IllegalArgumentException());
        assertRefused(R.string.share_unreadable, B, Kind.VIDEO);
        assertArrayEquals(new String[]{"share-1.jpg"}, copies());
    }

    // Waiting for the composer

    private SharedPreferences prefs() {
        return mApp.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE);
    }

    private File file() throws IOException {
        File file = new File(mApp.getFilesDir(), "waiting.jpg");
        assertTrue(file.exists() || file.createNewFile());
        return file;
    }

    /** The names stay: a share can wait while the app is updated. */
    private void store(String path, String kind, long at) {
        prefs().edit().putString("sharedMediaPath", path).putString("sharedMediaKind", kind)
                .putLong("sharedMediaAt", at).commit();
    }

    private void assertNothingWaits() {
        assertNull(SharedMedia.takePending(mApp));
        assertTrue(prefs().getAll().toString(), prefs().getAll().isEmpty());
    }

    @Test
    public void aShareWaitsOnce() throws Exception {
        for (Kind kind : new Kind[]{Kind.IMAGE, Kind.VIDEO}) {
            long before = System.currentTimeMillis();
            SharedMedia.savePending(mApp, file(), kind);
            assertEquals(file().getPath(), prefs().getString("sharedMediaPath", null));
            assertEquals(kind.name(), prefs().getString("sharedMediaKind", null));
            long at = prefs().getLong("sharedMediaAt", 0);
            assertTrue(at >= before && at <= System.currentTimeMillis());

            SharedMedia.Pending pending = SharedMedia.takePending(mApp);
            assertEquals(file().getPath(), pending.path);
            assertEquals(kind, pending.kind);
            assertNothingWaits();
        }
    }

    @Test
    public void aShareThatIsNoGoodIsForgotten() throws Exception {
        long now = System.currentTimeMillis();
        String path = file().getPath();

        store(path, "IMAGE", now - ShareRules.PENDING_TTL_MS - 1000);
        assertNothingWaits();
        store(path, "IMAGE", now + 60_000);
        assertNothingWaits();
        store(path + "x", "IMAGE", now);
        assertNothingWaits();
        store(mApp.getFilesDir().getPath(), "IMAGE", now);
        assertNothingWaits();
        for (String kind : new String[]{"UNSUPPORTED", "image", "", null}) {
            store(path, kind, now);
            assertNothingWaits();
        }
    }

    /** Oddity: without a path the rest stays. */
    @Test
    public void nothingIsClearedWithoutAPath() {
        store(null, "IMAGE", 5);
        prefs().edit().putString("other", "stays").commit();
        assertNull(SharedMedia.takePending(mApp));
        assertEquals(3, prefs().getAll().size());
        assertFalse(prefs().contains("sharedMediaPath"));
    }
}
