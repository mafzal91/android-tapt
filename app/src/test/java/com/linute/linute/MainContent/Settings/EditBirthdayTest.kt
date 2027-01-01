package com.linute.linute.MainContent.Settings

import android.widget.DatePicker
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.TimeZone

/**
 * The app sends a birthday as a date. The server keeps it as midnight in UTC and answers with that
 * moment, and the app shows the date that this moment has on the phone.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = EDIT_PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditBirthdayTest : EditPageTest("Birthday") {

    override val sent = """{"dob":"1999-05-20"}"""
    override val answer = """{"dob":"1999-05-20T00:00:00.000Z"}"""
    override val noteAfter = "May 20, 1999"
    override val isTold = false

    /** An old fault, kept for now. */
    override val isKept = false

    override fun change() = choose(1999, 5, 20)

    override fun content() = picker().run { "%d-%02d-%02d".format(year, month + 1, dayOfMonth) }

    private val realZone = TimeZone.getDefault()

    @Before
    fun liveAt0() = liveIn("UTC")

    @After
    fun liveHereAgain() = TimeZone.setDefault(realZone)

    private fun liveIn(zone: String) = TimeZone.setDefault(TimeZone.getTimeZone(zone))

    @Test
    fun startsWithTheSavedBirthday() {
        screen.open()
        assertEquals("May 17, 1999", screen.note("Birthday"))
        screen.tap(screen.row("Birthday"))
        assertEquals("1999-05-17", content())
    }

    @Test
    fun doesNothingWithoutAChange() {
        for (zone in ZONES) {
            liveIn(zone)
            screen.open("Birthday")
            screen.save()
            server.assertNothingMore()
            assertNull(screen.toast())
            assertEquals("Birthday", screen.title())
            screen.close()
        }
    }

    // The time zone

    @Test
    fun isTheSameDayEastOfGreenwich() {
        for (zone in listOf("Europe/Berlin", "Asia/Karachi", "Pacific/Auckland")) assertShows(zone, "May 17, 1999", "1999-05-17")
    }

    /** An old fault, kept for now. */
    @Test
    fun isTheDayBeforeWestOfGreenwich() {
        for (zone in listOf("America/New_York", "America/Los_Angeles", "Pacific/Honolulu")) assertShows(zone, "May 16, 1999", "1999-05-16")
    }

    @Test
    fun canBeTheYearBefore() {
        preferences.edit().putString("dob", "2000-01-01T00:00:00.000Z").commit()
        assertShows("America/New_York", "Dec 31, 1999", "1999-12-31")
    }

    private fun assertShows(zone: String, note: String, date: String) {
        liveIn(zone)
        screen.open()
        assertEquals(zone, note, screen.note("Birthday"))
        screen.tap(screen.row("Birthday"))
        assertEquals(zone, date, content())
        screen.close()
    }

    /** What was chosen is sent, whatever the zone is. */
    @Test
    fun sendsTheChosenDayEverywhere() {
        for (zone in ZONES) {
            liveIn(zone)
            screen.open("Birthday")
            change()
            screen.save()
            assertSent(sent)
            screen.waitFor { screen.title() == "Edit Profile" }
            screen.close()
            signIn()
        }
    }

    /** The same old fault: the day that was just chosen comes back as the day before. */
    @Test
    fun savesTheDayBeforeWestOfGreenwich() {
        liveIn("America/New_York")
        server.answer(200, answer)
        screen.open("Birthday")
        change()
        screen.save()
        screen.waitFor { screen.title() == "Edit Profile" }
        assertEquals("Saved", screen.toast())
        assertEquals("May 19, 1999", screen.note("Birthday"))
        screen.tap(screen.row("Birthday"))
        assertEquals("1999-05-19", content())
    }

    // No birthday yet

    @Test
    fun startsWithTodayWithoutABirthday() {
        for (none in listOf(null, "", "null", "someday")) {
            preferences.edit().putString("dob", none).commit()
            // It is never the same day in these two
            for (zone in listOf("Pacific/Kiritimati", "Pacific/Pago_Pago")) {
                liveIn(zone)
                val before = LocalDate.now()
                screen.open()
                assertEquals(if (none == "someday") null else "Tell us your birthday", screen.note("Birthday"))
                screen.tap(screen.row("Birthday"))
                assertTrue("$none in $zone: ${content()}", content() in listOf("$before", "${LocalDate.now()}"))
                screen.save()
                server.assertNothingMore()
                screen.close()
            }
        }
    }

    /** Nothing stops a day that is still to come. */
    @Test
    fun anyDayCanBeSent() {
        for ((day, text) in listOf(Triple(2050, 1, 2) to "2050-01-02", Triple(1900, 12, 31) to "1900-12-31", Triple(2004, 2, 29) to "2004-02-29")) {
            screen.open("Birthday")
            choose(day.first, day.second, day.third)
            screen.save()
            assertSent("""{"dob":"$text"}""")
            screen.close()
            signIn()
        }
    }

    /** The server reads only these digits. */
    @Test
    @Config(qualifiers = "ar-ldrtl-$EDIT_PHONE")
    fun sendsLatinDigitsFromAPhoneInArabic() {
        screen.open("Birthday")
        change()
        screen.save()
        assertSent(sent)
    }

    // The look

    @Test
    fun whereItIs() {
        screen.open("Birthday")
        assertEquals("picker [199,198][881,781] button [0,2208][1080,2340] wheel [518,921][562,965]", look())
    }

    @Test
    fun growsWithTheFont() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open("Birthday")
        assertEquals("picker [199,198][881,781] button [0,2189][1080,2340] wheel [518,921][562,965]", look())
    }

    @Test
    @Config(qualifiers = SMALL_EDIT_PHONE)
    fun theLargestFontOnASmallPhone() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open("Birthday")
        assertEquals("picker [54,108][426,426] button [0,637][480,720] wheel [228,503][252,527]", look())
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-$EDIT_PHONE")
    fun isTurnedAroundFromRightToLeft() {
        screen.open("Birthday")
        assertEquals("picker [199,198][881,781] button [0,2208][1080,2340] wheel [518,921][562,965]", look())
    }

    private fun look(): String {
        val picker = with(screen) { picker().place() }.toShortString()
        val button = screen.buttonPlace().toShortString()
        server.lateAnswer(0, "")
        change()
        screen.save()
        return "picker $picker button $button wheel ${screen.progressPlace()!!.toShortString()}"
    }

    private fun picker() = screen.views().first { it is DatePicker && it.isShown } as DatePicker

    private fun choose(year: Int, month: Int, day: Int) {
        picker().updateDate(year, month - 1, day)
        screen.settle()
    }
}

private val ZONES = listOf("UTC", "America/New_York", "Pacific/Honolulu", "Asia/Karachi", "Pacific/Auckland")
