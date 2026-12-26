package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertEquals;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.GraphicsMode;

@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RoundImageViewTest {

    private RoundImageView mView;

    @Before
    public void setUp() {
        mView = new RoundImageView(ApplicationProvider.getApplicationContext());
    }

    @Test
    public void circleHasABorderAndEmptyCorners() {
        mView.setBorder(4, Color.GREEN);
        mView.setImageDrawable(new ColorDrawable(Color.BLUE));

        Bitmap drawn = draw(100, 100);
        assertEquals(0, drawn.getPixel(5, 5));
        assertEquals(Color.GREEN, drawn.getPixel(50, 2));
        assertEquals(Color.BLUE, drawn.getPixel(50, 50));
    }

    @Test
    public void cornersAreCutOff() {
        mView.setCornerRadius(20);
        mView.setImageDrawable(new ColorDrawable(Color.BLUE));

        Bitmap drawn = draw(200, 100);
        assertEquals(0, drawn.getPixel(1, 1));
        assertEquals(Color.BLUE, drawn.getPixel(1, 50));
        assertEquals(Color.BLUE, drawn.getPixel(100, 1));
    }

    @Test
    public void wideImageIsCroppedAtItsSides() {
        Bitmap image = Bitmap.createBitmap(300, 100, Bitmap.Config.ARGB_8888);
        image.eraseColor(Color.RED);
        new Canvas(image).drawRect(100, 0, 200, 100, fill(Color.BLUE));
        mView.setImageBitmap(image);

        Bitmap drawn = draw(100, 100);
        assertEquals(Color.BLUE, drawn.getPixel(2, 50));
        assertEquals(Color.BLUE, drawn.getPixel(97, 50));
    }

    // ImageView keeps one drawable for these and swaps the bitmap inside it
    @Test
    public void secondBitmapReplacesTheFirst() {
        Bitmap first = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
        first.eraseColor(Color.RED);
        Bitmap second = Bitmap.createBitmap(20, 10, Bitmap.Config.ARGB_8888);
        second.eraseColor(Color.BLUE);
        mView.setImageBitmap(first);
        assertEquals(Color.RED, draw(100, 100).getPixel(50, 50));

        mView.setImageBitmap(second);
        assertEquals(Color.BLUE, draw(100, 100).getPixel(50, 50));

        mView.setImageBitmap(null);
        assertEquals(0, draw(100, 100).getPixel(50, 50));
    }

    private static Paint fill(int color) {
        Paint paint = new Paint();
        paint.setColor(color);
        return paint;
    }

    private Bitmap draw(int width, int height) {
        mView.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        mView.layout(0, 0, width, height);
        Bitmap drawn = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        mView.draw(new Canvas(drawn));
        return drawn;
    }
}
