package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.Drawable;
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
        // A test can't make the keyboard part of the system's measure, but a caption bar counts the same way
        mContent.dispatchApplyWindowInsets(new WindowInsets.Builder(bars(50, 40))
                .setInsets(WindowInsets.Type.captionBar(), Insets.of(0, 0, 0, 300))
                .build());

        assertEquals(300, mContent.getPaddingBottom());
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

    /** A phone on its side has the camera on the left and the buttons on the right. */
    @Test
    public void sidesAreBlackAndKeptClear() {
        mContent.dispatchApplyWindowInsets(new WindowInsets.Builder(bars(0, 0))
                .setSystemWindowInsets(Insets.of(30, 0, 60, 0))
                .build());

        assertEquals(30, mContent.getPaddingLeft());
        assertEquals(60, mContent.getPaddingRight());
        Bitmap drawn = drawBackground();
        assertEquals(Color.BLACK, drawn.getPixel(29, 200));
        assertEquals(0, drawn.getPixel(30, 200));
        assertEquals(0, drawn.getPixel(drawn.getWidth() - 61, 200));
        assertEquals(Color.BLACK, drawn.getPixel(drawn.getWidth() - 60, 200));
    }

    @Test
    public void statusBarThatIsHiddenIsBlack() {
        mContent.dispatchApplyWindowInsets(new WindowInsets.Builder(bars(50, 100))
                .setVisible(WindowInsets.Type.statusBars(), false)
                .build());

        assertEquals(50, mContent.getPaddingTop());
        assertEquals(Color.BLACK, drawBackground().getPixel(10, 10));
    }

    @Test
    public void theScreenGoesBehindTheBarsAndTheCamera() {
        assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS,
                mActivity.getWindow().getAttributes().layoutInDisplayCutoutMode);
        assertEquals(Color.TRANSPARENT, mActivity.getWindow().getStatusBarColor());
        assertEquals(Color.TRANSPARENT, mActivity.getWindow().getNavigationBarColor());
    }

    /** It shows the app underneath, with its bars. */
    @Test
    public void aSeeThroughScreenIsLeftAlone() {
        for (int theme : new int[]{android.R.style.Theme_Translucent_NoTitleBar, android.R.style.Theme_Black_NoTitleBar}) {
            boolean seeThrough = theme == android.R.style.Theme_Translucent_NoTitleBar;
            Activity activity = Robolectric.buildActivity(Activity.class).get();
            activity.setTheme(theme);
            activity.setContentView(new View(activity));
            View content = activity.findViewById(android.R.id.content);
            Drawable before = content.getBackground();

            new SystemBars().onActivityPostCreated(activity, null);
            content.dispatchApplyWindowInsets(bars(50, 100));

            assertEquals(seeThrough, before == content.getBackground());
            assertEquals(seeThrough ? 0 : 50, content.getPaddingTop());
        }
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
