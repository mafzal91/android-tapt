package com.linute.linute.ProfileCamera;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.lyft.android.scissors.CropView;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class ProfilePictureGalleryCropTest {

    private final Instrumentation mInstrumentation = InstrumentationRegistry.getInstrumentation();
    private final Context mContext = mInstrumentation.getTargetContext();

    // CropView.setImageURI used scissors' Glide 3 loader, which threw NoSuchMethodError
    @Test
    public void pickedImageLoadsAndCrops() throws Exception {
        File image = writeImage(1200, 800);
        AtomicReference<CropView> view = new AtomicReference<>();
        mInstrumentation.runOnMainSync(() -> {
            CropView cropView = new CropView(mContext);
            cropView.setViewportRatio(1f);
            int size = View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY);
            cropView.measure(size, size);
            cropView.layout(0, 0, 500, 500);
            view.set(cropView);
            ProfilePictureGalleryFragment.showPicked(cropView, Uri.fromFile(image));
        });

        Bitmap loaded = waitForBitmap(view.get());
        AtomicReference<Integer> viewport = new AtomicReference<>();
        mInstrumentation.runOnMainSync(() -> viewport.set(view.get().getViewportWidth()));
        // Scaled down, but still covering the square viewport
        assertTrue(loaded.getWidth() + "x" + loaded.getHeight(),
                loaded.getHeight() >= viewport.get() && loaded.getWidth() < 1200);

        AtomicReference<Bitmap> cropped = new AtomicReference<>();
        mInstrumentation.runOnMainSync(() -> cropped.set(view.get().crop()));
        assertNotNull(cropped.get());
    }

    private Bitmap waitForBitmap(CropView cropView) throws Exception {
        long end = System.currentTimeMillis() + 10000;
        while (System.currentTimeMillis() < end) {
            AtomicReference<Bitmap> bitmap = new AtomicReference<>();
            mInstrumentation.runOnMainSync(() -> bitmap.set(cropView.getImageBitmap()));
            if (bitmap.get() != null) return bitmap.get();
            Thread.sleep(100);
        }
        throw new AssertionError("the picked image never loaded");
    }

    private File writeImage(int width, int height) throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.BLUE);
        File file = new File(mContext.getCacheDir(), "crop-pick.png");
        try (FileOutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        return file;
    }
}
