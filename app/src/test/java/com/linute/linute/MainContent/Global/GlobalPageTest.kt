package com.linute.linute.MainContent.Global

import android.graphics.Color
import android.graphics.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.Utils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** How Global looks. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-440dpi")
class GlobalPageTest : GlobalTest() {

    private val dark = "FF0B1E30"

    /** Above the words and beside the view count. */
    private fun pictureOf(card: Rect) = robot.color(card.centerX(), card.top + dp(8))

    private fun assertNear(expected: Int, actual: Int) = assertTrue("$actual instead of $expected", abs(expected - actual) <= 2)

    private fun assertTilesAt(hottest: Int, friends: Int) {
        for ((word, x, color) in listOf(Triple("Hottest", hottest, "FFE35093"), Triple("Friends", friends, "FF62CBE2"))) {
            val middle = place(word).centerY()
            assertNear(x, place(word).centerX())
            // 80dp high, 4dp from everything else
            assertEquals(color, robot.color(x, bar().bottom + dp(6)))
            assertEquals(color, robot.color(x, bar().bottom + dp(82)))
            assertFalse(color == robot.color(x, bar().bottom + dp(90)))
            assertNear(bar().bottom + dp(44), middle)
        }
    }

    @Test
    fun theTilesShareTheFirstLine() {
        open()
        val width = robot.screen().width()
        assertTilesAt(hottest = width / 4, friends = width * 3 / 4)
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-w393dp-h851dp-port-440dpi")
    fun inArabicTheyChangeSides() {
        trends += trend("School")
        openWithoutTheMenu()
        val width = robot.screen().width()
        assertTilesAt(hottest = width * 3 / 4, friends = width / 4)
        assertNear(robot.screen().right - dp(4 + 16), place("School").right)
    }

    @Test
    fun theCardsShowTheirPictures() {
        pictures.colors["a.jpg"] = Color.RED
        pictures.colors["b.jpg"] = Color.GREEN
        trends += trend("With", image = "a.jpg")
        trends += trend("Without")
        trends += trend("Lost", image = "lost.jpg")
        articles += article("Report", image = "https://example.com/b.jpg")
        articles += article("Plain")
        open()
        robot.waitFor { pictureOf(card("With")) == "FFFF0000" }
        assertEquals(dark, pictureOf(card("Without")))
        assertEquals(dark, pictureOf(card("Lost")))
        assertEquals("FF00FF00", pictureOf(card("Report")))
        assertTrue(Utils.getTrendsImageURL("a.jpg") in pictures.asked)
        assertTrue("https://example.com/b.jpg" in pictures.asked)
        drag(-dp(300))
        assertEquals("FFD3D6DB", pictureOf(card("Plain")))
    }

    @Test
    fun aCardHasRoomForTwoLinesOfEachAndOneForASource() {
        val long = "a lot of words that go on and on ".repeat(6).trim()
        trends += trend("Short", "one line")
        trends += trend("The $long", long)
        articles += article("News $long", "From $long", views = 1234567)
        open()
        val title = place("Short").height()
        val line = place("one line").height()
        assertEquals(dp(4 + 16), place("Short").left)
        assertEquals(place("one line").top, place("Short").bottom)

        assertTrue(place("The $long").height() > title * 3 / 2)
        assertTrue(place(long).height() > line * 3 / 2)
        assertEquals(dp(128 + 8), card(long).top - card("one line").top)

        drag(-dp(300))
        assertEquals(line, place("From $long").height())
        // The number is at the top, after the book
        assertNear(card("From $long").top + dp(8 + 2), place("1234567").top)
        assertNear(card("From $long").left + dp(8 + 8 + 16 + 6), place("1234567").left)
    }

    /** TalkBack reads a card in one go, and a double tap opens it. */
    @Test
    fun aCardIsReadAsAWhole() {
        trends += trend("School", "the first week")
        articles += article("Exams", "Example News", views = 7)
        open()
        val stops = with(robot) { nodes().filter { SemanticsActions.OnClick in it.config }.map { it.text() } }
        assertTrue("$stops", stops.containsAll(listOf("Hottest", "Friends", "School, the first week", "Exams, Example News, 7")))
    }

    /** Only the words grow. */
    @Test
    fun withLargeTextTheCardsKeepTheirSize() {
        RuntimeEnvironment.setFontScale(2f)
        trends += trend("First", "one line")
        trends += trend("Second", "another line")
        open()
        assertTrue(place("one line").height() > dp(28))
        assertEquals(dp(128 + 8), place("another line").bottom - place("one line").bottom)
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp-port-night-hdpi")
    fun itLooksTheSameInTheDarkAndOnASmallPhone() {
        open()
        assertEquals("%08X".format(activity.getColor(R.color.colorPrimary)), robot.color(robot.screen().centerX(), bar().top + dp(4)))
        val width = robot.screen().width()
        assertTilesAt(hottest = width / 4, friends = width * 3 / 4)
    }

    @Test
    fun nothingIsSaidInTheMiddle() {
        codes["trends"] = 0
        codes["articles"] = 0
        open()
        val words = place("Nothing is trending right now")
        assertNear(robot.screen().centerX(), words.centerX())
        assertNear(robot.screen().centerY(), words.centerY())
    }
}
