package com.linute.linute.AnonChat

import androidx.compose.ui.test.performScrollToIndex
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
import org.json.JSONObject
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

    /** The screen shows a message before the server has it. Until the answer is there, Send does nothing. */
    private fun waitForMessages(count: Int) = waitFor { AnonChats.store.state.value.histories[CHAT]!!.messages.size == count }

    /** Opens the chat and waits for all of it, so that no call from then sees what a test changes. */
    private fun openToWrite() {
        open()
        waitForText("Say something...")
        waitFor { reads > 0 }
        waitForNoCalls()
        rule.waitForIdle()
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
        waitForMessages(2)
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
        waitForMessages(2)
        waitFor { boxText().isNullOrEmpty() }
        noText("Didn't send. Try again.")
        assertEquals(listOf("hello"), chat.said)
    }

    private val sendIds get() = chat.sent("POST", "/messages").map { JSONObject(FakeAnonServer.bodyOf(it)).getString("sendId") }

    @Test
    fun aMessageWhoseAnswerGotLostIsThereOnce() {
        open()
        waitForText("Say something...")
        var lost = 0
        chat.loses = { it.method == "POST" && it.url.encodedPath.endsWith("/messages") && lost++ == 0 }
        send("hello")
        waitFor { boxText().isNullOrEmpty() && isThere("hello") && AnonChats.store.state.value.histories[CHAT]!!.messages.size == 2 }
        rule.waitForIdle()
        noText("Didn't send. Try again.")
        assertEquals("asked again", 2, chat.said.size)
        assertEquals(1, sendIds.toSet().size)
        assertEquals("said once", 2, chat.messages.size)
    }

    @Test
    fun aMessageThatDidNotArriveGoesBackIntoTheBox() {
        open()
        waitForText("Say something...")
        chat.fails = { it.method == "POST" && it.url.encodedPath.endsWith("/messages") }
        send("hello")
        waitForText("Didn't send. Try again.")
        assertEquals("hello", boxText())
        chat.fails = { false }
        rule.onNodeWithContentDescription("Send").performClick()
        waitFor { chat.messages.size == 2 && boxText().isNullOrEmpty() }
        waitForMessages(2)
        noText("Didn't send. Try again.")
        assertEquals("the same message", 1, sendIds.toSet().size)

        send("hello")
        waitFor { chat.messages.size == 3 }
        assertEquals("saying it again on purpose is another one", 2, sendIds.toSet().size)
    }

    @Test
    fun otherWordsAreAnotherMessage() {
        open()
        waitForText("Say something...")
        chat.fails = { it.method == "POST" && it.url.encodedPath.endsWith("/messages") }
        send("hello")
        waitForText("Didn't send. Try again.")
        chat.fails = { false }
        send("hello there")
        waitFor { chat.messages.size == 2 }
        assertEquals("hello there", chat.messages.last().getString("text"))
        assertEquals(2, sendIds.toSet().size)
    }

    @Test
    fun aMessageThatArrivesLateLeavesTheBox() {
        open()
        waitForText("Say something...")
        chat.loses = { it.method == "POST" && it.url.encodedPath.endsWith("/messages") }
        send("hello")
        waitForText("Didn't send. Try again.")
        assertEquals("hello", boxText())
        comeBack()
        waitFor { boxText().isNullOrEmpty() }
        noText("Didn't send. Try again.")
        rule.onNodeWithText("hello").assertIsDisplayed()
    }

    @Test
    fun itsEventCanComeBeforeTheAnswer() {
        open()
        waitForText("Say something...")
        val answer = server.answer
        val go = java.util.concurrent.CountDownLatch(1)
        server.answer = { request ->
            answer(request).also {
                if (request.method == "POST" && request.url.encodedPath.endsWith("/messages")) go.await(10, java.util.concurrent.TimeUnit.SECONDS)
            }
        }
        send("hello")
        waitFor { chat.messages.size == 2 }
        val said = AnonMessage.from(chat.messages.last())!!
        AnonChats.store.change(AnonChats.store.state.value.session) { withMessage(CHAT, said) }
        rule.waitForIdle()
        assertEquals(1, rule.onAllNodesWithText("hello").fetchSemanticsNodes().size)
        go.countDown()
        waitFor { boxText().isNullOrEmpty() }
    }

    @Test
    fun aMaskThatCameOffElsewhereStopsTheMessage() {
        chat.meRevealed = false
        openToWrite()
        waitForText("🕵️ You're wearing a mask")
        chat.meRevealed = true // on my other phone, and no event has come yet
        send("hello")
        waitForText("They can see it's you")
        noText("🕵️ You're wearing a mask")
        waitFor { boxText() == "hello" }
        rule.waitForIdle()
        waitForNoCalls()
        assertEquals("nothing went out", 1, chat.messages.size)
        assertEquals("never again by itself", 1, chat.said.size)

        rule.onNodeWithContentDescription("Send").performClick()
        waitFor { chat.messages.size == 2 && boxText().isNullOrEmpty() }
        assertEquals(true, JSONObject(FakeAnonServer.bodyOf(chat.sent("POST", "/messages").last())).get("revealed"))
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
        openToWrite()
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
        openToWrite()
        server.answer = { FakeAnonServer.OFF }
        send("hello")
        waitFor { isClosed }
        assertNull(ShadowToast.getLatestToast())
    }

    @Test
    fun closesWithAMessageForABannedAccount() {
        openToWrite()
        server.reply(403, "{}")
        send("hello")
        waitFor { isClosed }
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("Error communicating with server."))
    }

    @Test
    fun closesWhenSomeoneSignsOut() {
        openToWrite()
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

    @Test
    fun aMessageGoesOutAsTheScreenSaidIt() {
        chat.meRevealed = false
        openToWrite()
        waitForText("🕵️ You're wearing a mask")
        box.performTextReplacement("hello")
        val press = rule.onNodeWithContentDescription("Send").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        rule.runOnUiThread {
            // The app hears of it, and the screen still has the mask on
            AnonChats.store.change(AnonChats.store.state.value.session) { withChat(chat(CHAT)!!.run { copy(me = me.copy(revealed = true)) }) }
            press()
        }
        waitFor { chat.said.isNotEmpty() }
        assertEquals(false, JSONObject(FakeAnonServer.bodyOf(chat.sent("POST", "/messages").first())).get("revealed"))
    }

    // What counts as read

    private val reads get() = chat.sent("POST", "/read").size

    private fun openLongChat() {
        chat.messages = List(40) { messageJson("m%03d".format(it), it, text = "text $it", read = true) }
        open()
        waitForText("text 39")
        waitForNoCalls()
    }

    /** One more from them, with its event. */
    private fun theySay(id: String, minute: Int, text: String) {
        val said = messageJson(id, minute, text = text)
        chat.add(said)
        AnonChats.store.change(AnonChats.store.state.value.session) {
            withChat(chat(last = said)).withMessage(CHAT, AnonMessage.from(said)!!)
        }
        rule.waitForIdle()
        waitForNoCalls()
        rule.waitForIdle()
    }

    @Test
    fun aNewMessageComesIntoViewAndIsRead() {
        openLongChat()
        theySay("n1", 50, "new")
        rule.onNodeWithText("new").assertIsDisplayed()
        waitFor { reads == 1 }
    }

    @Test
    fun aNewMessageBelowTheScreenIsNotReadYet() {
        openLongChat()
        repeat(2) { rule.onNode(hasScrollToNodeAction()).performTouchInput { swipeDown() } }
        rule.waitForIdle()
        assertFalse(isThere("text 39"))
        theySay("n1", 50, "new")
        assertFalse("the list stays where it is", isThere("new"))
        assertEquals("nobody saw it", 0, reads)

        rule.onNode(hasScrollToNodeAction()).performScrollToIndex(0)
        rule.onNodeWithText("new").assertIsDisplayed()
        waitFor { reads == 1 }
    }

    @Test
    fun aMessageThatIsOnlyKnownFromTheListIsNotRead() {
        chat.messages = listOf(messageJson(read = true))
        open()
        waitForText(SECRET_TEXT)
        waitForNoCalls()
        AnonChats.store.change(AnonChats.store.state.value.session) { withChat(chat(last = messageJson("m2", 2, text = "new"))) }
        rule.waitForIdle()
        waitForNoCalls()
        assertEquals("nobody saw it", 0, reads)
    }

    @Test
    fun whatISayComesIntoView() {
        openLongChat()
        repeat(2) { rule.onNode(hasScrollToNodeAction()).performTouchInput { swipeDown() } }
        send("hello")
        waitFor { chat.messages.size == 41 && boxText().isNullOrEmpty() }
        rule.waitForIdle()
        rule.onNodeWithText("hello").assertIsDisplayed()
    }

    @Test
    fun whatISayComesIntoViewAlsoWhenTheAnswerIsFasterThanTheScreen() {
        openLongChat()
        repeat(2) { rule.onNode(hasScrollToNodeAction()).performTouchInput { swipeDown() } }
        rule.waitForIdle()
        // The screen never had it as a message on its way
        AnonChats.store.change(AnonChats.store.state.value.session) {
            withMessage(CHAT, AnonMessage.from(messageJson("mine", 50, "me", text = "hello"))!!)
        }
        rule.waitForIdle()
        rule.onNodeWithText("hello").assertIsDisplayed()
    }
}
