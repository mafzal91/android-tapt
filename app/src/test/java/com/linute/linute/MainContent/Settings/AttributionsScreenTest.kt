package com.linute.linute.MainContent.Settings

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.round
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** How the Attributions screen looks and what it does. AttributionsTest has its text. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AttributionsScreenTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<AttributionsActivity>
    private lateinit var activity: AttributionsActivity

    @After
    fun close() = scenario.close()

    // What it does

    @Test
    fun theArrowGoesBack() {
        open()
        assertFalse(activity.isFinishing)
        tapArrow("Navigate up")
        assertTrue(activity.isFinishing)
    }

    @Test
    fun theBackButtonOfThePhoneGoesBack() {
        open()
        activity.onBackPressedDispatcher.onBackPressed()
        assertTrue(activity.isFinishing)
    }

    @Test
    fun scrollsToTheEnd() {
        open()
        assertEquals(154, text().top)
        scrollToTheEnd()
        assertEquals(activity.window.decorView.height, text().bottom)
    }

    /** Tab reaches the arrow first and then the text. */
    @Test
    fun scrollsWithAKeyboard() {
        open()
        press(Key.Tab)
        press(Key.Tab)
        press(Key.PageDown)
        val down = text().top
        assertTrue("$down", down < 154 - 1000)
        press(Key.PageUp)
        assertEquals(154, text().top)
    }

    @Test
    fun showsNoFrameWhenAKeyboardReachesTheText() {
        open()
        press(Key.Tab)
        press(Key.Tab)
        rule.onNodeWithText("Tapt uses", substring = true).assertIsFocused()
        passTime(3000)
        val focused = draw()
        scenario.close()
        open()
        passTime(3000)
        assertTrue(draw().sameAs(focused))
    }

    @Test
    fun staysUprightOnAPhone() {
        open()
        val info = activity.packageManager.getActivityInfo(ComponentName(activity, AttributionsActivity::class.java), 0)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, info.screenOrientation)
    }

    @Test
    fun isThereAgainWhenAndroidMakesTheScreenAgain() {
        open()
        scenario.recreate()
        scenario.onActivity { activity = it }
        assertEquals(Rect(0, 0, 154, 154), arrow("Navigate up"))
        assertEquals(198, title().left)
    }

    @Test
    fun keepsItsPlaceWhenAndroidMakesTheScreenAgain() {
        open()
        scrollToTheEnd()
        val end = text().top
        scenario.recreate()
        scenario.onActivity { activity = it }
        rule.waitForIdle()
        assertTrue(end < 154)
        assertEquals(end, text().top)
    }

    // Where things are, in pixels

    @Test
    fun placesOnAPhone() {
        open()
        assertEquals(Rect(0, 0, 154, 154), arrow("Navigate up"))
        assertEquals(Rect(198, 40, 488, 114), title())
        assertEquals(44, text().left)
        assertEquals(1080 - 44, text().right)
        assertEquals(154, barHeight())
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp-port-hdpi")
    fun placesOnASmallPhone() {
        open()
        assertEquals(Rect(0, 0, 84, 84), arrow("Navigate up"))
        assertEquals(108, title().left)
        assertEquals(24, text().left)
        assertEquals(480 - 24, text().right)
        assertEquals(84, barHeight())
        scrollToTheEnd()
        assertEquals(720, text().bottom)
    }

    /** The bar is lower, its title smaller, and the text has wide margins. */
    @Test
    @Config(qualifiers = "w851dp-h393dp-land-440dpi")
    fun placesOnItsSide() {
        open()
        assertEquals(Rect(0, 0, 154, 132), arrow("Navigate up"))
        assertEquals(198, title().left)
        assertEquals(53, title().height())
        assertEquals(176, text().left)
        assertEquals(2340 - 176, text().right)
        assertEquals(132, barHeight())
    }

    @Test
    @Config(qualifiers = "sw800dp-w800dp-h1280dp-port-xhdpi")
    fun placesOnATablet() {
        open()
        assertEquals(Rect(16, 0, 128, 128), arrow("Navigate up"))
        assertEquals(160, title().left)
        assertEquals(32, text().left)
        assertEquals(1600 - 32, text().right)
        assertEquals(128, barHeight())
    }

    /** Oddity: the arrow isn't turned around. */
    @Test
    @Config(qualifiers = "ar-ldrtl-w393dp-h851dp-port-440dpi")
    fun placesFromRightToLeft() {
        open()
        assertEquals(Rect(1080 - 154, 0, 1080, 154), arrow("التنقل إلى أعلى"))
        assertEquals(1080 - 198, title().right)
        val drawn = draw()
        assertEquals("the scroll bar is on the left", 0xFFB0B0B0.toInt(), drawn.getPixel(0, 200))
        val firstLine = (20 until 1080).filter { x -> (165 until 205).any { drawn.getPixel(x, it) != Color.WHITE } }
        assertTrue("English text stays on the left, $firstLine", firstLine.first() < 50 && firstLine.last() < 700)
        val middle = 1080 - 77
        assertTrue("the tip is on the left", inkInColumn(drawn, middle - 21) < inkInColumn(drawn, middle - 14))
    }

    /** The text grows, the title doesn't. */
    @Test
    fun placesWithTheLargestFont() {
        open()
        val normal = text().height()
        scenario.close()

        RuntimeEnvironment.setFontScale(2f)
        open()
        assertEquals(Rect(198, 40, 488, 114), title())
        assertEquals(154, barHeight())
        assertTrue(text().height() > 2 * normal)
        scrollToTheEnd()
        assertEquals(2340, text().bottom)
    }

    // Colors

    @Test
    fun colors() {
        open()
        assertColors()
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-night-440dpi")
    fun colorsAreTheSameInDarkMode() {
        open()
        assertColors()
    }

    private fun assertColors() {
        val drawn = draw()
        assertEquals(0xFF173856.toInt(), drawn.getPixel(5, 5))
        assertEquals(Color.WHITE, darkestOrLightest(drawn, title(), light = true))
        assertEquals(Color.WHITE, drawn.getPixel(5, 1000))
        // Black at 54% on white
        val first = Rect(text().left, 154, text().right, 210)
        assertEquals(0xFF757575.toInt(), darkestOrLightest(drawn, first, light = false))
    }

    // The scroll bar

    @Test
    fun theScrollBarShowsAtFirstAndThenFades() {
        open()
        assertEquals(Rect(1069, 154, 1080, 357), scrollBar())
        passTime(1500)
        assertEquals(Rect(1069, 154, 1080, 357), scrollBar())
        passTime(1000)
        assertEquals(null, scrollBar())
    }

    @Test
    fun theScrollBarFollowsTheText() {
        open()
        passTime(3000)
        scrollToTheEnd()
        assertEquals(Rect(1069, 2340 - 203, 1080, 2340), scrollBar())
        passTime(1000)
        assertEquals(null, scrollBar())
    }

    // Helpers for any screen

    private fun open() {
        scenario = ActivityScenario.launch(AttributionsActivity::class.java)
        scenario.onActivity { activity = it }
        rule.waitForIdle()
    }

    /** Draws once afterwards, because a bar that fades is only gone with the next picture. */
    private fun passTime(millis: Long) {
        rule.mainClock.advanceTimeBy(millis)
        draw()
    }

    private fun draw(): Bitmap {
        val view = activity.window.decorView
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    /** The height of the blue bar at the top. */
    private fun barHeight(): Int {
        val drawn = draw()
        return (0 until drawn.height).first { drawn.getPixel(2, it) != 0xFF173856.toInt() }
    }

    private fun inkInColumn(drawn: Bitmap, x: Int) = (0 until 154).count { drawn.getPixel(x, it) != 0xFF173856.toInt() }

    private fun darkestOrLightest(drawn: Bitmap, area: Rect, light: Boolean): Int {
        val pixels = (area.top until area.bottom).flatMap { y -> (area.left until area.right).map { drawn.getPixel(it, y) } }
        return if (light) pixels.maxBy { Color.red(it) } else pixels.minBy { Color.red(it) }
    }

    /** Where the scroll bar is at the right edge, or null when it can't be seen. */
    private fun scrollBar(): Rect? {
        val drawn = draw()
        val gray = 0xFFB0B0B0.toInt()
        val x = drawn.width - 1
        val rows = (0 until drawn.height).filter { drawn.getPixel(x, it) == gray }
        if (rows.isEmpty()) return null
        val left = (x downTo 0).first { drawn.getPixel(it, rows[0]) != gray } + 1
        return Rect(left, rows.first(), x + 1, rows.last() + 1)
    }

    // Helpers for how this screen is made

    private fun SemanticsNodeInteraction.place(): Rect {
        val at = fetchSemanticsNode().let { it.positionInWindow.round() to it.size }
        return Rect(at.first.x, at.first.y, at.first.x + at.second.width, at.first.y + at.second.height)
    }

    private fun arrowNode(label: String) =
        rule.onNode(hasContentDescription(label) and hasClickAction() and expectValue(SemanticsProperties.Role, Role.Button))

    private fun arrow(label: String) = arrowNode(label).place()

    private fun tapArrow(label: String) {
        arrowNode(label).performClick()
    }

    private fun title() = rule.onNodeWithText("Attributions").place()

    /** The whole text, with what is scrolled out of sight. */
    private fun text() = rule.onNodeWithText("Tapt uses the following software.", substring = true).place()

    @OptIn(ExperimentalTestApi::class)
    private fun press(key: Key) {
        rule.onRoot().performKeyInput { pressKey(key) }
        rule.waitForIdle()
    }

    private fun scrollToTheEnd() {
        val area = rule.onNode(hasScrollAction())
        val hidden = area.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].maxValue()
        area.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, hidden) }
        rule.waitForIdle()
    }
}

private const val PHONE = "w393dp-h851dp-port-440dpi"
