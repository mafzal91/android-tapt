package com.linute.linute.MainContent.Settings

import android.widget.Spinner
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = EDIT_PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditSexTest : EditPageTest("Sex") {

    override val sent = """{"sex":"2"}"""
    override val answer = """{"sex":2}"""
    override val noteAfter = "Female"
    override val isTold = false

    override fun change() = choose(2)

    override fun content() = spinner().selectedItem.toString()

    @Test
    fun theChoices() {
        screen.open("Sex")
        assertEquals("Male", content())
        assertEquals(listOf("Not Specified", "Male", "Female"), spinner().run { (0 until count).map { getItemAtPosition(it) } })
    }

    @Test
    fun startsWithNotSpecified() {
        preferences.edit().remove("sex").commit()
        screen.open()
        assertEquals("Not Specified", screen.note("Sex"))
        screen.tap(screen.row("Sex"))
        assertEquals("Not Specified", content())
    }

    @Test
    fun aTapOpensTheChoices() {
        screen.open("Sex")
        assertNull(screen.bubble())
        screen.tap(with(screen) { spinner().place() })
        assertEquals("[321,242][626,638]", screen.bubble()!!.toShortString())
    }

    @Test
    fun theChoicesAlsoOpenWhileItSaves() {
        server.lateAnswer(0, "")
        screen.open("Sex")
        change()
        screen.save()
        screen.tap(with(screen) { spinner().place() })
        assertNotNull(screen.bubble())
    }

    @Test
    fun canBeTakenAway() {
        server.answer(200, """{"sex":0}""")
        screen.open("Sex")
        choose(0)
        screen.save()
        assertSent("""{"sex":"0"}""")
        screen.waitFor { screen.title() == "Edit Profile" }
        assertEquals("Not Specified", screen.note("Sex"))
    }

    @Test
    fun doesNothingWithoutAChange() {
        screen.open("Sex")
        screen.save()
        assertNull(screen.toast())
        assertEquals("Sex", screen.title())
        server.assertNothingMore()
    }

    // The look

    @Test
    fun whereItIs() {
        screen.open("Sex")
        assertEquals("spinner [321,242][758,308] with [346,259][706,293] button [0,2208][1080,2340] wheel [518,396][562,2340]", look())
    }

    @Test
    fun growsWithTheFont() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open("Sex")
        assertEquals("spinner [222,242][857,345] with [250,266][805,325] button [0,2189][1080,2340] wheel [518,433][562,2340]", look())
    }

    @Test
    @Config(qualifiers = SMALL_EDIT_PHONE)
    fun theLargestFontOnASmallPhone() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open("Sex")
        assertEquals("spinner [67,132][413,189] with [82,145][385,178] button [0,637][480,720] wheel [228,237][252,720]", look())
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-$EDIT_PHONE")
    fun isTurnedAroundFromRightToLeft() {
        screen.open("Sex")
        assertEquals("spinner [321,242][758,308] with [373,259][735,293] button [0,2208][1080,2340] wheel [518,396][562,2340]", look())
    }

    private fun look(): String {
        val place = with(screen) { spinner().place() }
        val spinner = place.toShortString() + " with " + screen.ink(place).toShortString()
        val button = screen.buttonPlace().toShortString()
        server.lateAnswer(0, "")
        change()
        screen.save()
        return "spinner $spinner button $button wheel ${screen.progressPlace()!!.toShortString()}"
    }

    private fun spinner() = screen.views().first { it is Spinner && it.isShown } as Spinner

    private fun choose(at: Int) {
        spinner().setSelection(at)
        screen.settle()
    }
}
