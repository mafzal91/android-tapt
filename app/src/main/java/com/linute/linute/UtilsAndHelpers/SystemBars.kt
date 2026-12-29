package com.linute.linute.UtilsAndHelpers

import android.app.Activity
import android.app.Application
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.annotation.RequiresApi

/**
 * Keeps every screen between the system bars. Android 16 always draws an app behind them, and these
 * layouts expect to start below the status bar and end above the navigation bar and the keyboard.
 * So the screen's content is padded by the bars, and the bars get the colors they had before.
 *
 * Android 16 is what needs this, but it is on from Android 11, so older phones run the same code.
 * Before Android 11 the system still does it all.
 */
@RequiresApi(Build.VERSION_CODES.R)
@Suppress("DEPRECATION")
class SystemBars : Application.ActivityLifecycleCallbacks {

    // After onCreate, since setContentView replaces the content view
    override fun onActivityPostCreated(activity: Activity, savedInstanceState: Bundle?) {
        val theme = activity.obtainStyledAttributes(
            intArrayOf(android.R.attr.statusBarColor, android.R.attr.windowIsTranslucent),
        )
        val statusBarColor = theme.getColor(0, Color.BLACK)
        val translucent = theme.getBoolean(1, false)
        theme.recycle()
        // Shows the app underneath, bars included
        if (translucent) return

        val window = activity.window
        window.setDecorFitsSystemWindows(false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS

        val content = activity.findViewById<View>(android.R.id.content)
        val bars = BarsDrawable()
        content.background = bars
        content.setOnApplyWindowInsetsListener { view, insets ->
            // The system's own measure of what to keep clear. It leaves the status bar out on a
            // fullscreen screen, and has the keyboard only where the screen resizes for it.
            val left = insets.systemWindowInsetLeft
            val top = insets.systemWindowInsetTop
            val right = insets.systemWindowInsetRight
            val bottom = insets.systemWindowInsetBottom
            view.setPadding(left, top, right, bottom)

            val statusBarShown = insets.isVisible(WindowInsets.Type.statusBars()) &&
                (window.attributes.flags and WindowManager.LayoutParams.FLAG_FULLSCREEN) == 0
            // Black behind the buttons or the gesture handle, but not behind the keyboard
            val navigationBar = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            bars.set(
                Rect(left, top, right, minOf(bottom, navigationBar)),
                if (statusBarShown) statusBarColor else Color.BLACK,
            )

            insets.inset(left, top, right, bottom).consumeSystemWindowInsets()
        }
        content.requestApplyInsets()
    }

    /** Fills the space left for the bars: the top in the status bar's color, the rest black. */
    private class BarsDrawable : Drawable() {
        private val paint = Paint()
        private var bars = Rect()
        private var topColor = 0

        fun set(bars: Rect, topColor: Int) {
            this.bars = bars
            this.topColor = topColor
            invalidateSelf()
        }

        override fun draw(canvas: Canvas) {
            val bounds = bounds
            paint.color = Color.BLACK
            canvas.fill(bounds.left, bounds.top, bounds.left + bars.left, bounds.bottom)
            canvas.fill(bounds.right - bars.right, bounds.top, bounds.right, bounds.bottom)
            canvas.fill(bounds.left, bounds.bottom - bars.bottom, bounds.right, bounds.bottom)
            paint.color = topColor
            canvas.fill(bounds.left, bounds.top, bounds.right, bounds.top + bars.top)
        }

        private fun Canvas.fill(left: Int, top: Int, right: Int, bottom: Int) =
            drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), paint)

        override fun setAlpha(alpha: Int) {}

        override fun setColorFilter(colorFilter: ColorFilter?) {}

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

    override fun onActivityStarted(activity: Activity) {}

    override fun onActivityResumed(activity: Activity) {}

    override fun onActivityPaused(activity: Activity) {}

    override fun onActivityStopped(activity: Activity) {}

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    override fun onActivityDestroyed(activity: Activity) {}
}
