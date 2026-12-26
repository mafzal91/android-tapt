package com.linute.linute.ProfileCamera;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.GraphicsMode;

@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CropViewTest {

    private static final int SECOND = 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT;

    private CropView mView;

    @Before
    public void setUp() {
        mView = new CropView(ApplicationProvider.getApplicationContext());
        mView.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(700, View.MeasureSpec.EXACTLY));
        mView.layout(0, 0, 400, 700);
    }

    @Test
    public void nothingToCropWithoutAnImage() {
        assertNull(mView.crop());
    }

    // Three 200px stripes, shown at twice the size. The square is 400px, or one stripe.
    @Test
    public void cropsTheMiddleUntilDragged() {
        mView.setImageBitmap(stripes());
        assertCropped(Color.GREEN, Color.GREEN);

        touch(MotionEvent.ACTION_DOWN, 300, 350);
        touch(MotionEvent.ACTION_MOVE, 100, 350);
        touch(MotionEvent.ACTION_UP, 100, 350);
        assertCropped(Color.GREEN, Color.BLUE);
    }

    @Test
    public void imageCannotLeaveTheSquare() {
        mView.setImageBitmap(stripes());

        touch(MotionEvent.ACTION_DOWN, 0, 0);
        touch(MotionEvent.ACTION_MOVE, 5000, 5000);
        touch(MotionEvent.ACTION_UP, 5000, 5000);
        assertCropped(Color.RED, Color.RED);
    }

    @Test
    public void pinchZoomsInAndTheLastFingerGoesOnDragging() {
        mView.setImageBitmap(stripes());

        touch(MotionEvent.ACTION_DOWN, 150, 350);
        touch(MotionEvent.ACTION_POINTER_DOWN | SECOND, 150, 350, 250, 350);
        touch(MotionEvent.ACTION_MOVE, 100, 350, 300, 350);
        // Twice as large, so half a stripe fills the square
        assertCropped(Color.GREEN, Color.GREEN);

        touch(MotionEvent.ACTION_POINTER_UP | SECOND, 100, 350, 300, 350);
        assertCropped(Color.GREEN, Color.GREEN);
        touch(MotionEvent.ACTION_MOVE, -100, 350);
        assertCropped(Color.GREEN, Color.GREEN);
        touch(MotionEvent.ACTION_MOVE, -300, 350);
        touch(MotionEvent.ACTION_UP, -300, 350);
        assertCropped(Color.GREEN, Color.BLUE);
    }

    private void assertCropped(int left, int right) {
        Bitmap cropped = mView.crop();
        assertEquals(400, cropped.getWidth());
        assertEquals(400, cropped.getHeight());
        assertEquals(left, cropped.getPixel(20, 200));
        assertEquals(right, cropped.getPixel(380, 200));
    }

    private static Bitmap stripes() {
        Bitmap image = Bitmap.createBitmap(600, 200, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        Paint paint = new Paint();
        int[] colors = {Color.RED, Color.GREEN, Color.BLUE};
        for (int i = 0; i < 3; i++) {
            paint.setColor(colors[i]);
            canvas.drawRect(i * 200, 0, (i + 1) * 200, 200, paint);
        }
        return image;
    }

    private void touch(int action, float... xy) {
        int count = xy.length / 2;
        MotionEvent.PointerProperties[] fingers = new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] places = new MotionEvent.PointerCoords[count];
        for (int i = 0; i < count; i++) {
            fingers[i] = new MotionEvent.PointerProperties();
            fingers[i].id = i;
            places[i] = new MotionEvent.PointerCoords();
            places[i].x = xy[2 * i];
            places[i].y = xy[2 * i + 1];
        }
        mView.dispatchTouchEvent(MotionEvent.obtain(0, 0, action, count, fingers, places, 0, 0, 1, 1, 0, 0, 0, 0));
    }
}
