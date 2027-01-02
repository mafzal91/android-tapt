package com.linute.linute.MainContent

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.unit.round
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Shows the main screen, and draws, taps and swipes whatever is on it. */
open class ScreenRobot(private val isDone: () -> Boolean) : ExternalResource() {

    lateinit var controller: ActivityController<MainActivity>
        private set
    lateinit var main: MainActivity
        private set

    private val compose = createEmptyComposeRule()

    override fun apply(base: Statement, description: Description) = compose.apply(super.apply(base, description), description)

    private var isShown = false

    override fun after() {
        close()
        TaptSocket.clear()
    }

    fun close() {
        if (isShown) controller.pause().stop().destroy()
        isShown = false
    }

    fun show(controller: ActivityController<MainActivity>) {
        isShown = true
        this.controller = controller
        main = controller.get()
        answers()
    }

    fun page(): Fragment = main.supportFragmentManager.findFragmentById(R.id.mainActivity_fragment_holder)!!

    fun back() {
        main.onBackPressedDispatcher.onBackPressed()
        settle()
    }

    fun leave() {
        controller.pause()
        settle()
    }

    fun comeBack() {
        controller.resume()
        settle()
    }

    fun toast(): String? = ShadowToast.getTextOfLatestToast()

    /** Until everything that was asked for is there. */
    fun answers() = waitFor { isDone() }

    fun waitFor(what: () -> Boolean) {
        settle()
        val end = System.nanoTime() + 10_000_000_000
        while (!what()) {
            assertTrue("it never happened", System.nanoTime() < end)
            Thread.sleep(5)
            settle()
        }
        settle()
    }

    fun settle() {
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS)
        if (isCompose()) compose.waitForIdle() // without Compose it would wait two seconds
    }

    private fun isCompose() = views(main.window.decorView).any { it is ViewRootForTest }

    // Fingers

    /** On the middle of this place, a moment after the last one or it would be a double tap. */
    fun tap(place: Rect) = swipe(place.centerX(), place.centerY(), place.centerX(), place.centerY())

    /** @param ms how long the finger takes, in steps of one frame */
    fun swipe(fromX: Int, fromY: Int, toX: Int, toY: Int, ms: Int = 160) {
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        val down = SystemClock.uptimeMillis()
        fun touch(action: Int, part: Float) {
            val event = MotionEvent.obtain(
                down, SystemClock.uptimeMillis(), action, fromX + (toX - fromX) * part, fromY + (toY - fromY) * part, 0,
            )
            main.window.decorView.dispatchTouchEvent(event)
            event.recycle()
        }
        touch(MotionEvent.ACTION_DOWN, 0f)
        val steps = ms / 16
        if (fromX != toX || fromY != toY) for (step in 1..steps) {
            ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS)
            touch(MotionEvent.ACTION_MOVE, step / steps.toFloat())
        }
        touch(MotionEvent.ACTION_UP, 1f)
        rest()
    }

    /** Two quick taps, or more. */
    fun taps(place: Rect, times: Int = 2) {
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        repeat(times) {
            press(place, 20)
            ShadowLooper.idleMainLooper(80, TimeUnit.MILLISECONDS)
        }
        rest()
    }

    /** A finger that stays there for so long. */
    fun press(place: Rect, ms: Long) {
        val down = SystemClock.uptimeMillis()
        fun touch(action: Int) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, place.exactCenterX(), place.exactCenterY(), 0)
            main.window.decorView.dispatchTouchEvent(event)
            event.recycle()
        }
        touch(MotionEvent.ACTION_DOWN)
        ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS)
        if (isCompose()) compose.mainClock.advanceTimeBy(ms) // it has a clock of its own
        touch(MotionEvent.ACTION_UP)
        ShadowLooper.idleMainLooper() // a click comes after the finger
    }

    /** What was pushed comes to rest. Pages, lists and the menu only move on while they are drawn. */
    fun rest() = repeat(10) {
        ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS)
        draw()
        if (isCompose()) compose.waitForIdle()
    }

    fun screen() = page().requireView().place()

    fun draw(): Bitmap {
        val view = main.window.decorView
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    fun color(x: Int, y: Int) = "%08X".format(draw().getPixel(x, y))

    /**
     * Which of these icons is drawn in the middle of this place, give or take a pixel.
     *
     * @param size when it is not drawn as large as it is
     */
    fun icon(place: Rect, vararg icons: Pair<String, Int>, size: Int? = null): String? {
        val screen = draw()
        val background = screen.getPixel(place.left, place.top)
        return icons.firstOrNull { (_, id) ->
            val drawable = ContextCompat.getDrawable(main, id)!!
            val icon = Bitmap.createBitmap(size ?: drawable.intrinsicWidth, size ?: drawable.intrinsicHeight, Bitmap.Config.ARGB_8888)
            icon.eraseColor(background)
            drawable.setBounds(0, 0, icon.width, icon.height)
            drawable.draw(Canvas(icon))
            val left = place.centerX() - icon.width / 2
            val top = place.centerY() - icon.height / 2
            (-1..1).any { x -> (-1..1).any { y -> looksLike(screen, icon, left + x, top + y, background) } }
        }?.first
    }

    private fun looksLike(screen: Bitmap, icon: Bitmap, left: Int, top: Int, background: Int): Boolean {
        var different = 0
        var ink = 0
        for (y in 0 until icon.height) for (x in 0 until icon.width) {
            val a = icon.getPixel(x, y)
            val b = screen.getPixel(left + x, top + y)
            if (a != background) ink++
            if (abs(Color.red(a) - Color.red(b)) + abs(Color.green(a) - Color.green(b)) > 60) different++
        }
        return different < ink / 20
    }

    fun views(parent: View = page().requireView()): List<View> =
        listOf(parent) + if (parent is ViewGroup) (0 until parent.childCount).flatMap { views(parent.getChildAt(it)) } else emptyList()

    fun View.place(): Rect {
        val at = IntArray(2).also { getLocationInWindow(it) }
        return Rect(at[0], at[1], at[0] + width, at[1] + height)
    }

    // What is made with Compose

    fun nodes(): List<SemanticsNode> = views().filter { it is ViewRootForTest }
        .flatMap { (it as ViewRootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }

    fun SemanticsNode.place(): Rect {
        val at = positionInWindow.round()
        return Rect(at.x, at.y, at.x + size.width, at.y + size.height)
    }

    fun SemanticsNode.role() = config.getOrNull(SemanticsProperties.Role)

    fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }
}
