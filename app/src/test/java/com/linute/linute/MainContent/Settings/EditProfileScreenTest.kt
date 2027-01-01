package com.linute.linute.MainContent.Settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.API.FakeServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone

/** The list of Edit Profile. Each of its pages has a test of its own. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = EDIT_PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditProfileScreenTest {

    @get:Rule
    val server = FakeServer()

    @get:Rule
    val screen = EditProfileRobot()

    private val realZone = TimeZone.getDefault()

    @Before
    fun signIn() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        FakeServer.preferences().edit().putString("firstName", "Jo").putString("lastName", "Doe").putString("status", "Hi\nthere")
            .putString("dob", "1999-05-17T00:00:00.000Z").putInt("sex", 2).commit()
    }

    @After
    fun liveHereAgain() = TimeZone.setDefault(realZone)

    @Test
    fun showsWhatIsSaved() {
        screen.open()
        assertEquals("Edit Profile", screen.title())
        assertEquals(
            """
            Public Info
            [Name, Jo Doe] 254-454
            [Bio, Hi
            there] 457-703
            [Photo, Change your profile picture] 706-906
            Private Info
            [Birthday, May 17, 1999] 1009-1209
            [Sex, Female] 1212-1412
            """.trimIndent(),
            screen.rows().joinToString("\n"),
        )
    }

    @Test
    fun asksForWhatIsMissing() {
        FakeServer.preferences().edit().remove("firstName").remove("lastName").remove("status").remove("dob").remove("sex").commit()
        screen.open()
        assertEquals(listOf("   ", "Tell us about yourself", "Change your profile picture", "Tell us your birthday", "Not Specified"), NAMES.map { screen.note(it) })
    }

    @Test
    fun eachRowOpensItsPage() {
        screen.open()
        for (name in NAMES) {
            screen.tap(screen.row(name))
            assertEquals(name, screen.title())
            screen.back()
            assertEquals("Edit Profile", screen.title())
        }
        server.assertNothingMore()
    }

    @Test
    fun theArrowLeaves() {
        screen.open()
        assertFalse(screen.activity.isFinishing)
        screen.tap(screen.arrow())
        assertTrue(screen.activity.isFinishing)
    }

    @Test
    fun growsWithTheFont() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open()
        assertEquals(
            """
            Public Info
            [Name, Jo Doe] 298-586
            [Bio, Hi
            there] 589-962
            [Photo, Change your profile picture] 965-1253
            Private Info
            [Birthday, May 17, 1999] 1400-1688
            [Sex, Female] 1691-1979
            """.trimIndent(),
            screen.rows().joinToString("\n"),
        )
    }

    @Test
    @Config(qualifiers = SMALL_EDIT_PHONE)
    fun fitsASmallPhone() {
        screen.open()
        assertEquals(
            """
            Public Info
            [Name, Jo Doe] 139-249
            [Bio, Hi
            there] 251-385
            [Photo, Change your profile picture] 387-497
            Private Info
            [Birthday, May 17, 1999] 554-664
            [Sex, Female] 666-776
            """.trimIndent(),
            screen.rows().joinToString("\n"),
        )
    }

    @Test
    @Config(qualifiers = SMALL_EDIT_PHONE)
    fun staysAtItsPlace() {
        RuntimeEnvironment.setFontScale(2f)
        screen.open()
        screen.scrollToTheEnd()
        val rows = screen.rows()
        screen.tap(screen.row("Sex"))
        assertEquals("Sex", screen.title())
        screen.back()
        assertEquals(rows, screen.rows())
        screen.makeAgain()
        assertEquals(rows, screen.rows())
        screen.tap(screen.row("Birthday"))
        screen.makeAgain()
        screen.back()
        assertEquals(rows, screen.rows())
    }

    @Test
    fun looksTheSameInDarkMode() {
        screen.open()
        val light = screen.draw()
        screen.close()
        RuntimeEnvironment.setQualifiers(EDIT_PHONE.replace("port", "port-night"))
        screen.open()
        assertTrue(light.sameAs(screen.draw()))
    }
}

private val NAMES = listOf("Name", "Bio", "Photo", "Birthday", "Sex")
