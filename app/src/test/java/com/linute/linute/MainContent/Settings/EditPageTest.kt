package com.linute.linute.MainContent.Settings

import android.app.Activity
import com.linute.linute.API.FakeServer
import com.linute.linute.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowToast

/** What saving does, which is the same on every page of Edit Profile. */
abstract class EditPageTest(private val page: String) {

    @get:Rule
    val server = FakeServer()

    @get:Rule
    val screen = EditProfileRobot()

    protected val preferences = FakeServer.preferences()

    /** What goes to the server after [change]. */
    protected abstract val sent: String

    /** What the server answers then. It can be something else than what was sent, and that is what is kept. */
    protected abstract val answer: String

    /** What the list shows then. */
    protected abstract val noteAfter: String

    /** Whether the screens before are told to load the profile again. */
    protected abstract val isTold: Boolean

    /** Something else than what [signIn] saves. */
    protected abstract fun change()

    /** What is on the page, to see whether it is still there. */
    protected abstract fun content(): String

    @Before
    fun signIn() {
        preferences.edit().putString("firstName", "Jo").putString("lastName", "Doe").putString("status", "Hi")
            .putString("dob", "1999-05-17T00:00:00.000Z").putInt("sex", 1).commit()
    }

    /** This went to the server, and the answer is there. */
    protected fun assertSent(info: String) {
        server.assertSent("PUT", "users/me/", info)
        screen.waitFor { screen.progressPlace() == null }
    }

    @Test
    fun savesWhatTheServerAnswers() {
        server.answer(200, answer)
        screen.open(page)
        val before = preferences.all
        change()
        screen.save()
        assertSent(sent)
        screen.waitFor { screen.title() == "Edit Profile" }
        assertEquals("Saved", screen.toast())
        assertEquals(1, ShadowToast.shownToastCount())
        assertEquals(noteAfter, screen.note(page))
        assertFalse(before == preferences.all)
        assertEquals(if (isTold) Activity.RESULT_OK else Activity.RESULT_CANCELED, screen.result())
        assertFalse(screen.activity.isFinishing)
        server.assertNothingMore()
    }

    /** Android has saved the state of the page by then, and nothing on it may change. */
    @Test
    fun anAnswerInTheBackgroundClosesThePageLater() {
        val arrives = server.lateAnswer(200, answer)
        screen.open(page)
        change()
        screen.save()
        screen.leave()
        arrives.countDown()
        screen.waitFor { screen.toast() == "Saved" }
        screen.comeBack()
        assertEquals("Edit Profile", screen.title())
        assertEquals(noteAfter, screen.note(page))
        assertEquals(if (isTold) Activity.RESULT_OK else Activity.RESULT_CANCELED, screen.result())
        // Only this page, and only once
        screen.leave()
        screen.comeBack()
        assertEquals("Edit Profile", screen.title())
        assertFalse(screen.activity.isFinishing)
    }

    @Test
    fun withoutAConnection() = staysAndCanBeSavedAgain(0, "", R.string.bad_connection_text)

    @Test
    fun whenTheServerRefuses() = staysAndCanBeSavedAgain(500, """{"error":"No"}""", R.string.error_communicating_server)

    @Test
    fun whenTheAnswerIsNoProfile() = staysAndCanBeSavedAgain(200, "Hello", R.string.error_communicating_server)

    private fun staysAndCanBeSavedAgain(status: Int, body: String, words: Int) {
        server.answer(status, body)
        screen.open(page)
        change()
        val content = content()
        val before = preferences.all
        screen.save()
        screen.waitFor { screen.toast() != null }
        assertEquals(screen.activity.getString(words), screen.toast())
        screen.waitFor { screen.hasButton() }
        assertNull(screen.progressPlace())
        assertEquals(page, screen.title())
        assertEquals(content, content())
        assertEquals(before, preferences.all)
        assertEquals(Activity.RESULT_CANCELED, screen.result())
        assertSent(sent)

        server.answer(200, answer)
        screen.save()
        assertSent(sent)
        screen.waitFor { screen.title() == "Edit Profile" }
        assertEquals("Saved", screen.toast())
    }

    /** The button makes room for the wheel, so it can't be tapped twice. */
    @Test
    fun turnsAWheelWhileItSaves() {
        val late = server.lateAnswer(200, answer)
        screen.open(page)
        change()
        assertNull(screen.progressPlace())
        val button = screen.buttonPlace()
        screen.save()
        assertFalse(screen.hasButton())
        assertNotNull(screen.progressPlace())
        screen.tap(button)
        assertEquals(page, screen.title())
        assertNull(screen.toast())
        late.countDown()
        screen.waitFor { screen.title() == "Edit Profile" }
        assertSent(sent)
        server.assertNothingMore()
    }

    /** It is saved, but nothing says so, and the screens before don't hear of it. */
    @Test
    fun savesQuietlyAfterLeavingTooEarly() {
        val late = server.lateAnswer(200, answer)
        screen.open(page)
        change()
        screen.save()
        screen.back()
        assertEquals("Edit Profile", screen.title())
        val before = preferences.all
        late.countDown()
        screen.waitFor { before != preferences.all }
        screen.settle()
        assertNull(screen.toast())
        assertEquals(Activity.RESULT_CANCELED, screen.result())
    }

    @Test
    fun saysNothingWhenItFailsAfterLeavingTooEarly() {
        val late = server.lateAnswer(0, "")
        screen.open(page)
        change()
        screen.save()
        screen.back()
        late.countDown()
        screen.waitFor { server.isDone }
        screen.settle()
        assertNull(screen.toast())
    }

    @Test
    fun keepsWhatWasChangedWhenItIsMadeAgain() {
        screen.open(page)
        change()
        val content = content()
        screen.makeAgain()
        assertEquals("an old fault", "Tapt", screen.title())
        assertEquals(content, content())
        server.answer(200, answer)
        screen.save()
        assertSent(sent)
        screen.waitFor { screen.title() == "Edit Profile" }
    }

    /** The new screen doesn't know that it is being saved. */
    @Test
    fun canBeSavedAgainWhenItIsMadeAgainMeanwhile() {
        val late = server.lateAnswer(200, answer)
        screen.open(page)
        change()
        screen.save()
        screen.makeAgain()
        assertTrue(screen.hasButton())
        val before = preferences.all
        late.countDown()
        screen.waitFor { before != preferences.all }
        screen.settle()
        assertTrue(screen.hasButton())
        assertNull(screen.toast())
    }

    @Test
    fun theArrowAndBackLeadToTheList() {
        screen.open(page)
        change()
        screen.tap(screen.arrow())
        assertEquals("Edit Profile", screen.title())
        screen.tap(screen.row(page))
        assertEquals(page, screen.title())
        screen.back()
        assertEquals("Edit Profile", screen.title())
        assertFalse(screen.activity.isFinishing)
        server.assertNothingMore()
        screen.back()
        assertTrue(screen.activity.isFinishing)
    }

    @Test
    fun looksTheSameInDarkMode() {
        screen.open(page)
        val light = screen.draw()
        screen.close()
        RuntimeEnvironment.setQualifiers(EDIT_PHONE.replace("port", "port-night"))
        screen.open(page)
        assertTrue(light.sameAs(screen.draw()))
    }
}
