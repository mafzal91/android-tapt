package com.linute.linute.AnonChat

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.swipeDown
import androidx.lifecycle.Lifecycle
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

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w400dp-h800dp")
class AnonChatScreenTest {

    private val server = FakeAnonServer()
    private val rule = createAndroidComposeRule<InboxHost>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(InboxHost.Known()).around(server).around(rule)

    private val chat = FakeAnonChat(server)

    private fun open() = rule.runOnUiThread { rule.activity.addFragmentToContainer(AnonChatFragment.newInstance(CHAT)) }

    private fun waitFor(what: () -> Boolean) = rule.waitUntil(10_000) {
        // While the spinner turns, nothing else runs what the network posted to the main thread
        shadowOf(Looper.getMainLooper()).idle()
        what()
    }

    private fun isThere(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitForText(text: String) = waitFor { isThere(text) }

    private fun noText(text: String) = rule.onNodeWithText(text).assertDoesNotExist()

    private fun waitForNoCalls() = waitFor { com.linute.linute.API.API_Methods.CLIENT.dispatcher.runningCallsCount() == 0 }

    private val box get() = rule.onNode(hasSetTextAction())

    private fun boxText() = box.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun send(text: String) {
        box.performTextReplacement(text)
        rule.onNodeWithContentDescription("Send").performClick()
    }

    private val isClosed get() = rule.activity.supportFragmentManager.fragments.none { it is AnonChatFragment }

    // Before the chat is accepted

    @Test
    fun aRequestIsNotReadBeforeItIsAccepted() {
        chat.status = "requested"
        open()
        waitForText("$SECRET_ALIAS wants to chat. Hear them out?")
        rule.onNodeWithText("They won't know you've read this unless you say yes.").assertIsDisplayed()
        rule.onNodeWithText(SECRET_TEXT).assertIsDisplayed()
        box.assertDoesNotExist()

        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitForNoCalls()
        rule.waitForIdle()
        assertEquals("the starter would see it", 0, chat.sent("POST", "/read").size)

        rule.onNodeWithText("Sure, let's talk").performClick()
        waitFor { chat.sent("POST", "/read").isNotEmpty() }
        box.assertIsDisplayed()
        val calls = server.requests.map { it.url.pathSegments.last() }
        assertTrue(calls.indexOf("accept") < calls.indexOf("read"))
    }

    @Test
    fun declining() {
        chat.status = "requested"
        open()
        waitForText("No thanks")
        rule.onNodeWithText("No thanks").performClick()
        waitForText("This chat ended.")
        noText("No thanks")
        assertEquals(0, chat.sent("POST", "/read").size)
    }

    @Test
    fun anAnswerThatFailedOrWasGivenElsewhere() {
        chat.status = "requested"
        open()
        waitForText("Sure, let's talk")
        chat.fails = { true }
        rule.onNodeWithText("Sure, let's talk").performClick()
        waitFor { rule.onAllNodesWithText("Error communicating", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Sure, let's talk").assertIsEnabled()

        chat.fails = { false }
        chat.status = "open" // on my other phone
        rule.onNodeWithText("Sure, let's talk").performClick()
        waitFor { rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Error communicating", substring = true).assertDoesNotExist()
    }

    @Test
    fun myRequestNeverSaysWhatBecameOfIt() {
        chat.status = "requested"
        chat.role = "starter"
        chat.meRevealed = false
        chat.messages = listOf(messageJson(from = "me", read = true))
        open()
        waitForText("Sent. If they say yes, you can keep talking.")
        noText("Seen")
        box.assertDoesNotExist()
        assertEquals(0, chat.sent("POST", "/read").size)
    }

    // What the screen shows

    @Test
    fun theLineAboutMe() {
        chat.meRevealed = false
        open()
        waitForText("🕵️ You're wearing a mask")
        noText("They can see it's you")
        chat.meRevealed = true
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitForText("They can see it's you")
        noText("🕵️ You're wearing a mask")
    }

    @Test
    @Config(qualifiers = "w320dp-h570dp", fontScale = 2f)
    fun largeTextOnASmallPhone() {
        assertEquals(2f, rule.activity.resources.configuration.fontScale)
        chat.meRevealed = false
        open()
        waitForText("🕵️ You're wearing a mask")
        waitForText(SECRET_TEXT)
        rule.onNodeWithText("🕵️ You're wearing a mask").assertIsDisplayed()
        rule.onNodeWithText("Swap names").assertIsDisplayed()
        rule.onNodeWithText("Take my mask off").assertIsDisplayed()
        rule.onNodeWithText(SECRET_TEXT).assertIsDisplayed()
        send("hello")
        waitForText("hello")
        assertEquals(listOf("hello"), chat.said)
    }

    @Test
    @Config(qualifiers = "w320dp-h570dp", fontScale = 2f)
    fun largeTextOnARequest() {
        chat.status = "requested"
        open()
        waitForText("Sure, let's talk")
        rule.onNodeWithText("No thanks").assertIsDisplayed()
        rule.onNodeWithText("Sure, let's talk").assertIsDisplayed().performClick()
        waitFor { chat.status == "open" }
    }

    @Test
    fun seenIsOnMyLastMessageOnly() {
        chat.messages = listOf(
            messageJson("1", 1, "me", text = "one", read = true),
            messageJson("2", 2, "me", text = "two", read = true),
            messageJson("3", 3, "them", text = "three", read = true),
        )
        open()
        waitForText("Seen")
        assertEquals(1, rule.onAllNodesWithText("Seen").fetchSemanticsNodes().size)
        assertEquals("nothing new to read", 0, chat.sent("POST", "/read").size)
    }

    @Test
    fun aRevealAlsoChangesOldLines() {
        chat.messages = listOf(messageJson("1", 1, kind = "reveal_offer", text = ""), messageJson("2", 2, "me", "reveal_declined", ""))
        open()
        waitForText("$SECRET_ALIAS offered to swap names")
        rule.onNodeWithText("You're keeping your mask on for now").assertIsDisplayed()

        chat.revealed = true
        chat.add(messageJson("3", 3, kind = "revealed", text = ""))
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitForText("$SECRET_NAME took their mask off 🎭")
        rule.onNodeWithText("$SECRET_NAME offered to swap names").assertIsDisplayed()
        noText(SECRET_ALIAS)
    }

    @Test
    fun talkBackHearsWhoIsHidden() {
        open()
        waitForText(SECRET_TEXT)
        rule.onNodeWithContentDescription("Hidden, $SECRET_ALIAS").assertIsDisplayed()
        rule.onNodeWithContentDescription("Hidden, $SECRET_ALIAS: $SECRET_TEXT").assertIsDisplayed()
    }

    @Test
    fun aLinkIsPlainText() {
        val link = "look: https://tapt.test/only-for-you"
        chat.messages = listOf(messageJson(text = link))
        open()
        waitForText(link)
        val node = rule.onNodeWithText(link).fetchSemanticsNode()
        assertNull(node.config.getOrNull(SemanticsActions.OnClick))
        assertTrue(node.config[SemanticsProperties.Text].all { it.getLinkAnnotations(0, it.length).isEmpty() })
        rule.onNodeWithText(link).performClick()
        waitForNoCalls()
        assertNull(shadowOf(rule.activity).nextStartedActivity)
        assertFalse(server.requests.any { "only-for-you" in it.url.toString() })
    }

    @Test
    fun olderMessagesLoadWhenScrolledTo() {
        chat.messages = List(120) { messageJson("m%03d".format(it), it / 3, text = "text $it", read = true) }
        open()
        waitForText("text 119")
        waitFor {
            rule.onNode(hasScrollToNodeAction()).performTouchInput { swipeDown() }
            isThere("text 0")
        }
        assertEquals(listOf(null, "m070", "m020"), chat.sent("GET", "/messages").map { it.url.queryParameter("before") })
    }

    // Sending

    @Test
    fun sending() {
        open()
        waitForText("Say something...")
        rule.onNodeWithContentDescription("Send").assertIsNotEnabled()
        send("  hello \n")
        waitForText("hello")
        waitFor { boxText().isNullOrEmpty() }
        noText("Didn't send. Try again.")
        assertEquals(listOf("hello"), chat.said)
    }

    @Test
    fun aMessageThatArrivedIsNotSentAgain() {
        open()
        waitForText("Say something...")
        chat.loses = { it.method == "POST" }
        send("hello")
        waitFor { AnonChats.store.state.value.histories[CHAT]!!.messages.any { it.text == "hello" } }
        rule.waitForIdle()
        noText("Didn't send. Try again.")
        assertTrue(boxText().isNullOrEmpty())
        assertEquals(listOf("hello"), chat.said)
    }

    @Test
    fun aMessageThatDidNotArriveGoesBackIntoTheBox() {
        // The same words from before are not the message that was lost
        chat.messages = listOf(messageJson("old", from = "me", text = "hello"))
        open()
        waitForText("Say something...")
        chat.fails = { it.url.pathSegments.last() == "messages" && it.method == "POST" }
        send("hello")
        waitForText("Didn't send. Try again.")
        assertEquals("hello", boxText())
        assertEquals("it never tries again by itself", 1, chat.said.size)

        chat.fails = { false }
        rule.onNodeWithContentDescription("Send").performClick()
        waitFor { chat.messages.size == 2 && boxText().isNullOrEmpty() }
        noText("Didn't send. Try again.")
        assertEquals(2, chat.said.size)
    }

    @Test
    fun looksFirstWhenNothingCouldSayWhetherItArrived() {
        open()
        waitForText("Say something...")
        // It arrives, but the answer and the look at the history are lost
        chat.loses = { it.method == "POST" }
        chat.fails = { it.method == "GET" }
        send("hello")
        waitForText("Didn't send. Try again.")

        chat.loses = { false }
        chat.fails = { false }
        rule.onNodeWithContentDescription("Send").performClick()
        waitFor { boxText().isNullOrEmpty() }
        noText("Didn't send. Try again.")
        assertEquals("one is enough", listOf("hello"), chat.said)
    }

    @Test
    fun tooLong() {
        open()
        waitForText("Say something...")
        box.performTextReplacement("a".repeat(2001))
        rule.onNodeWithText("That's a bit much. Trim it down.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Send").assertIsNotEnabled()
        box.performTextReplacement(" " + "a".repeat(2000) + " ")
        noText("That's a bit much. Trim it down.")
        rule.onNodeWithContentDescription("Send").assertIsEnabled()
    }

    @Test
    fun theTermsComeFirst() {
        chat.termsAccepted = false
        open()
        waitForText("Say something...")
        send("hello")
        waitFor { isThere("House rules first") && isThere("Read the terms") }
        rule.onNodeWithText("Not now").performClick()
        waitFor { boxText() == "hello" }
        noText("Didn't send. Try again.")

        rule.onNodeWithContentDescription("Send").performClick()
        waitForText("Read the terms")
        rule.onNodeWithText("I agree").performClick()
        waitFor { chat.messages.size == 2 && boxText().isNullOrEmpty() }
    }

    // When it ends

    @Test
    fun itEndsWhileIAmTyping() {
        open()
        waitForText("Say something...")
        chat.status = "ended"
        send("one more thing")
        waitForText("This chat ended.")
        rule.onNodeWithText("one more thing").assertIsDisplayed()
        box.assertDoesNotExist()
        noText("Didn't send. Try again.")
        rule.onNodeWithText(SECRET_TEXT).assertIsDisplayed()
    }

    @Test
    fun theChatIsGone() {
        chat.exists = false
        open()
        waitForText("This chat isn't here anymore.")
        assertFalse(isClosed)
    }

    @Test
    fun closesQuietlyWhenTheFeatureIsSwitchedOff() {
        open()
        waitForText("Say something...")
        server.answer = { FakeAnonServer.OFF }
        send("hello")
        waitFor { isClosed }
        assertNull(ShadowToast.getLatestToast())
    }

    @Test
    fun closesWithAMessageForABannedAccount() {
        open()
        waitForText("Say something...")
        server.reply(403, "{}")
        send("hello")
        waitFor { isClosed }
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("Error communicating with server."))
    }

    @Test
    fun closesWhenSomeoneSignsOut() {
        open()
        waitForText("Say something...")
        rule.runOnUiThread { AnonChats.signedOut() }
        waitFor { isClosed }
    }

    @Test
    fun loadingCanFailAndBeTriedAgain() {
        chat.fails = { true }
        open()
        waitForText("Try again")
        chat.fails = { false }
        rule.onNodeWithText("Try again").performClick()
        waitForText("Say something...")
        noText("Try again")
    }

    @Test
    fun acceptingCanAskForTheTermsFirst() {
        chat.status = "requested"
        chat.termsAccepted = false
        open()
        waitForText("Sure, let's talk")
        rule.onNodeWithText("Sure, let's talk").performClick()
        waitForText("House rules first")
        waitForText("Read the terms")
        rule.onNodeWithText("Not now").performClick()
        rule.waitForIdle()
        assertEquals("requested", chat.status)
        rule.onNodeWithText("Sure, let's talk").assertIsEnabled()

        rule.onNodeWithText("Sure, let's talk").performClick()
        waitForText("Read the terms")
        rule.onNodeWithText("I agree").performClick()
        waitFor { chat.status == "open" }
        waitFor { rule.onAllNodesWithText("House rules first").fetchSemanticsNodes().isEmpty() }
        box.assertIsDisplayed()
    }

    @Test
    fun aMessageThatArrivesAfterTheAppLookedIsNotSentTwice() {
        open()
        waitForText(SECRET_TEXT)
        chat.fails = { it.method == "POST" }
        send("hello")
        waitForText("Didn't send. Try again.")
        chat.fails = { false }
        // The server was only slow
        chat.messages += messageJson("slow", 40, "me", text = "hello")
        rule.onNodeWithContentDescription("Send").performClick()
        waitForText("hello")
        waitFor { boxText().isNullOrEmpty() }
        assertTrue(chat.said.size == 1) // the one that failed
    }

    @Test
    fun aDraftOfAnEndedChatGoesWithTheScreen() {
        open()
        waitForText(SECRET_TEXT)
        box.performTextReplacement("half a thought")
        chat.status = "ended"
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitForText("This chat ended.")
        waitForText("half a thought") // to copy it
        // Another screen on top keeps this one behind it
        rule.runOnUiThread { rule.activity.addFragmentToContainer(androidx.fragment.app.Fragment()) }
        rule.waitForIdle()
        rule.runOnUiThread { rule.activity.supportFragmentManager.popBackStackImmediate() }
        waitForText("This chat ended.")
        noText("half a thought")
    }

    private fun comeBack() {
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    }

    @Test
    fun messagesThatDidNotLoadAreNotRead() {
        chat.messages = listOf(messageJson(read = true))
        open()
        waitForText(SECRET_TEXT)
        chat.add(messageJson("m2", 2, text = "new"))
        chat.fails = { it.method == "GET" && it.url.encodedPath.endsWith("/messages") }
        comeBack()
        waitForText("Try again")
        waitForNoCalls()
        rule.waitForIdle()
        assertEquals(1, AnonChats.store.state.value.chat(CHAT)!!.unread)
        // One more comes by itself, and the one before it is still missing
        AnonChats.store.change(AnonChats.store.state.value.session) {
            withChat(chat(last = messageJson("m3", 3)).copy(unread = 2)).withMessage(CHAT, message("m3", 3))
        }
        rule.waitForIdle()
        waitForNoCalls()
        assertEquals("nobody saw it", 0, chat.sent("POST", "/read").size)

        chat.fails = { false }
        rule.onNodeWithText("Try again").performClick()
        waitForText("new")
        waitFor { chat.sent("POST", "/read").isNotEmpty() }
    }

    @Test
    fun aYesAfterLeavingTheScreenReadsNothing() {
        chat.status = "requested"
        open()
        waitForText("Sure, let's talk")
        val answer = server.answer
        val go = java.util.concurrent.CountDownLatch(1)
        server.answer = { request ->
            if (request.url.encodedPath.endsWith("/accept")) go.await(10, java.util.concurrent.TimeUnit.SECONDS)
            answer(request)
        }
        rule.onNodeWithText("Sure, let's talk").performClick()
        rule.runOnUiThread { rule.activity.addFragmentToContainer(androidx.fragment.app.Fragment()) }
        rule.waitForIdle()
        go.countDown()
        waitFor { AnonChats.store.state.value.chat(CHAT)!!.status == AnonChatStatus.OPEN }
        waitForNoCalls()
        assertEquals(0, chat.sent("POST", "/read").size)
    }

    @Test
    fun aReadThatFindsTheFeatureOffClosesTheChat() {
        val answer = server.answer
        server.answer = { if (it.url.encodedPath.endsWith("/read")) FakeAnonServer.OFF else answer(it) }
        open()
        waitFor { chat.sent("POST", "/read").isNotEmpty() && isClosed }
    }

    @Test
    fun theRecentAppsDoNotShowIt() {
        assertTrue(rule.activity.isInRecents)
        open()
        waitForText(SECRET_TEXT)
        assertFalse(rule.activity.isInRecents)
        comeBack()
        assertFalse(rule.activity.isInRecents)
        assertEquals("screenshots still work", 0, rule.activity.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE)
        rule.runOnUiThread { rule.activity.supportFragmentManager.popBackStackImmediate() }
        rule.waitForIdle()
        assertTrue(rule.activity.isInRecents)
    }
}
