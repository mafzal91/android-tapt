package com.linute.linute.ProfileCamera;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowToast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** Picking a profile picture from the gallery when something goes wrong. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ProfilePictureGalleryTest {

    private final Context mContext = ApplicationProvider.getApplicationContext();

    @Test
    public void aPictureThatCantBeReadOpensThePickerAgain() throws Exception {
        File broken = new File(mContext.getCacheDir(), "broken.jpg");
        try (FileOutputStream out = new FileOutputStream(broken)) {
            out.write("not a picture".getBytes());
        }
        assertPicksAgain(Uri.fromFile(broken));
    }

    @Test
    public void soDoesAPickWithoutAPicture() throws Exception {
        assertPicksAgain(null);
    }

    private void assertPicksAgain(Uri picked) throws Exception {
        Activity activity = Robolectric.buildActivity(ProfileCameraActivity.class,
                new Intent().putExtra(ProfileCameraActivity.TYPE_KEY, ProfileCameraActivity.TYPE_GALLERY)).setup().get();
        ShadowActivity shadow = shadowOf(activity);
        ShadowActivity.IntentForResult picker = shadow.getNextStartedActivityForResult();
        assertNotNull(picker);

        shadow.receiveResult(picker.intent, Activity.RESULT_OK, new Intent().setData(picked));
        ShadowActivity.IntentForResult again = null;
        for (int i = 0; i < 500 && again == null; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            again = shadow.getNextStartedActivityForResult();
            Thread.sleep(10);
        }

        assertNotNull(again);
        assertNull(shadow.getNextStartedActivityForResult());
        assertEquals(mContext.getString(R.string.crop_open_failed), ShadowToast.getTextOfLatestToast());
        assertFalse(activity.isFinishing());
    }

    @Test(expected = IOException.class)
    public void aFailedWriteIsAnError() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        OutputStream full = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("no space left");
            }
        };
        ProfilePictureGalleryFragment.writeJpeg(bitmap, full);
    }
}
