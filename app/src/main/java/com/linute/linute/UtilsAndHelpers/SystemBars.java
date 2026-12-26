package com.linute.linute.UtilsAndHelpers;

import android.app.Activity;
import android.app.Application;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

/**
 * Keeps every screen between the system bars. Android 16 always draws an app behind them, and these
 * layouts expect to start below the status bar and end above the navigation bar and the keyboard.
 * So the screen's content is padded by the bars, and the bars get the colors they had before.
 * <p>
 * Android 16 is what needs this, but it is on from Android 11, so older phones run the same code.
 * Before Android 11 the system still does it all.
 */
@RequiresApi(Build.VERSION_CODES.R)
public class SystemBars implements Application.ActivityLifecycleCallbacks {

    // After onCreate, since setContentView replaces the content view
    @Override
    public void onActivityPostCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
        TypedArray theme = activity.obtainStyledAttributes(
                new int[]{android.R.attr.statusBarColor, android.R.attr.windowIsTranslucent});
        int statusBarColor = theme.getColor(0, Color.BLACK);
        boolean translucent = theme.getBoolean(1, false);
        theme.recycle();
        // Shows the app underneath, bars included
        if (translucent) return;

        Window window = activity.getWindow();
        window.setDecorFitsSystemWindows(false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        window.getAttributes().layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;

        View content = activity.findViewById(android.R.id.content);
        BarsDrawable bars = new BarsDrawable();
        content.setBackground(bars);
        content.setOnApplyWindowInsetsListener((view, insets) -> {
            // The system's own measure of what to keep clear. It leaves the status bar out on a
            // fullscreen screen, and has the keyboard only where the screen resizes for it.
            int left = insets.getSystemWindowInsetLeft();
            int top = insets.getSystemWindowInsetTop();
            int right = insets.getSystemWindowInsetRight();
            int bottom = insets.getSystemWindowInsetBottom();
            view.setPadding(left, top, right, bottom);

            boolean statusBarShown = insets.isVisible(WindowInsets.Type.statusBars())
                    && (window.getAttributes().flags & WindowManager.LayoutParams.FLAG_FULLSCREEN) == 0;
            // Black behind the buttons or the gesture handle, but not behind the keyboard
            int navigationBar = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
            bars.set(new Rect(left, top, right, Math.min(bottom, navigationBar)),
                    statusBarShown ? statusBarColor : Color.BLACK);

            return insets.inset(left, top, right, bottom).consumeSystemWindowInsets();
        });
        content.requestApplyInsets();
    }

    /** Fills the space left for the bars: the top in the status bar's color, the rest black. */
    private static class BarsDrawable extends Drawable {
        private final Paint mPaint = new Paint();
        private Rect mBars = new Rect();
        private int mTopColor;

        void set(Rect bars, int topColor) {
            mBars = bars;
            mTopColor = topColor;
            invalidateSelf();
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect bounds = getBounds();
            mPaint.setColor(Color.BLACK);
            canvas.drawRect(bounds.left, bounds.top, bounds.left + mBars.left, bounds.bottom, mPaint);
            canvas.drawRect(bounds.right - mBars.right, bounds.top, bounds.right, bounds.bottom, mPaint);
            canvas.drawRect(bounds.left, bounds.bottom - mBars.bottom, bounds.right, bounds.bottom, mPaint);
            mPaint.setColor(mTopColor);
            canvas.drawRect(bounds.left, bounds.top, bounds.right, bounds.top + mBars.top, mPaint);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
    }
}
