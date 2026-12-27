package com.linute.linute.AnonChat

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/** Leaving, clearing, blocking, unblocking and reporting. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w400dp-h800dp")
class AnonChatMenuTest {

    private val server = FakeAnonServer()
    private val rule = createAndroidComposeRule<InboxHost>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(InboxHost.Known()).around(server).around(rule)

    private val chat = FakeAnonChat(server)

    private val all = listOf("Leave chat", "Block", "Report", "Clear chat", "Unblock")

    private fun open(status: String = "open", role: String = "receiver", blocked: Boolean = false) {
        chat.status = status
        chat.role = role
        chat.blocked = blocked
        rule.runOnUiThread { rule.activity.addFragmentToContainer(AnonChatFragment.newInstance(CHAT)) }
        waitForText(SECRET_TEXT)
    }

    private fun waitFor(what: () -> Boolean) = rule.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idle()
        what()
    }

    private fun isThere(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitForText(text: String) = waitFor { isThere(text) }

    private fun tap(text: String) = rule.onNodeWithText(text).performClick()

    private fun menu(step: String) {
        rule.onNodeWithContentDescription("More options").performClick()
        tap(step)
        rule.waitForIdle()
    }

    private fun waitForToast(text: String) = waitFor { ShadowToast.getLatestToast() != null && ShadowToast.getTextOfLatestToast() == text }

    private val isClosed get() = rule.activity.supportFragmentManager.fragments.none { it is AnonChatFragment }

    private fun assertMenu(vararg steps: String) {
        rule.onNodeWithContentDescription("More options").performClick()
        rule.waitForIdle()
        assertEquals(steps.toSet(), all.filter(::isThere).toSet())
    }

    @Test
    fun whoeverWaitsCanOnlyLeave() {
        open("requested", "starter")
        assertMenu("Leave chat")
    }

    @Test
    fun whoeverWasAskedCanBlockAndReport() {
        open("requested")
        assertMenu("Block", "Report")
    }

    @Test
    fun theMenuOfAnOpenChat() {
        open()
        assertMenu("Leave chat", "Block", "Report")
    }

    @Test
    fun theMenuOfAnEndedChat() {
        open("ended")
        assertMenu("Report", "Block", "Clear chat")
    }

    @Test
    fun theMenuOfABlockedChat() {
        open("ended", blocked = true)
        // The button to unblock is in the chat
        assertMenu("Report", "Clear chat", "Unblock")
    }

    @Test
    fun leaving() {
        open()
        menu("Leave chat")
        rule.onNodeWithText("Leave this chat? It ends for both of you and disappears from your list.").assertIsDisplayed()
        tap("Stay")
        rule.waitForIdle()
        assertEquals("nothing before the yes", 0, chat.sent("DELETE").size)

        menu("Leave chat")
        tap("Leave")
        waitFor { isClosed }
        assertTrue(AnonChats.store.state.value.chats.isEmpty())
        assertEquals(1, chat.sent("DELETE", CHAT).size)
    }

    @Test
    fun leavingCanFailAndBeTriedAgain() {
        open()
        menu("Leave chat")
        chat.fails = { true }
        tap("Leave")
        waitFor { rule.onAllNodesWithText("Error communicating", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertFalse(isClosed)
        assertEquals(1, AnonChats.store.state.value.chats.size)

        // The app also looks how the chat is now, and that must not see the next step
        waitFor { rule.onAllNodes(hasText("Leave") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        waitFor { com.linute.linute.API.API_Methods.CLIENT.dispatcher.runningCallsCount() == 0 }
        chat.fails = { false }
        chat.exists = false // the first try had arrived
        tap("Leave")
        waitFor { isClosed }
    }

    @Test
    fun clearing() {
        open("ended")
        menu("Clear chat")
        rule.onNodeWithText("Clear this chat from your list?").assertIsDisplayed()
        rule.onNodeWithText("Clear chat").performClick()
        waitFor { isClosed }
        assertTrue(AnonChats.store.state.value.chats.isEmpty())
    }

    @Test
    fun clearingABlockedChatSaysThatTheBlockStays() {
        open("ended", blocked = true)
        menu("Clear chat")
        rule.onNodeWithText("Clear this chat? They stay blocked, and you won't be able to unblock them later.").assertIsDisplayed()
    }

    @Test
    fun blockingAndUnblocking() {
        open()
        menu("Block")
        rule.onNodeWithText(
            "Block $SECRET_ALIAS? This chat ends, and you two can't start an anonymous chat again. We won't tell them.",
        ).assertIsDisplayed()
        assertEquals(0, chat.sent("POST", "/block").size)
        tap("Block")
        waitForToast("Blocked.")
        waitForText("This chat ended.")
        assertFalse("it stays, or nobody could unblock", isClosed)

        tap("Unblock")
        rule.onNodeWithText("Unblock? This chat stays ended, but you two could chat anonymously again.").assertIsDisplayed()
        assertEquals(0, chat.sent("DELETE", "/block").size)
        rule.onAllNodesWithText("Unblock")[1].performClick()
        waitFor { !isThere("Unblock") }
        rule.onNodeWithText("This chat ended.").assertIsDisplayed()
        assertFalse(AnonChats.store.state.value.chat(CHAT)!!.blocked)
    }

    @Test
    fun theQuestionUsesTheNameOfSomeoneWhoIsRevealed() {
        chat.revealed = true
        open()
        menu("Block")
        rule.onNodeWithText("Block $SECRET_NAME?", substring = true).assertIsDisplayed()
    }

    @Test
    fun reporting() {
        open()
        menu("Report")
        rule.onNodeWithText("What's wrong here?").assertIsDisplayed()
        rule.onNodeWithText("Our team can read this chat and see who's behind the mask. They won't be told you reported it.")
            .assertIsDisplayed()

        chat.fails = { it.url.pathSegments.last() == "reports" }
        rule.onNodeWithText("Harassment").performScrollTo().performClick()
        waitForText("That didn't go through. Try again.")
        rule.onNodeWithText("What's wrong here?").assertIsDisplayed()
        assertNull(ShadowToast.getLatestToast())

        chat.fails = { false }
        rule.onNodeWithText("Harassment").performScrollTo().performClick()
        waitForToast("Thanks. We'll take a look.")
        waitFor { !isThere("What's wrong here?") }
        val body = org.json.JSONObject(FakeAnonServer.bodyOf(chat.sent("POST", "/reports").last()))
        assertEquals(CHAT, body.getString("anonChat"))
        assertEquals("the server's number for harassment", 2, body.getInt("reason"))
        assertEquals(2, body.length())
        assertFalse("reporting changes nothing in the chat", isClosed)
    }

    @Test
    fun noThanksForAReportThatWasNotSaved() {
        open()
        menu("Report")
        val refusals = listOf(
            // The chat isn't mine any more, or the feature was switched off
            FakeAnonServer.Reply(404, """{"code":"NOT_FOUND","error":"$SECRET_TEXT"}"""),
            FakeAnonServer.OFF,
            FakeAnonServer.Reply(500, "{}"),
        )
        refusals.forEachIndexed { index, refusal ->
            chat.reportAnswer = refusal
            rule.onNodeWithText("Harassment").performScrollTo().performClick()
            waitFor { chat.sent("POST", "/reports").size == index + 1 }
            waitForText("That didn't go through. Try again.")
            rule.onNodeWithText("What's wrong here?").assertIsDisplayed()
            assertNull(ShadowToast.getLatestToast())
        }
        assertFalse(isClosed)
    }

    @Test
    fun decliningBlockingReportingAndLeavingDoNotNeedTheTerms() {
        chat.termsAccepted = false
        open("requested")
        menu("Report")
        rule.onNodeWithText("Harassment").performScrollTo().performClick()
        waitForToast("Thanks. We'll take a look.")
        waitFor { !isThere("What's wrong here?") }
        rule.onNodeWithText("No thanks").performClick()
        waitFor { chat.status == "ended" }
        assertFalse(isThere("House rules first"))
        assertEquals(0, chat.sent("POST", "/terms/accept").size)
    }

    @Test
    fun eachReasonHasTheNumberOfTheServer() {
        assertEquals(
            mapOf("Spam" to 0, "Inappropriate" to 1, "Harassment" to 2),
            AnonReportReason.entries.associate { server.context.getString(it.title) to it.number },
        )
    }
}
