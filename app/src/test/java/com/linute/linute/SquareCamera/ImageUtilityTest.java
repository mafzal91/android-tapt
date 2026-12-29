package com.linute.linute.SquareCamera;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Environment;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.MainContent.EditScreen.PostOptions;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

/** What {@link ImageUtility} does today, odd cases too. */
@RunWith(AndroidJUnit4.class)
@Config(application = Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ImageUtilityTest {

    private static final Bitmap.CompressFormat JPEG = Bitmap.CompressFormat.JPEG;
    private static final Bitmap.CompressFormat PNG = Bitmap.CompressFormat.PNG;

    private final Application mApp = ApplicationProvider.getApplicationContext();
    private final File mPictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
    private final File mTapt = new File(mPictures, "Tapt");
    private final File mUploads = new File(mApp.getFilesDir(), "uploads");
    private final Locale mLocale = Locale.getDefault();

    @After
    public void tearDown() {
        Locale.setDefault(mLocale);
    }

    private static Bitmap bitmap(int color) {
        Bitmap bitmap = Bitmap.createBitmap(8, 4, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(color);
        return bitmap;
    }

    private static void assertPicture(String type, int color, Uri uri) {
        assertEquals("file", uri.getScheme());
        BitmapFactory.Options options = new BitmapFactory.Options();
        Bitmap bitmap = BitmapFactory.decodeFile(uri.getPath(), options);
        assertEquals(type, options.outMimeType);
        assertEquals(8, bitmap.getWidth());
        assertEquals(4, bitmap.getHeight());
        // A JPEG can be slightly off
        int pixel = bitmap.getPixel(4, 2);
        assertEquals(Color.red(color), Color.red(pixel), 3);
        assertEquals(Color.green(color), Color.green(pixel), 3);
        assertEquals(Color.blue(color), Color.blue(pixel), 3);
    }

    /** The gallery is told about exactly these files. */
    private void assertAnnounced(Uri... uris) {
        List<Intent> intents = shadowOf(mApp).getBroadcastIntents();
        assertEquals(uris.length, intents.size());
        for (int i = 0; i < uris.length; i++) {
            assertEquals(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, intents.get(i).getAction());
            assertEquals(uris[i], intents.get(i).getData());
        }
    }

    /** Puts a file where the folder should be, so the folder can't be made. */
    private static void block(File dir) throws IOException {
        File parent = dir.getParentFile();
        assertTrue(parent.isDirectory() || parent.mkdirs());
        assertTrue(!dir.exists() || dir.delete());
        assertTrue(dir.createNewFile());
    }

    // A picture on the phone

    @Test
    public void savesAPictureOnThePhone() {
        assertFalse(mTapt.exists());
        Uri uri = ImageUtility.savePicture(mApp, bitmap(Color.RED));

        File file = new File(uri.getPath());
        assertEquals(mTapt, file.getParentFile());
        assertTrue(file.getName(), file.getName().matches("IMG_[0-9]{8}_[0-9]{6}\\.jpg"));
        assertPicture("image/jpeg", Color.RED, uri);
        assertAnnounced(uri);
    }

    /** 100 is the best quality. A lower one would lose some of these single pixels. */
    @Test
    public void picturesKeepTheirQuality() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
        for (int i = 0; i < 32 * 32; i++) bitmap.setPixel(i % 32, i / 32, Color.rgb(i * 7 % 256, i * 13 % 256, i * 29 % 256));
        ByteArrayOutputStream best = new ByteArrayOutputStream();
        bitmap.compress(JPEG, 100, best);

        for (Uri uri : List.of(
                ImageUtility.savePicture(mApp, bitmap),
                ImageUtility.savePictureToCache(mApp, bitmap),
                ImageUtility.savePictureForUpload(mApp, bitmap, JPEG))) {
            assertArrayEquals(best.toByteArray(), Files.readAllBytes(new File(uri.getPath()).toPath()));
        }
    }

    /** Oddity: the names use the digits of the phone's language. */
    @Test
    public void namesFollowTheLanguageOfThePhone() {
        Locale.setDefault(Locale.forLanguageTag("ar-EG"));
        String digits = "[\u0660-\u0669]";
        String picture = new File(ImageUtility.savePicture(mApp, bitmap(Color.RED)).getPath()).getName();
        assertTrue(picture, picture.matches("IMG_" + digits + "{8}_" + digits + "{6}\\.jpg"));
        String video = new File(ImageUtility.getVideoUri()).getName();
        assertTrue(video, video.matches("VID_" + digits + "{8}_" + digits + "{6}\\.mp4"));
    }

    @Test
    public void nothingIsSavedWithoutAFolder() {
        assertTrue(mPictures.setWritable(false));
        try {
            assertNull(ImageUtility.savePicture(mApp, bitmap(Color.RED)));
            assertNull(ImageUtility.getVideoUri());
        } finally {
            assertTrue(mPictures.setWritable(true));
        }
        assertAnnounced();
    }

    /** Oddity: a file named Tapt counts as the folder. Nothing is saved, and nobody hears of it. */
    @Test
    public void aFileInPlaceOfTheFolder() throws Exception {
        block(mTapt);
        Uri uri = ImageUtility.savePicture(mApp, bitmap(Color.RED));
        assertFalse(new File(uri.getPath()).exists());
        assertAnnounced(uri);
        assertTrue(ImageUtility.getVideoUri().startsWith(mTapt.getPath() + "/VID_"));
    }

    /** Screens pass getActivity(), which is null once they are gone. The picture is saved by then. */
    @Test
    public void aPictureWithoutAContext() {
        assertThrows(NullPointerException.class, () -> ImageUtility.savePicture(null, bitmap(Color.RED)));
        File[] files = mTapt.listFiles();
        assertEquals(1, files.length);
        assertPicture("image/jpeg", Color.RED, Uri.fromFile(files[0]));
    }

    /** Oddity: an empty file stays. */
    @Test
    public void noPictureAtAll() {
        assertThrows(NullPointerException.class, () -> ImageUtility.savePicture(mApp, null));
        assertEquals(0, mTapt.listFiles()[0].length());
        assertAnnounced();
    }

    // A picture in the cache

    @Test
    public void theCacheHasOnePicture() {
        Uri uri = ImageUtility.savePictureToCache(mApp, bitmap(Color.RED));
        assertEquals(new File(mApp.getCacheDir(), "temp.jpg"), new File(uri.getPath()));
        assertPicture("image/jpeg", Color.RED, uri);

        assertEquals(uri, ImageUtility.savePictureToCache(mApp, bitmap(Color.BLUE)));
        assertPicture("image/jpeg", Color.BLUE, uri);
        assertAnnounced();
    }

    @Test
    public void theCacheWithoutAContextOrPicture() {
        assertNull(ImageUtility.savePictureToCache(null, bitmap(Color.RED)));
        assertNull(ImageUtility.savePictureToCache(null, null));

        Uri uri = ImageUtility.savePictureToCache(mApp, bitmap(Color.RED));
        assertThrows(NullPointerException.class, () -> ImageUtility.savePictureToCache(mApp, null));
        assertPicture("image/jpeg", Color.RED, uri);
    }

    /** Oddity: nobody hears that it was not saved. */
    @Test
    public void theCacheCannotBeWritten() {
        assertTrue(new File(mApp.getCacheDir(), "temp.jpg").mkdirs());
        Uri uri = ImageUtility.savePictureToCache(mApp, bitmap(Color.RED));
        assertEquals("temp.jpg", uri.getLastPathSegment());
        assertTrue(new File(uri.getPath()).isDirectory());
    }

    // A picture to post

    @Test
    public void onlyCameraPhotosGetACopyOnThePhone() {
        for (PostOptions.ContentType type : PostOptions.ContentType.values()) {
            assertEquals(type != PostOptions.ContentType.UploadedPhoto, ImageUtility.keepsPhoneCopy(type));
        }
        assertTrue(ImageUtility.keepsPhoneCopy(null));
    }

    @Test
    public void aPostFromTheCamera() {
        Uri uri = ImageUtility.savePostPicture(mApp, bitmap(Color.RED), PostOptions.ContentType.Photo);
        assertEquals(mTapt, new File(uri.getPath()).getParentFile());
        assertPicture("image/jpeg", Color.RED, uri);
        assertAnnounced(uri);
        assertFalse(mUploads.exists());
    }

    @Test
    public void aPostFromTheGallery() {
        Uri uri = ImageUtility.savePostPicture(mApp, bitmap(Color.RED), PostOptions.ContentType.UploadedPhoto);
        assertEquals(mUploads, new File(uri.getPath()).getParentFile());
        assertPicture("image/jpeg", Color.RED, uri);
        assertAnnounced();
        assertFalse(mTapt.exists());
    }

    @Test
    public void eachUploadHasItsOwnPicture() {
        Uri jpeg = ImageUtility.savePictureForUpload(mApp, bitmap(Color.RED), JPEG);
        Uri png = ImageUtility.savePictureForUpload(mApp, bitmap(Color.BLUE), PNG);
        Uri other = ImageUtility.savePictureForUpload(mApp, bitmap(Color.GREEN), JPEG);
        assertNotEquals(jpeg, other);

        assertTrue(jpeg.getLastPathSegment().matches("image.+\\.jpg"));
        assertTrue(png.getLastPathSegment().matches("image.+\\.png"));
        assertPicture("image/jpeg", Color.RED, jpeg);
        assertPicture("image/png", Color.BLUE, png);
        assertPicture("image/jpeg", Color.GREEN, other);
        assertEquals(3, mUploads.listFiles().length);
    }

    @Test
    public void noUploadWithoutAFolderContextOrPicture() throws Exception {
        assertThrows(NullPointerException.class, () -> ImageUtility.savePictureForUpload(null, bitmap(Color.RED), JPEG));
        assertThrows(NullPointerException.class, () -> ImageUtility.savePictureForUpload(mApp, null, JPEG));
        for (File file : mUploads.listFiles()) assertTrue(file.delete());

        block(mUploads);
        assertNull(ImageUtility.savePictureForUpload(mApp, bitmap(Color.RED), JPEG));
        assertNull(ImageUtility.savePictureForUpload(mApp, null, JPEG));
    }

    @Test
    public void anUploadThatCannotBeWritten() {
        assertTrue(mUploads.mkdirs());
        assertTrue(mUploads.setWritable(false));
        try {
            assertNull(ImageUtility.savePictureForUpload(mApp, bitmap(Color.RED), JPEG));
        } finally {
            assertTrue(mUploads.setWritable(true));
        }
    }

    // Videos

    @Test
    public void aVideoGetsANameButNoFile() {
        File file = new File(ImageUtility.getVideoUri());
        assertEquals(mTapt, file.getParentFile());
        assertTrue(file.getName(), file.getName().matches("VID_[0-9]{8}_[0-9]{6}\\.mp4"));
        assertTrue(mTapt.isDirectory());
        assertFalse(file.exists());
    }

    @Test
    public void tellsTheGalleryAboutAVideo() {
        ImageUtility.broadcastVideo(mApp, "/videos/a b.mp4");
        assertAnnounced(Uri.parse("file:///videos/a%20b.mp4"));
        assertThrows(NullPointerException.class, () -> ImageUtility.broadcastVideo(mApp, null));
        assertThrows(NullPointerException.class, () -> ImageUtility.broadcastVideo(null, "/videos/a.mp4"));
    }

    @Test
    public void deletesAVideo() throws Exception {
        File video = new File(mApp.getCacheDir(), "a b.mp4");
        try (FileOutputStream out = new FileOutputStream(video)) {
            out.write(1);
        }
        ImageUtility.deleteCachedVideo(Uri.fromFile(video));
        assertFalse(video.exists());

        ImageUtility.deleteCachedVideo(Uri.fromFile(video));
        ImageUtility.deleteCachedVideo(null);
        assertThrows(NullPointerException.class, () -> ImageUtility.deleteCachedVideo(Uri.parse("mailto:jo")));
    }

    // A picture of a view

    @Test
    public void aViewIsDrawnOverItsBackground() {
        View view = new View(mApp) {
            @Override
            protected void onDraw(Canvas canvas) {
                Paint paint = new Paint();
                paint.setColor(Color.GREEN);
                canvas.drawRect(0, 0, 5, 20, paint);
            }
        };
        view.layout(3, 3, 13, 23);
        Bitmap plain = ImageUtility.getBitmapFromView(view);
        assertEquals(10, plain.getWidth());
        assertEquals(20, plain.getHeight());
        assertEquals(Bitmap.Config.ARGB_8888, plain.getConfig());
        assertEquals(Color.GREEN, plain.getPixel(2, 10));
        assertEquals(Color.WHITE, plain.getPixel(8, 10));

        view.setBackgroundColor(Color.BLUE);
        Bitmap blue = ImageUtility.getBitmapFromView(view);
        assertEquals(Color.GREEN, blue.getPixel(2, 10));
        assertEquals(Color.BLUE, blue.getPixel(8, 10));
    }

    /** White is only for a view without a background, not under one you can see through. */
    @Test
    public void aSeeThroughBackgroundStaysSeeThrough() {
        View view = new View(mApp);
        view.layout(0, 0, 10, 10);
        view.setBackgroundColor(Color.TRANSPARENT);
        assertEquals(Color.TRANSPARENT, ImageUtility.getBitmapFromView(view).getPixel(5, 5));
    }

    @Test
    public void aViewWithoutASizeHasNoPicture() {
        assertThrows(IllegalArgumentException.class, () -> ImageUtility.getBitmapFromView(new View(mApp)));
    }
}
