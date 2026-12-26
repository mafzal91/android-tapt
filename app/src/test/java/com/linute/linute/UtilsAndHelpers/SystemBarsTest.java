package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertEquals;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;

import androidx.core.content.ContextCompat;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.MainContent.Settings.AttributionsActivity;
import com.linute.linute.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** The system bars on Android 11, the first with this code, and Android 16, the first to need it. */
@RunWith(AndroidJUnit4.class)
@Config(sdk = {30, 34, 36})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SystemBarsTest {

    private AttributionsActivity mActivity;
    private View mContent;

    @Before
    public void setUp() {
        mActivity = Robolectric.buildActivity(AttributionsActivity.class).setup().get();
        mContent = mActivity.findViewById(android.R.id.content);
    }

    @Test
    public void contentStaysBetweenTheBars() {
        WindowInsets left = mContent.dispatchApplyWindowInsets(bars(50, 100));

        assertEquals(50, mContent.getPaddingTop());
        assertEquals(100, mContent.getPaddingBottom());
        // Nothing below pads for the bars a second time
        assertEquals(0, left.getSystemWindowInsetTop());
        assertEquals(0, left.getSystemWindowInsetBottom());
    }

    @Test
    public void barsKeepTheirColors() {
        mContent.dispatchApplyWindowInsets(bars(50, 100));

        Bitmap drawn = drawBackground();
        assertEquals(ContextCompat.getColor(mActivity, R.color.colorPrimaryDark), drawn.getPixel(10, 49));
        assertEquals(0, drawn.getPixel(10, 50));
        assertEquals(0, drawn.getPixel(10, drawn.getHeight() - 101));
        assertEquals(Color.BLACK, drawn.getPixel(10, drawn.getHeight() - 100));
    }

    @Test
    public void nothingIsDrawnBehindTheKeyboard() {
        mContent.dispatchApplyWindowInsets(new WindowInsets.Builder(bars(50, 40))
                .setSystemWindowInsets(Insets.of(0, 50, 0, 300))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, 40))
                .build());

        Bitmap drawn = drawBackground();
        assertEquals(Color.BLACK, drawn.getPixel(10, drawn.getHeight() - 40));
        assertEquals(0, drawn.getPixel(10, drawn.getHeight() - 41));
    }

    @Test
    public void cutoutIsBlackOnFullscreen() {
        mActivity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        mContent.dispatchApplyWindowInsets(bars(50, 100));

        assertEquals(Color.BLACK, drawBackground().getPixel(10, 10));
    }

    private static WindowInsets bars(int top, int bottom) {
        return new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, top, 0, 0))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, bottom))
                .setVisible(WindowInsets.Type.statusBars(), true)
                .build();
    }

    private Bitmap drawBackground() {
        Bitmap drawn = Bitmap.createBitmap(mContent.getWidth(), mContent.getHeight(), Bitmap.Config.ARGB_8888);
        mContent.getBackground().setBounds(0, 0, drawn.getWidth(), drawn.getHeight());
        mContent.getBackground().draw(new Canvas(drawn));
        return drawn;
    }
}
