@file:Suppress("DEPRECATION")

package com.linute.linute.AnonChat

import android.os.Looper
import android.preference.Preference
import android.preference.PreferenceCategory
import android.preference.PreferenceFragment
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.MainContent.Settings.SettingActivity
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/** The row in the settings, which is the only way to the page. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class AnonChatSettingsRowTest {

    @get:Rule
    val server = FakeAnonServer()

    private lateinit var settings: ActivityController<SettingActivity>

    @After
    fun tearDown() {
        settings.close()
        TaptSocket.clear()
    }

    private fun open() {
        settings = Robolectric.buildActivity(SettingActivity::class.java).setup()
        waitForAnswer(1)
    }

    private fun waitForAnswer(count: Int) {
        val calls = com.linute.linute.API.API_Methods.CLIENT.dispatcher
        val end = System.currentTimeMillis() + 10_000
        while (server.requests.size < count || calls.runningCallsCount() > 0) {
            check(System.currentTimeMillis() < end) {
                "waiting for call $count, sent ${server.requests.map { it.url.encodedPath }}, still running " +
                    "${calls.runningCalls().map { it.request().url.encodedPath }}, page ${settings.get().lifecycle.currentState}"
            }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun leaveAndComeBack() {
        settings.pause().stop()
        assertEquals(Lifecycle.State.CREATED, settings.get().lifecycle.currentState)
        // Android restarts a stopped page. Without it Robolectric ignores the next stop().
        settings.restart().start().resume()
    }

    private fun page() = settings.get().fragmentManager.findFragmentById(R.id.setting_fragment) as PreferenceFragment

    private fun row(): Preference? = page().findPreference(AnonChatSettingsRow.KEY)

    private fun on() = server.reply(200, """{"direct":false,"random":false}""")

    @Test
    fun isNotThereWhenTheServerDoesNotHaveIt() {
        open()
        assertNull(row())
        assertNull(shadowOf(settings.get()).nextStartedActivity)
    }

    @Test
    fun isNotThereWithoutAnAnswer() {
        server.answer = { null }
        open()
        assertNull(row())
        server.reply(500, "{}")
        leaveAndComeBack()
        waitForAnswer(2)
        assertNull(row())
    }

    @Test
    fun opensThePageWhenTheServerHasIt() {
        on()
        open()
        val row = row()!!
        assertEquals("Anonymous chat", row.title)
        val privacy = page().findPreference("privacy") as PreferenceCategory
        assertEquals("above the policy and the terms", row, privacy.getPreference(0))
        assertEquals(3, privacy.preferenceCount)

        row.onPreferenceClickListener.onPreferenceClick(row)
        val next = shadowOf(settings.get()).nextStartedActivity
        assertEquals(AnonChatSettingsActivity::class.java.name, next.component!!.className)
        assertNull("nothing goes along", next.extras)
    }

    @Test
    fun goesAndComesWithTheFeature() {
        on()
        open()
        assertNotNull(row())

        server.answer = { FakeAnonServer.OFF }
        leaveAndComeBack()
        waitForAnswer(2)
        assertNull(row())

        on()
        leaveAndComeBack()
        waitForAnswer(3)
        assertNotNull(row())
    }

    @Test
    fun goesWhenTheAccountSignsOut() {
        on()
        open()
        Utils.resetUserInformation(server.preferences)
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(row())
    }
}
