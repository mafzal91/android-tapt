package com.linute.linute.MainContent.Settings

import android.graphics.Rect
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
class EditNameTest : EditPageTest("Name") {

    override val sent = """{"firstName":"Joan","lastName":"Doe"}"""
    override val answer = """{"firstName":"Joan","lastName":"D."}"""
    override val noteAfter = "Joan D."
    override val isTold = true

    override fun change() = screen.type(FIRST, "an")

    override fun content() = screen.text(FIRST) + "," + screen.text(LAST)

    /** The cursor is at the end, but the keyboard waits for a tap. */
    @Test
    fun theFirstNameIsInUse() {
        screen.open("Name")
        assertEquals("Jo,Doe", content())
        assertTrue(screen.inUse(FIRST))
        assertEquals(2, screen.cursor(FIRST))
        assertFalse(screen.keyboard())
        screen.tap(screen.fieldPlace(FIRST))
        assertTrue(screen.keyboard())
    }

    @Test
    fun aTapWithTalkBackOpensTheKeyboard() {
        screen.open("Name")
        screen.tapWithTalkBack(FIRST)
        assertTrue(screen.keyboard())
        screen.type(FIRST, "!")
        assertEquals("Jo!,Doe", content())
    }

    @Test
    fun theKeyboardOfEachField() {
        screen.open("Name")
        screen.tap(screen.fieldPlace(FIRST))
        assertEquals("2001 2000006", screen.keyboardKind(FIRST))
        assertEquals("2001 2000006", screen.keyboardKind(LAST))
    }

    @Test
    fun saysSavedWithoutAChange() {
        screen.open("Name")
        screen.type(FIRST, " ")
        screen.save()
        assertEquals("Saved", screen.toast())
        assertEquals("Name", screen.title())
        server.assertNothingMore()
    }

    @Test
    fun theSpacesAroundItAreNotSent() {
        screen.open("Name")
        screen.type(LAST, "  Ray ")
        screen.save()
        assertSent("""{"firstName":"Jo","lastName":"Doe  Ray"}""")
    }

    @Test
    fun bothNamesAreNeeded() {
        screen.open("Name")
        screen.clear(LAST)
        screen.type(LAST, " ")
        screen.save()
        assertEquals(NEEDED, screen.error(LAST))
        assertNull(screen.error(FIRST))
        assertTrue(screen.inUse(LAST))

        screen.clear(FIRST)
        screen.save()
        assertEquals(NEEDED, screen.error(FIRST))
        assertEquals(NEEDED, screen.error(LAST))
        assertTrue(screen.inUse(FIRST))
        server.assertNothingMore()

        screen.type(FIRST, "A")
        assertNull(screen.error(FIRST))
        assertEquals(NEEDED, screen.error(LAST))
        screen.type(LAST, "B")
        assertNull(screen.error(LAST))
        screen.save()
        assertSent("""{"firstName":"A","lastName":"B"}""")
    }

    @Test
    fun aNameHasAtMost16Letters() {
        screen.open("Name")
        screen.type(FIRST, "a".repeat(20))
        assertEquals("Jo" + "a".repeat(14), screen.text(FIRST))
        screen.type(FIRST, "b")
        assertEquals("Jo" + "a".repeat(14), screen.text(FIRST))

        screen.clear(FIRST)
        screen.type(FIRST, "a".repeat(15))
        screen.type(FIRST, "\uD83D\uDE00")
        assertEquals("not half an emoji", "a".repeat(15), screen.text(FIRST))
    }

    /** From an older app or another one. Only the fields are cut, until it is saved. */
    @Test
    fun aLongerSavedNameIsCut() {
        preferences.edit().putString("firstName", "a".repeat(20)).commit()
        screen.open("Name")
        assertEquals("a".repeat(16), screen.text(FIRST))
        screen.save()
        assertSent("""{"firstName":"${"a".repeat(16)}","lastName":"Doe"}""")
    }

    @Test
    fun cantBeEditedWhileItSaves() {
        val late = server.lateAnswer(0, "")
        screen.open("Name")
        change()
        screen.save()
        assertFalse(screen.inUse(FIRST))
        screen.tap(screen.fieldPlace(LAST))
        assertFalse(screen.inUse(LAST))
        late.countDown()
        screen.waitFor { screen.hasButton() }
        screen.type(LAST, "!")
        assertEquals("Joan,Doe!", content())
    }

    // The look

    @Test
    fun whereItIs() {
        screen.open("Name")
        assertEquals("first [55,225][529,295] last [551,240][1025,293] button [0,2208][1080,2340]", look())
        screen.clear(FIRST)
        screen.save()
        assertEquals("[120,276][571,428]", screen.bubble()!!.toShortString())
        assertEquals("52B9F4 666666", screen.color(150, 291) + " " + screen.color(650, 291))
    }

    @Test
    fun growsWithTheFont() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open("Name")
        assertEquals("first [55,225][529,339] last [551,252][1025,337] button [0,2189][1080,2340]", look())
    }

    @Test
    @Config(qualifiers = SMALL_EDIT_PHONE)
    fun theLargestFontOnASmallPhone() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open("Name")
        assertEquals("first [30,123][234,186] last [246,138][450,185] button [0,637][480,720]", look())
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-$EDIT_PHONE")
    fun isTurnedAroundFromRightToLeft() {
        screen.open("Name")
        assertEquals("first [551,225][1025,295] last [55,240][529,293] button [0,2208][1080,2340]", look())
    }

    private fun look() = "first ${ink(screen.fieldPlace(FIRST))} last ${ink(screen.fieldPlace(LAST))} button ${screen.buttonPlace().toShortString()}"

    private fun ink(part: Rect) = screen.ink(part).toShortString()
}

private const val FIRST = "First Name"
private const val LAST = "Last Name"
private const val NEEDED = "This field is required"
