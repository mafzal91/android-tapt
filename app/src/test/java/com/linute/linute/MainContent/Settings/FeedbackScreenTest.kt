package com.linute.linute.MainContent.Settings

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import android.text.InputType
import android.view.MotionEvent
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.view.inspector.WindowInspector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.round
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.API.FakeServer
import com.linute.linute.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.util.concurrent.TimeUnit

/** How the Send Feedback screen looks, what it does and what it sends. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeedbackScreenTest {

    @get:Rule
    val server = FakeServer()

    @get:Rule
    val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<FeedbackActivity>
    private lateinit var activity: FeedbackActivity

    @After
    fun close() = scenario.close()

    // Going back

    @Test
    fun theArrowGoesBack() {
        open()
        assertFalse(activity.isFinishing)
        tap(arrow())
        assertTrue(activity.isFinishing)
        server.assertNothingMore()
    }

    @Test
    fun theBackButtonOfThePhoneGoesBack() {
        open()
        type("Nice")
        activity.onBackPressedDispatcher.onBackPressed()
        assertTrue(activity.isFinishing)
        server.assertNothingMore()
    }

    // Sending

    /** With the spaces around it, as typed. */
    @Test
    fun sendsTheTextAndWhoWroteIt() {
        FakeServer.preferences().edit().putString("firstName", "Jo").putString("lastName", "Doe")
            .putString("email", "jo@tapt.test").commit()
        open()
        type(" Nice app ")
        tap(button())
        server.assertSent(
            "POST", "feedbacks/",
            """{"owner":"me","fullName":"Jo Doe","email":"jo@tapt.test","text":" Nice app "}""",
        )
    }

    @Test
    fun saysThanksAndCloses() {
        open()
        type("Nice")
        tap(button())
        waitFor { activity.isFinishing && toast() != null }
        assertEquals(THANKS, toast())
        assertEquals(1, ShadowToast.shownToastCount())
    }

    @Test
    fun canBeSentAgainWithoutAConnection() = canBeSentAgainAfter(0, "")

    @Test
    fun canBeSentAgainWhenTheServerRefuses() = canBeSentAgainAfter(500, """{"error":"No"}""")

    private fun canBeSentAgainAfter(status: Int, body: String) {
        val answer = server.lateAnswer(status, body) // or it can be there before the field is off
        open()
        type("Nice")
        tap(button())
        assertFalse(fieldWorks())
        answer.countDown()
        waitFor { toast() != null }
        assertEquals(activity.getString(R.string.error_communicating_server), toast())
        assertFalse(activity.isFinishing)
        assertSent("Nice")
        waitFor { buttonWorks() }
        assertTrue(fieldWorks())
        assertEquals("Nice", text())
        assertFalse("the cursor is gone", inUse())

        type("!")
        tap(button())
        assertSent("Nice!")
        waitFor { activity.isFinishing }
        assertEquals(THANKS, toast())
    }

    /** Both reach the button before it is drawn as off. */
    @Test
    fun sendsOnceForTwoQuickTaps() {
        open()
        type("Nice")
        val click = buttonNode.fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        scenario.onActivity {
            click()
            click()
        }
        waitFor { activity.isFinishing }
        assertSent("Nice")
        server.assertNothingMore()
    }

    @Test
    fun closesTheAnswer() {
        open()
        type("Nice")
        tap(button())
        waitFor { activity.isFinishing }
        assertTrue(server.isLastAnswerClosed())
    }

    /** Nothing says that it is busy, but field and button are off, so a second tap sends nothing. */
    @Test
    fun sendsOnceWhileTheAnswerIsSlow() {
        val answer = server.lateAnswer(200, "{}")
        open()
        type("Nice")
        tap(button())
        tap(button())
        assertSent("Nice")
        assertFalse(buttonWorks())
        assertFalse(fieldWorks())
        assertEquals("Nice", text())
        tap(button())
        assertFalse(activity.isFinishing)
        assertNull(toast())

        answer.countDown()
        waitFor { activity.isFinishing }
        server.assertNothingMore()
    }

    @Test
    fun saysThanksAfterLeavingTooEarly() {
        val answer = server.lateAnswer(200, "{}")
        open()
        type("Nice")
        tap(button())
        tap(arrow())
        assertTrue(activity.isFinishing)
        answer.countDown()
        waitFor { toast() != null }
        assertEquals(THANKS, toast())
    }

    @Test
    fun saysThatItFailedAfterLeavingTooEarly() {
        val answer = server.lateAnswer(0, "")
        open()
        type("Nice")
        tap(button())
        scenario.recreate()
        answer.countDown()
        waitFor { toast() != null }
        assertEquals(activity.getString(R.string.error_communicating_server), toast())
    }

    // Nothing written

    /** The words only show once the field is tapped. Before that there is just the red mark. */
    @Test
    fun asksForATextWhenThereIsNone() {
        open()
        assertNull(error())
        tap(button())
        assertEquals(PLEASE, error())
        assertTrue(redMark())
        assertNull(bubble())
        tap(field())
        assertEquals(Rect(448, 439, 1078, 591), bubble())
        server.assertNothingMore()
        assertTrue(buttonWorks())
        assertNull(toast())
    }

    @Test
    fun asksForATextWhenThereAreOnlySpaces() {
        open()
        type("   ")
        tap(button())
        assertEquals(PLEASE, error())
        assertTrue(redMark())
        assertNotNull("the field was in use", bubble())
        server.assertNothingMore()
    }

    @Test
    fun stopsAskingWhenSomethingIsWritten() {
        open()
        tap(button())
        tap(field())
        type("N")
        assertNull(error())
        assertFalse(redMark())
        assertNull(bubble())
    }

    // The keyboard

    @Test
    fun theKeyboardComesWithATapOnTheField() {
        open()
        assertFalse(keyboard())
        tap(field())
        assertTrue(keyboard())
    }

    /** TalkBack and others don't touch the screen, they ask the field to click itself. */
    @Test
    fun theKeyboardComesWithAClickFromTalkBack() {
        open()
        fieldNode.performSemanticsAction(SemanticsActions.OnClick)
        settle()
        assertTrue(inUse())
        assertTrue(keyboard())
        type("Nice")
        assertEquals("Nice", text())
    }

    @Test
    fun theKeyboardGoesWhileItSends() {
        server.lateAnswer(200, "{}").also {
            open()
            tap(field())
            type("Nice")
            tap(button())
            assertFalse(keyboard())
            it.countDown()
        }
    }

    /** Sentences start with a capital letter, and the key at the bottom right makes a new line. */
    @Test
    fun theKindOfKeyboard() {
        open()
        tap(field())
        val info = EditorInfo()
        activity.window.decorView.findFocus()!!.onCreateInputConnection(info)
        val sentences = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        assertEquals(sentences or InputType.TYPE_TEXT_FLAG_MULTI_LINE, info.inputType)
        assertEquals(EditorInfo.IME_FLAG_NO_ENTER_ACTION, info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION)
    }

    @Test
    fun makesRoomForTheKeyboardAndStaysUpright() {
        open()
        val info = activity.packageManager.getActivityInfo(ComponentName(activity, FeedbackActivity::class.java), 0)
        assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE, info.softInputMode)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, info.screenOrientation)
    }

    // When Android makes the screen again, as when the phone is turned or goes dark

    @Test
    fun keepsTheText() {
        open()
        type("Nice app")
        recreate()
        assertEquals("Nice app", text())
        tap(button())
        assertSent("Nice app")
    }

    @Test
    fun keepsAskingForAText() {
        open()
        tap(button())
        recreate()
        assertEquals(PLEASE, error())
        assertTrue(redMark())
    }

    @Test
    fun staysInUseWithTheKeyboardOpen() {
        open()
        type("Nice")
        recreate()
        assertTrue(inUse())
        assertTrue(keyboard())
        type(" app")
        assertEquals("Nice app", text())
    }

    @Test
    fun staysOutOfUse() {
        open()
        recreate()
        assertFalse(inUse())
        assertFalse(keyboard())
    }

    /** Oddity: the new screen doesn't know that the text is on its way, and stays. */
    @Test
    fun staysWhenItIsMadeAgainWhileSending() {
        val answer = server.lateAnswer(200, "{}")
        open()
        type("Nice")
        tap(button())
        recreate()
        assertTrue(buttonWorks())
        answer.countDown()
        waitFor { toast() != null }
        assertEquals(THANKS, toast())
        assertFalse(activity.isFinishing)
        assertEquals("Nice", text())
    }

    // Words

    @Test
    fun words() {
        open()
        assertEquals("Send Feedback", title())
        assertEquals("Tell us what we could do to provide the best experience for you...", hint())
        assertEquals("Send", buttonLabel())
        assertEquals("Navigate up", arrowLabel())
        type("Nice")
        assertEquals("TalkBack still has a name for the field", "Tell us what we could do to provide the best experience for you...", hint())
    }

    // Where things are, in pixels

    @Test
    fun placesOnAPhone() {
        open()
        assertPlaces(
            arrow = Rect(0, 0, 154, 154), field = Rect(44, 198, 1036, 638),
            line = 682..684, button = Rect(0, 685, 1080, 817),
        )
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp-port-hdpi")
    fun placesOnASmallPhone() {
        open()
        assertPlaces(
            arrow = Rect(0, 0, 84, 84), field = Rect(24, 108, 456, 348),
            line = 372..373, button = Rect(0, 374, 480, 446),
        )
    }

    /** The bar is lower, and the field has wide margins. */
    @Test
    @Config(qualifiers = "w851dp-h393dp-land-440dpi")
    fun placesOnItsSide() {
        open()
        assertPlaces(
            arrow = Rect(0, 0, 154, 132), field = Rect(176, 308, 2164, 748),
            line = 924..926, button = Rect(0, 927, 2340, 1059),
        )
    }

    @Test
    @Config(qualifiers = "sw800dp-w800dp-h1280dp-port-xhdpi")
    fun placesOnATablet() {
        open()
        assertPlaces(
            arrow = Rect(16, 0, 128, 128), field = Rect(32, 160, 1568, 480),
            line = 512..513, button = Rect(0, 514, 1600, 610),
        )
    }

    /** English text stays on the left. Oddity: the arrow isn't turned around. */
    @Test
    @Config(qualifiers = "ar-ldrtl-w393dp-h851dp-port-440dpi")
    fun placesFromRightToLeft() {
        open()
        assertPlaces(
            arrow = Rect(926, 0, 1080, 154), field = Rect(44, 198, 1036, 638),
            line = 682..684, button = Rect(0, 685, 1080, 817),
        )
        type("Nice app")
        tap(button())
        assertEquals(48..237, inkOfTheText())
    }

    /** The field keeps its height and the button grows with its text. */
    @Test
    fun placesWithTheLargestFont() {
        RuntimeEnvironment.setFontScale(2f)
        open()
        assertPlaces(
            arrow = Rect(0, 0, 154, 154), field = Rect(44, 198, 1036, 638),
            line = 682..684, button = Rect(0, 685, 1080, 836),
        )
        type("Please give us some")
        tap(button())
        assertEquals(50..797, inkOfTheText())
    }

    @Test
    fun theHintIsNotCutOff() {
        open()
        assertEquals("two lines of 58 pixels", 2, linesWithInk())
    }

    @Test
    fun aLongTextGoesOnBelow() {
        open()
        type("Nice ".repeat(40))
        assertEquals("Nice ".repeat(40), text())
        tap(button())
        assertTrue("${linesWithInk()}", linesWithInk() in 3..6)
    }

    /** The end is in sight while typing, and nothing is drawn outside the field. */
    @Test
    fun aTextHigherThanTheFieldScrolls() {
        open()
        type("Nice\n".repeat(30))
        type("A much longer line")
        tap(button())
        val field = field()
        val drawn = draw()
        fun ink(rows: IntRange) = rows.filter { y -> (600 downTo 200).any { drawn.getPixel(it, y) != Color.WHITE } }
        assertTrue("only the last line goes this far", ink(field.top until field.bottom - 80).isEmpty())
        assertTrue(ink(field.bottom - 80 until field.bottom).isNotEmpty())
        assertTrue(ink(field.bottom + 1 until field.bottom + 40).isEmpty())
    }

    @Test
    fun sendsSeveralLines() {
        open()
        type("Nice")
        type("\n")
        type("app")
        tap(button())
        assertSent("Nice\\napp")
    }

    private fun linesWithInk(): Int {
        val drawn = draw()
        val rows = (field().top until field().bottom).map { y -> (44 until 1036).any { drawn.getPixel(it, y) != Color.WHITE } }
        return rows.indices.count { rows[it] && (it == 0 || !rows[it - 1]) }
    }

    private fun assertPlaces(arrow: Rect, field: Rect, line: IntRange, button: Rect) {
        assertEquals(arrow, arrow())
        assertEquals(field, field())
        assertEquals(button, button())
        val drawn = draw()
        assertEquals(arrow.bottom, (0 until drawn.height).first { drawn.getPixel(2, it) != BLUE })
        assertEquals(line.toList(), (0 until drawn.height).filter { drawn.getPixel(2, it) == LINE })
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
        draw().let {
            assertEquals(BLUE, it.getPixel(5, 5))
            assertEquals(Color.WHITE, it.getPixel(5, 1000))
            assertEquals("hint", 0xFF666666.toInt(), darkest(it, field()))
            assertEquals("button", 0xFFD6D7D7.toInt(), it.getPixel(100, button().centerY()))
            assertEquals("Send", 0xFF1C1C1C.toInt(), darkest(it, button()))
        }
        val answer = server.lateAnswer(200, "{}")
        type("Nice")
        assertEquals("text", 0xFF212121.toInt(), darkest(draw(), field()))
        tap(button())
        draw().let {
            assertEquals("text, sending", 0xFFBDBDBD.toInt(), darkest(it, field()))
            assertEquals("button, sending", 0xFFD6D7D7.toInt(), it.getPixel(100, button().centerY()))
        }
        answer.countDown()
    }

    // Helpers for any screen

    private fun open() {
        scenario = ActivityScenario.launch(FeedbackActivity::class.java)
        scenario.onActivity { activity = it }
        settle()
    }

    private fun recreate() {
        scenario.recreate()
        scenario.onActivity { activity = it }
        settle()
    }

    private fun waitFor(condition: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000
        while (true) {
            settle()
            if (condition()) return
            assertTrue("it never happened", System.nanoTime() < end)
            Thread.sleep(5)
        }
    }

    /** A finger on the middle of this place, a moment after the last one or it would be a double tap. */
    private fun tap(place: Rect) {
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        val x = place.exactCenterX()
        val y = place.exactCenterY()
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
            activity.window.decorView.dispatchTouchEvent(event)
            event.recycle()
        }
        settle()
    }

    /** As a keyboard on the screen does it. */
    private fun type(text: String) {
        if (!inUse()) tap(field())
        activity.window.decorView.findFocus()!!.onCreateInputConnection(EditorInfo()).commitText(text, 1)
        settle()
    }

    private fun assertSent(text: String) =
        server.assertSent("POST", "feedbacks/", """{"owner":"me","fullName":" ","email":"","text":"$text"}""")

    private fun toast(): String? = ShadowToast.getTextOfLatestToast()

    private fun keyboard() = shadowOf(activity.getSystemService(InputMethodManager::class.java)).isSoftInputVisible

    private fun draw(): Bitmap {
        val view = activity.window.decorView
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    private fun darkest(drawn: Bitmap, area: Rect): Int =
        (area.top until area.bottom).flatMap { y -> (area.left until area.right).map { drawn.getPixel(it, y) } }
            .minBy { Color.red(it) }

    /** From where to where the text goes, once the cursor is gone. */
    private fun inkOfTheText(): IntRange {
        val drawn = draw()
        val columns = (0 until drawn.width).filter { x -> (field().top until field().top + 120).any { drawn.getPixel(x, it) != Color.WHITE } }
        return columns.first()..columns.last()
    }

    private fun redMark(): Boolean {
        val drawn = draw()
        return (0 until drawn.width).any { Color.red(drawn.getPixel(it, field().centerY())) > 200 && Color.green(drawn.getPixel(it, field().centerY())) < 50 }
    }

    /** Where the window with the words under the red mark is, or null when there is none. */
    private fun bubble(): Rect? {
        val view = WindowInspector.getGlobalWindowViews().firstOrNull { it !== activity.window.decorView && it.isShown }
        val at = view?.layoutParams as? WindowManager.LayoutParams ?: return null
        return Rect(at.x, at.y, at.x + view.width, at.y + view.height)
    }

    // Helpers for how this screen is made

    private fun settle() {
        ShadowLooper.idleMainLooper()
        rule.waitForIdle()
    }

    private fun SemanticsNodeInteraction.place(): Rect {
        val at = fetchSemanticsNode().let { it.positionInWindow.round() to it.size }
        return Rect(at.first.x, at.first.y, at.first.x + at.second.width, at.first.y + at.second.height)
    }

    private fun SemanticsNodeInteraction.has(matcher: SemanticsMatcher) = matcher.matches(fetchSemanticsNode())

    private fun <T> SemanticsNodeInteraction.read(key: SemanticsPropertyKey<T>): T? = fetchSemanticsNode().config.getOrNull(key)

    private val arrowNode get() = rule.onNode(isButton() and hasText("Send").not())
    private val fieldNode get() = rule.onNode(hasSetTextAction() or expectValue(SemanticsProperties.IsEditable, false))
    private val buttonNode get() = rule.onNode(isButton() and hasText("Send"))

    private fun isButton() = expectValue(SemanticsProperties.Role, Role.Button)

    private fun arrow() = arrowNode.place()

    private fun arrowLabel() = arrowNode.read(SemanticsProperties.ContentDescription)?.single()

    private fun title() = rule.onNodeWithText("Send Feedback").read(SemanticsProperties.Text)?.single()?.text

    private fun field() = fieldNode.place()

    private fun text() = fieldNode.read(SemanticsProperties.EditableText)?.text

    private fun hint() = fieldNode.read(SemanticsProperties.Text)?.single()?.text

    private fun error(): String? = fieldNode.read(SemanticsProperties.Error)

    private fun inUse() = fieldNode.has(isFocused())

    private fun fieldWorks() = fieldNode.has(isEnabled())

    private fun button() = buttonNode.place()

    private fun buttonLabel() = buttonNode.read(SemanticsProperties.Text)?.single()?.text

    private fun buttonWorks() = buttonNode.has(isEnabled())
}

private const val PHONE = "w393dp-h851dp-port-440dpi"
private const val THANKS = "Thank you for the feedback. TaptHQ will take a look at it soon"
private const val PLEASE = "Please give us some feedback"
private const val BLUE = 0xFF173856.toInt()
private const val LINE = 0xFFD3D6DB.toInt()
