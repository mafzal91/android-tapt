package com.linute.linute.AnonChat

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.AnonChat.FakeAnonServer.Reply
import com.linute.linute.Socket.TaptSocket
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The page with the two switches, against a server that keeps them. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class AnonChatSettingsTest {

    private val direct = "Let people message me anonymously"
    private val random = "Match me with random people"
    private val failed = "That didn't stick. Try again."

    @Volatile
    private var saved = AnonChatSettings(direct = true, random = false)

    private val server = FakeAnonServer().apply { answer = ::answer }
    private val rule = createAndroidComposeRule<AnonChatSettingsActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(server).around(rule)

    private fun answer(request: okhttp3.Request): Reply {
        if (request.method == "PUT") {
            val body = JSONObject(FakeAnonServer.bodyOf(request))
            saved = AnonChatSettings(body.optBoolean("direct", saved.direct), body.optBoolean("random", saved.random))
        }
        return Reply(200, """{"direct":${saved.direct},"random":${saved.random}}""")
    }

    @After
    fun tearDown() = TaptSocket.clear()

    private fun row(title: String): SemanticsNodeInteraction = rule.onNodeWithText(title)

    private fun waitFor(text: String) = rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForSaved() = rule.waitUntil(10_000) {
        rule.onAllNodes(isToggleable()).fetchSemanticsNodes().none { it.config.getOrNull(SemanticsProperties.Disabled) != null }
    }

    private fun waitForClosing() = rule.waitUntil(10_000) { rule.activity.isFinishing }

    @Test
    fun showsAndSavesTheSwitches() {
        waitFor(direct)
        row(direct).assertIsOn()
        row(random).assertIsOff()
        rule.onNodeWithText("They'll know it's you. You won't know it's them. Spooky.").assertIsDisplayed()
        rule.onNodeWithText("You both wear a mask. You need this on to start a random chat too.").assertIsDisplayed()

        row(random).performClick()
        row(random).assertIsOn()
        waitForSaved()
        assertEquals(AnonChatSettings(direct = true, random = true), saved)
        assertEquals("only what was tapped", """{"random":true}""", FakeAnonServer.bodyOf(server.requests.last()))
        assertEquals(saved, AnonChats.store.state.value.settings)
        row(random).assertIsOn()
    }

    @Test
    fun aSwitchGoesBackWhenItIsNotSaved() {
        waitFor(direct)
        server.reply(500, "{}")
        row(direct).performClick()
        waitFor(failed)
        waitForSaved()
        row(direct).assertIsOn()

        server.answer = ::answer
        row(direct).performClick()
        waitForSaved()
        row(direct).assertIsOff()
        rule.onNodeWithText(failed).assertDoesNotExist()
    }

    @Test
    fun aLostAnswerIsLookedUp() {
        waitFor(direct)
        // Saved, but the connection breaks before the answer
        server.answer = { request -> answer(request).takeIf { request.method == "GET" } }
        row(direct).performClick()
        waitFor(failed)
        waitForSaved()
        row(direct).assertIsOff()
    }

    @Test
    fun aSwitchThatIsSavingCannotBeTapped() {
        waitFor(direct)
        val go = CountDownLatch(1)
        server.answer = { request ->
            go.await(10, TimeUnit.SECONDS)
            answer(request)
        }
        row(direct).performClick()
        row(direct).assertIsOff().assertIsNotEnabled()
        // The other one waits for its turn, and neither undoes the other
        row(random).assertIsEnabled().performClick()
        row(random).assertIsOn()
        go.countDown()
        waitForSaved()
        row(direct).assertIsOff()
        row(random).assertIsOn()
        assertEquals(AnonChatSettings(direct = false, random = true), saved)
    }

    @Test
    fun closesWhenTheFeatureIsSwitchedOff() {
        waitFor(direct)
        server.answer = { FakeAnonServer.OFF }
        row(direct).performClick()
        waitForClosing()
        assertNull("quietly", ShadowToast.getLatestToast())
        assertEquals(AnonChatFeature.OFF, AnonChats.store.state.value.feature)
    }

    @Test
    fun closesWithAMessageForABannedAccount() {
        waitFor(direct)
        server.reply(403, "{}")
        row(direct).performClick()
        waitForClosing()
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("Error communicating with server."))
    }

    @Test
    fun loadingCanFailAndBeTriedAgain() {
        waitFor(direct)
        // As after a new start of the app without a connection
        server.answer = { null }
        AnonChats.store.clear()
        rule.activityRule.scenario.close()
        androidx.test.core.app.ActivityScenario.launch(AnonChatSettingsActivity::class.java).use {
            waitFor("Try again")
            rule.onNodeWithText(direct).assertDoesNotExist()
            server.answer = ::answer
            rule.onNodeWithText("Try again").performClick()
            waitFor(direct)
            row(random).performScrollTo().assertIsOff()
        }
    }
}
