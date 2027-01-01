package com.linute.linute.AnonChat

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.MainContent.Settings.SettingActivity
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @get:Rule
    val rule = createEmptyComposeRule()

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

    private fun row(): SemanticsNode? = rule.onAllNodesWithText("Anonymous chat").fetchSemanticsNodes().singleOrNull()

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
        fun top(name: String) = rule.onNodeWithText(name).fetchSemanticsNode().positionInRoot.y
        assertTrue("above the policy and the terms", top("Privacy") < top("Anonymous chat") && top("Anonymous chat") < top("Privacy Policy"))

        settings.get().runOnUiThread { row()!!.config[SemanticsActions.OnClick].action!!() }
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
