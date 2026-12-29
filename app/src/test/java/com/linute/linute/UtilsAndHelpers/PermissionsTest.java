package com.linute.linute.UtilsAndHelpers;

import static android.Manifest.permission.ACCESS_COARSE_LOCATION;
import static android.Manifest.permission.ACCESS_FINE_LOCATION;
import static android.Manifest.permission.CAMERA;
import static android.Manifest.permission.READ_EXTERNAL_STORAGE;
import static android.Manifest.permission.READ_MEDIA_IMAGES;
import static android.Manifest.permission.READ_MEDIA_VIDEO;
import static android.Manifest.permission.WRITE_EXTERNAL_STORAGE;
import static android.content.pm.PackageManager.PERMISSION_DENIED;
import static android.content.pm.PackageManager.PERMISSION_GRANTED;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/** {@link StoragePermissions} and {@link LocationPermissions}. The first differs by Android version. */
@RunWith(AndroidJUnit4.class)
@Config(application = Application.class)
public class PermissionsTest {

    private final Application mApp = ApplicationProvider.getApplicationContext();

    @Test
    @Config(sdk = 24)
    public void storageOnTheOldestAndroid() {
        assertArrayEquals(new String[]{WRITE_EXTERNAL_STORAGE}, StoragePermissions.WRITE);
        assertArrayEquals(new String[]{READ_EXTERNAL_STORAGE}, StoragePermissions.READ);
        assertFalse(StoragePermissions.canWrite(mApp));
        assertFalse(StoragePermissions.canRead(mApp));

        shadowOf(mApp).grantPermissions(WRITE_EXTERNAL_STORAGE);
        assertTrue(StoragePermissions.canWrite(mApp));
        assertFalse(StoragePermissions.canRead(mApp));

        shadowOf(mApp).grantPermissions(READ_EXTERNAL_STORAGE);
        assertTrue(StoragePermissions.canRead(mApp));

        assertThrows(NullPointerException.class, () -> StoragePermissions.canWrite(null));
    }

    @Test
    @Config(sdk = 30)
    public void savingNeedsNothingFromAndroid11() {
        assertArrayEquals(new String[0], StoragePermissions.WRITE);
        assertArrayEquals(new String[]{READ_EXTERNAL_STORAGE}, StoragePermissions.READ);
        assertTrue(StoragePermissions.canWrite(mApp));
        assertFalse(StoragePermissions.canRead(mApp));
    }

    /** Screens ask with getContext(), which is null once they are gone. */
    @Test
    @Config(sdk = {30, 34})
    public void withoutAContext() {
        assertTrue(StoragePermissions.canWrite(null));
        assertThrows(NullPointerException.class, () -> StoragePermissions.canRead(null));
        assertThrows(NullPointerException.class, () -> LocationPermissions.granted(null));
    }

    @Test
    @Config(sdk = 34)
    public void readingNeedsPicturesAndVideosFromAndroid13() {
        assertArrayEquals(new String[0], StoragePermissions.WRITE);
        assertArrayEquals(new String[]{READ_MEDIA_IMAGES, READ_MEDIA_VIDEO}, StoragePermissions.READ);
        shadowOf(mApp).grantPermissions(READ_EXTERNAL_STORAGE, READ_MEDIA_VIDEO);
        assertFalse(StoragePermissions.canRead(mApp));
        shadowOf(mApp).grantPermissions(READ_MEDIA_IMAGES);
        assertTrue(StoragePermissions.canRead(mApp));
    }

    @Test
    public void eitherLocationIsEnough() {
        assertArrayEquals(new String[]{ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION}, LocationPermissions.REQUEST);
        assertFalse(LocationPermissions.granted(mApp));
        shadowOf(mApp).grantPermissions(ACCESS_COARSE_LOCATION);
        assertTrue(LocationPermissions.granted(mApp));
        shadowOf(mApp).denyPermissions(ACCESS_COARSE_LOCATION);
        shadowOf(mApp).grantPermissions(ACCESS_FINE_LOCATION);
        assertTrue(LocationPermissions.granted(mApp));
    }

    @Test
    public void answerToTheQuestionForTheLocation() {
        String[] asked = {CAMERA, ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION};
        assertTrue(LocationPermissions.granted(asked, results(PERMISSION_DENIED, PERMISSION_GRANTED, PERMISSION_DENIED)));
        assertTrue(LocationPermissions.granted(asked, results(PERMISSION_DENIED, PERMISSION_DENIED, PERMISSION_GRANTED)));
        assertFalse(LocationPermissions.granted(asked, results(PERMISSION_GRANTED, PERMISSION_DENIED, PERMISSION_DENIED)));
        // Android sends nothing when the question was interrupted
        assertFalse(LocationPermissions.granted(new String[0], new int[0]));
        assertFalse(LocationPermissions.granted(asked, results(PERMISSION_GRANTED)));
        assertFalse(LocationPermissions.granted(new String[]{CAMERA}, results(PERMISSION_DENIED, PERMISSION_GRANTED)));
    }

    private static int[] results(int... results) {
        return results;
    }
}
