package com.linute.linute.MainContent.Settings

import android.graphics.Rect
import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = EDIT_PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditBioTest : EditPageTest("Bio") {

    override val sent = """{"status":"Hi there\n"}"""
    override val answer = """{"status":"Hi there"}"""
    override val noteAfter = "Hi there"
    override val isTold = true

    /** Line breaks and spaces are sent as they are. */
    override fun change() = screen.type(BIO, " there\n")

    override fun content() = screen.text(BIO)

    @Test
    fun theFieldIsInUse() {
        screen.open("Bio")
        assertEquals("Hi", content())
        assertTrue(screen.inUse(BIO))
        assertEquals(2, screen.cursor(BIO))
        assertFalse(screen.keyboard())
        screen.tap(screen.fieldPlace(BIO))
        assertTrue(screen.keyboard())
        screen.back()
        assertFalse(screen.keyboard())
    }

    @Test
    fun theFieldIsInUseEachTime() {
        screen.open("Bio")
        screen.back()
        screen.tap(screen.row("Bio"))
        assertTrue(screen.inUse(BIO))
    }

    @Test
    fun theKeyboard() {
        screen.open("Bio")
        screen.tap(screen.fieldPlace(BIO))
        assertEquals("24001 42000000", screen.keyboardKind(BIO))
    }

    /** Unlike the name, which says "Saved". */
    @Test
    fun doesNothingWithoutAChange() {
        screen.open("Bio")
        screen.save()
        assertNull(screen.toast())
        assertEquals("Bio", screen.title())
        server.assertNothingMore()
    }

    @Test
    fun canBeTakenAway() {
        server.answer(200, """{"status":""}""")
        screen.open("Bio")
        screen.clear(BIO)
        screen.save()
        assertSent("""{"status":""}""")
        screen.waitFor { screen.title() == "Edit Profile" }
        assertEquals(BIO, screen.note("Bio"))
    }

    /** The words say less than 200 and less than 5, but 200 and 5 are fine. */
    @Test
    fun hasAtMost200Letters() {
        screen.open("Bio")
        screen.clear(BIO)
        screen.type(BIO, "abcd ".repeat(40) + "e")
        assertNull("only after a tap on the button", screen.error(BIO))
        screen.save()
        assertEquals(TOO_LONG, screen.error(BIO))
        server.assertNothingMore()

        screen.clear(BIO)
        assertNull(screen.error(BIO))
        screen.type(BIO, "abcd ".repeat(40))
        screen.save()
        assertSent("""{"status":"${"abcd ".repeat(40)}"}""")
    }

    @Test
    fun hasAtMost5Lines() {
        screen.open("Bio")
        screen.clear(BIO)
        screen.type(BIO, "a\nb\nc\nd\ne\nf")
        screen.save()
        assertEquals(TOO_LONG, screen.error(BIO))
        server.assertNothingMore()

        screen.clear(BIO)
        screen.type(BIO, "a\nb\nc\nd\ne")
        screen.save()
        assertSent("""{"status":"a\nb\nc\nd\ne"}""")
    }

    /** Lines are counted as they are on the screen, so it depends on the phone and its font. */
    @Test
    @Config(qualifiers = SMALL_EDIT_PHONE)
    fun aLongLineCountsForSeveral() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open("Bio")
        screen.clear(BIO)
        screen.type(BIO, "abcd ".repeat(25))
        screen.save()
        assertEquals(TOO_LONG, screen.error(BIO))
        server.assertNothingMore()
    }

    /** That is how a real keyboard sends it. One on the screen writes a line break. */
    @Test
    fun theEnterKeyClosesTheKeyboard() {
        screen.open("Bio")
        screen.tap(screen.fieldPlace(BIO))
        assertTrue(screen.keyboard())
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            screen.activity.dispatchKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_ENTER))
        }
        screen.settle()
        assertEquals("Hi", content())
        assertFalse(screen.keyboard())
        assertEquals("Bio", screen.title())
    }

    @Test
    fun cantBeEditedWhileItSaves() {
        val late = server.lateAnswer(0, "")
        screen.open("Bio")
        change()
        screen.save()
        assertFalse(screen.inUse(BIO))
        screen.tap(screen.fieldPlace(BIO))
        assertFalse(screen.inUse(BIO))
        late.countDown()
        screen.waitFor { screen.hasButton() }
        screen.clear(BIO)
        screen.type(BIO, "!")
        assertEquals("!", content())
    }

    // The look

    @Test
    fun whereItIs() {
        screen.open("Bio")
        assertEquals("label [55,203][370,228] field [55,228][1025,411] number [936,452][1023,479] button [0,2208][1080,2340]", look())
        screen.clear(BIO)
        screen.type(BIO, "a\nb\nc\nd\ne\nf")
        screen.save()
        assertEquals("label [55,203][370,228] field [55,228][1025,411] number [918,452][1023,479] button [0,2208][1080,2340]", look())
        assertEquals("[368,349][1067,547]", screen.bubble()!!.toShortString())
    }

    /** Words, line and number turn red, and the number grows. */
    @Test
    fun turnsRedWhenItIsTooLong() {
        screen.open("Bio")
        screen.type(BIO, "abcd ".repeat(40))
        assertEquals("label [55,203][370,228] field [55,228][1025,411] number [859,456][1023,491] button [0,2208][1080,2340]", look())
        assertEquals("FB284C", screen.color(500, screen.fieldPlace(BIO).bottom - 20))
    }

    @Test
    fun growsWithTheFont() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open("Bio")
        assertEquals("label [56,208][680,259] field [55,259][1025,564] number [831,627][1000,680] button [0,2189][1080,2340]", look())
    }

    @Test
    @Config(qualifiers = SMALL_EDIT_PHONE)
    fun theLargestFontOnASmallPhone() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open("Bio")
        assertEquals("label [30,113][375,141] field [30,141][450,307] number [344,342][437,371] button [0,637][480,720]", look())
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-$EDIT_PHONE")
    fun isTurnedAroundFromRightToLeft() {
        screen.open("Bio")
        assertEquals("label [55,203][370,228] field [55,228][1025,411] number [57,452][115,479] button [0,2208][1080,2340]", look())
    }

    /** The label above the field, the field with its line, the number below it, and the button. */
    private fun look(): String {
        val field = screen.fieldPlace(BIO)
        val width = screen.activity.window.decorView.width
        val above = screen.ink(Rect(0, screen.toolbar().bottom, width, field.top))
        val below = screen.ink(Rect(0, field.bottom, width, screen.buttonPlace().top))
        return "label ${above.toShortString()} field ${screen.ink(field).toShortString()} " +
            "number ${below.toShortString()} button ${screen.buttonPlace().toShortString()}"
    }
}

private const val BIO = "Tell us about yourself"
private const val TOO_LONG = "Must be less than 5 lines and less than 200 characters"
