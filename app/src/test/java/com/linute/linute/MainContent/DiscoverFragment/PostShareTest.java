package com.linute.linute.MainContent.DiscoverFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Looper;
import android.view.ContextThemeWrapper;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The picture that "Share" makes. A video needs a phone. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PostShareTest {

    @Rule
    public final TemporaryFolder mFolder = new TemporaryFolder();

    private final Context mContext = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
            androidx.appcompat.R.style.Theme_AppCompat_Light);

    private static class Result implements BaseFeedItem.OnUriReadyListener {
        final List<Integer> progress = new ArrayList<>();
        final List<Uri> ready = new ArrayList<>();
        final List<Exception> failed = new ArrayList<>();

        @Override
        public void onUriReady(Uri uri) {
            ready.add(uri);
        }

        @Override
        public void onUriProgress(int percent) {
            progress.add(percent);
        }

        @Override
        public void onUriFail(Exception e) {
            failed.add(e);
        }
    }

    private String picture(String name, int width, int height, int color) throws IOException {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(color);
        File file = mFolder.newFile(name);
        try (FileOutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        return Uri.fromFile(file).toString();
    }

    private String missing() {
        return Uri.fromFile(new File(mFolder.getRoot(), "missing.png")).toString();
    }

    private Result share(int type, String image, String profile) throws InterruptedException {
        Post post = new Post(image, "p1", "u1", "Jo Doe");
        post.setUserImage(profile);
        post.setType(type);
        Result result = new Result();
        post.getShareUri(mContext, result);
        long end = System.currentTimeMillis() + 10_000;
        while (result.ready.isEmpty() && result.failed.isEmpty() && System.currentTimeMillis() < end) {
            Thread.sleep(5);
            shadowOf(Looper.getMainLooper()).idle();
        }
        return result;
    }

    @Test
    public void thePictureIsUnderTheHeader() throws Exception {
        for (int type : new int[]{Post.POST_TYPE_STATUS, Post.POST_TYPE_IMAGE}) {
            Result result = share(type, picture("post" + type, 40, 20, Color.BLUE), picture("jo" + type, 5, 5, Color.RED));

            assertEquals(List.of(10, 50, 75), result.progress);
            assertTrue(result.failed.isEmpty());
            Bitmap shared = BitmapFactory.decodeFile(result.ready.get(0).getPath());
            int width = mContext.getResources().getDisplayMetrics().widthPixels;
            assertEquals(width, shared.getWidth());
            // As wide as the header, and below it
            int height = width / 2;
            int header = shared.getHeight() - height;
            assertTrue(header > 0);
            assertBlue(true, shared.getPixel(width / 2, header + 8));
            assertBlue(true, shared.getPixel(width / 2, shared.getHeight() - 8));
            assertBlue(false, shared.getPixel(width / 2, header - 8));
        }
    }

    /** It's saved as a JPEG, so the color can be slightly off. */
    private static void assertBlue(boolean isBlue, int pixel) {
        assertEquals(Integer.toHexString(pixel), isBlue, Color.blue(pixel) > 240 && Color.red(pixel) < 16);
    }

    @Test
    public void failsWithoutOneOfThePictures() throws Exception {
        String post = picture("post", 40, 20, Color.BLUE);
        String jo = picture("jo", 5, 5, Color.RED);
        for (Result result : List.of(share(Post.POST_TYPE_IMAGE, missing(), jo), share(Post.POST_TYPE_IMAGE, post, missing()))) {
            assertEquals(List.of(10), result.progress);
            assertTrue(result.ready.isEmpty());
            assertEquals(1, result.failed.size());
            assertTrue(result.failed.get(0) instanceof IOException);
            assertEquals("Image failed to load", result.failed.get(0).getMessage());
        }
    }

    /** Oddity: nobody is told. */
    @Test
    public void otherTypesDoNothing() {
        Post post = new Post("p1");
        post.setType(4);
        Result result = new Result();
        post.getShareUri(mContext, result);
        assertTrue(result.progress.isEmpty() && result.ready.isEmpty() && result.failed.isEmpty());
    }

    @Test
    public void somebodyHasToListen() {
        Post post = new Post("p1");
        post.setType(4);
        Exception e = assertThrows(IllegalArgumentException.class, () -> post.getShareUri(mContext, null));
        assertEquals("listener can not be null", e.getMessage());
    }
}
