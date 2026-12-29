package com.linute.linute.AnonChat

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import okhttp3.Request
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Taking the mask off, alone or together. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w400dp-h800dp")
class AnonRevealTest {

    private val server = FakeAnonServer()
    private val rule = createAndroidComposeRule<InboxHost>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(InboxHost.Known()).around(server).around(rule)

    private val chat = FakeAnonChat(server).apply { meRevealed = false }

    private val waiting = "You offered to swap names. Waiting..."
    private val asked = "$SECRET_ALIAS wants to swap names. You in?"
    private val swapNote = "If they say yes, you both take your masks off at once. There's no undo."
    private val all = listOf("Take my mask off", "Swap names", waiting, "Take it back", asked, "Not now")

    private fun waitFor(what: () -> Boolean) = rule.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idle()
        what()
    }

    private fun isThere(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitForText(text: String) = waitFor { isThere(text) }

    private fun tap(text: String) {
        rule.onNodeWithText(text).performClick()
        rule.waitForIdle()
    }

    /** The button of the question, which can have the same words as the one behind it. */
    private fun answer(text: String) {
        val button = hasText(text) and hasAnyAncestor(isDialog())
        // Not while the last answer is still being worked on
        waitFor { rule.onAllNodes(button and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(button).performClick()
        rule.waitForIdle()
    }

    /** Waits for all of it, so that no call from then sees what a test changes. */
    private fun open(offer: String = "none", revealed: Boolean = false, meRevealed: Boolean = false, status: String = "open") {
        show(offer, revealed, meRevealed, status)
        if (status == "open") waitFor { calls("POST", "read") > 0 }
        waitForNoCalls()
        rule.waitForIdle()
    }

    private fun show(offer: String = "none", revealed: Boolean = false, meRevealed: Boolean = false, status: String = "open") {
        chat.offer = offer
        chat.revealed = revealed
        chat.meRevealed = meRevealed
        chat.status = status
        rule.runOnUiThread { rule.activity.addFragmentToContainer(AnonChatFragment.newInstance(CHAT)) }
        waitForText(SECRET_TEXT)
    }

    /** What an event brings. */
    private fun changed(change: AnonChat.() -> AnonChat) {
        AnonChats.store.change(AnonChats.store.state.value.session) { withChat(chat(CHAT)!!.change()) }
        rule.waitForIdle()
    }

    private fun assertActions(vararg words: String) = assertEquals(words.toSet(), all.filter(::isThere).toSet())

    private fun assertMenu(hasReveal: Boolean) {
        rule.onNodeWithContentDescription("More options").performClick()
        rule.waitForIdle()
        assertTrue(isThere("Leave chat"))
        assertEquals(hasReveal, isThere("Take my mask off"))
    }

    private fun calls(method: String, path: String) = chat.sent(method, "/$path").size

    @Test
    fun bothHidden() {
        open()
        assertActions("Take my mask off", "Swap names")
        assertMenu(hasReveal = true) // the button beside it
    }

    @Test
    fun myOffer() {
        open("mine")
        assertActions("Take my mask off", waiting, "Take it back")
    }

    @Test
    fun theirOffer() {
        open("theirs")
        assertActions(asked, "Swap names", "Not now")
        assertMenu(hasReveal = true)
    }

    @Test
    fun onlyTheyAreSeen() {
        // An offer from before means nothing now
        open("mine", revealed = true)
        assertActions("Take my mask off")
    }

    @Test
    fun seenThereIsNothingLeft() {
        open("theirs", meRevealed = true)
        assertActions()
        assertMenu(hasReveal = false)
    }

    @Test
    fun onlyInAnOpenChat() {
        open(status = "ended")
        assertActions()
    }

    @Test
    fun notBeforeAnAnswerToo() {
        open(status = "requested")
        assertActions()
    }

    @Test
    fun takingMyMaskOffAsksFirst() {
        open()
        tap("Take my mask off")
        assertTrue(isThere("Take your mask off?"))
        assertTrue(isThere("They'll see your name, photo and profile, on old messages too. You can't put the mask back on."))
        answer("Keep it on")
        assertFalse(isThere("Take your mask off?"))
        assertEquals(0, calls("POST", "reveal"))

        tap("Take my mask off")
        answer("Mask off")
        waitForText("They can see it's you")
        assertActions()
        assertFalse(isThere("Take your mask off?"))
        assertEquals(1, calls("POST", "reveal"))
        assertNull("they stay hidden", AnonChats.store.state.value.chat(CHAT)!!.them.user)
    }

    @Test
    fun anOfferAsksFirstAndCanBeTakenBack() {
        open()
        tap("Swap names")
        assertTrue(isThere("Offer to swap names?") && isThere(swapNote))
        answer("Make the offer")
        waitForText(waiting)
        assertTrue("nobody is seen yet", isThere("🕵️ You're wearing a mask"))
        tap("Take it back")
        waitForText("Swap names")
        assertActions("Take my mask off", "Swap names")
        assertEquals(1, calls("DELETE", "reveal-offer"))
    }

    @Test
    fun yesToTheirOfferAsksFirst() {
        open("theirs")
        tap("Swap names")
        assertTrue(isThere(swapNote))
        assertFalse("it is their offer, not mine", isThere("Offer to swap names?") || isThere("Make the offer"))
        assertEquals(0, calls("POST", "accept"))
        answer("Masks off")
        waitForText("They can see it's you")
        waitForText(SECRET_NAME)
        assertActions()
    }

    @Test
    fun noToTheirOfferNeedsNoQuestion() {
        open("theirs")
        tap("Not now")
        waitForText("Swap names")
        assertActions("Take my mask off", "Swap names")
        assertTrue(isThere("🕵️ You're wearing a mask"))
        assertEquals(0, calls("POST", "accept") + calls("POST", "reveal"))
    }

    @Test
    fun ofTwoOffersAtTheSameMomentTheSecondIsAQuestion() {
        open()
        tap("Swap names")
        chat.offer = "theirs" // it reached the server first, and no event has come yet
        answer("Make the offer")
        waitForText(asked)
        assertFalse(isThere(swapNote))
        assertActions(asked, "Swap names", "Not now")
        assertTrue("nobody said yes to it", isThere(mask))
        assertFalse(chat.revealed || chat.meRevealed)
    }

    @Test
    fun aNewOfferClosesTheQuestionAboutMine() {
        open()
        tap("Swap names")
        changed { copy(revealOffer = AnonRevealOffer.THEIRS, offerId = "new") }
        assertFalse(isThere(swapNote))
        assertActions(asked, "Swap names", "Not now")
    }

    @Test
    fun anOfferTheyTookBackClosesTheQuestion() {
        open("theirs")
        tap("Swap names")
        changed { copy(revealOffer = AnonRevealOffer.NONE, offerId = null) }
        assertFalse(isThere(swapNote))
        assertEquals(0, calls("POST", "accept"))
    }

    @Test
    fun aYesThatComesTooLateMakesNoOffer() {
        open("theirs")
        tap("Swap names")
        chat.offer = "none" // taken back, and no event has come yet
        answer("Masks off")
        waitFor { !isThere(swapNote) }
        waitForText(mask)
        assertActions("Take my mask off", "Swap names")
        assertEquals("none", chat.offer)
        assertEquals(1, calls("POST", "accept"))
    }

    @Test
    fun aYesIsOnlyToTheOfferItWasAskedFor() {
        open("theirs")
        tap("Swap names")
        chat.offer = "none"
        chat.offer = "theirs" // taken back and made again
        answer("Masks off")
        waitFor { !isThere(swapNote) }
        waitForText(mask)
        assertActions(asked, "Swap names", "Not now")
        assertFalse(chat.revealed || chat.meRevealed)

        tap("Swap names")
        answer("Masks off")
        waitForText("They can see it's you")
    }

    @Test
    fun aYesNeverGoesToAnOfferThatCameAfterTheQuestion() {
        open("theirs")
        val theirs = chat.offerId
        rule.runOnUiThread {
            val screen = rule.activity.supportFragmentManager.fragments.filterIsInstance<AnonChatFragment>().single()
            val model = ViewModelProvider(screen)[AnonChatModel::class.java]
            model.ask(AnonChatStep.ACCEPT_SWAP, theirs)
            // Both before the screen could close the question
            AnonChats.store.change(AnonChats.store.state.value.session) { withChat(chat(CHAT)!!.copy(offerId = "newer")) }
            model.confirm()
        }
        waitFor { calls("POST", "accept") == 1 }
        val yes = JSONObject(FakeAnonServer.bodyOf(chat.sent("POST", "/accept").single()))
        assertEquals(theirs, yes.getString("offer"))
    }

    @Test
    fun aButtonAsksAboutTheOfferItWasDrawnWith() {
        open("theirs")
        val button = rule.onNodeWithText("Swap names").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        rule.runOnUiThread {
            // The press comes before the screen could draw the new offer
            AnonChats.store.change(AnonChats.store.state.value.session) { withChat(chat(CHAT)!!.copy(offerId = "newer")) }
            button()
        }
        rule.waitForIdle()
        assertFalse(isThere(swapNote))
        assertActions(asked, "Swap names", "Not now")

        tap("Swap names")
        assertTrue("the new one can be answered", isThere(swapNote))
    }

    @Test
    fun anotherOfferClosesTheQuestion() {
        open("theirs")
        tap("Swap names")
        changed { copy(offerId = "another") }
        assertFalse(isThere(swapNote))
        assertActions(asked, "Swap names", "Not now")
    }

    @Test
    fun aYesWithoutAnAnswerIsSentAgain() {
        open("theirs")
        tap("Swap names")
        chat.loses = { it.url.encodedPath.endsWith("/accept") }
        chat.fails = { it.method == "GET" }
        answer("Masks off")
        waitForText(rule.activity.getString(com.linute.linute.R.string.error_communicating_server))
        assertTrue(isThere(swapNote))
        assertFalse("nobody knows", isThere(mask))

        chat.loses = { false }
        answer("Masks off") // OFFER_CHANGED, with both of us seen
        waitForText("They can see it's you")
        assertFalse(isThere(swapNote))
        val yes = chat.sent("POST", "/accept").map { FakeAnonServer.bodyOf(it) }
        assertEquals("twice by itself, and once more by me", 3, yes.size)
        assertEquals("to the same offer", 1, yes.toSet().size)
    }

    @Test
    fun aYesWhoseAnswerGotLostIsSettledByTheSameYes() {
        open("theirs")
        tap("Swap names")
        var lost = 0
        chat.loses = { it.url.encodedPath.endsWith("/accept") && lost++ == 0 }
        val before = server.requests.size
        answer("Masks off")
        waitForText("They can see it's you")
        waitFor { !isThere(swapNote) }
        val sent = server.requests.drop(before).take(2)
        assertEquals("before anything is loaded", listOf("accept", "accept"), sent.map { it.url.pathSegments.last() })
        assertEquals("to the same offer", 1, sent.map { FakeAnonServer.bodyOf(it) }.toSet().size)
    }

    private fun waitForNoCalls() = waitFor { com.linute.linute.API.API_Methods.CLIENT.dispatcher.runningCallsCount() == 0 }

    @Test
    fun theQuestionGoesWhenItIsTooLate() {
        open()
        tap("Swap names")
        changed { copy(them = them.copy(revealed = true, user = AnonChatPerson.from(personJson()))) }
        assertFalse(isThere(swapNote))
        assertActions("Take my mask off")
        changed { copy(status = AnonChatStatus.ENDED) }
        assertActions()
    }

    @Test
    fun aLostAnswerThatWorkedIsFine() {
        open()
        tap("Take my mask off")
        chat.loses = { it.url.encodedPath.endsWith("/reveal") }
        answer("Mask off")
        waitForText("They can see it's you")
        waitFor { !isThere("Take your mask off?") }
        assertEquals(1, calls("POST", "reveal"))
    }

    @Test
    fun aFailureKeepsTheQuestion() {
        open()
        tap("Take my mask off")
        chat.fails = { it.url.encodedPath.endsWith("/reveal") }
        answer("Mask off")
        waitForText(rule.activity.getString(com.linute.linute.R.string.error_communicating_server))
        assertTrue(isThere("Take your mask off?") && isThere("🕵️ You're wearing a mask"))
        chat.fails = { false }
        answer("Mask off")
        waitForText("They can see it's you")
    }

    @Test
    fun theyEndedItMeanwhile() {
        open()
        tap("Swap names")
        chat.status = "ended"
        answer("Make the offer")
        waitForText("This chat ended.")
        waitFor { !isThere(swapNote) }
    }

    @Test
    fun endingAnOfferCanFail() {
        open("theirs")
        chat.fails = { request: Request -> request.method == "DELETE" }
        tap("Not now")
        waitForText(rule.activity.getString(com.linute.linute.R.string.error_communicating_server))
        assertTrue(isThere(asked))
        chat.fails = { false }
        chat.offer = "none" // they took it back
        tap("Not now")
        waitFor { !isThere(asked) }
        assertFalse(isThere(rule.activity.getString(com.linute.linute.R.string.error_communicating_server)))
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun withLargeLettersOnASmallPhone() {
        RuntimeEnvironment.setFontScale(2f)
        open("theirs")
        rule.onNodeWithText("Swap names").assertIsDisplayed()
        rule.onNodeWithText("Not now").assertIsDisplayed()
        tap("Swap names")
        rule.onNodeWithText("Masks off").assertIsDisplayed()
        answer("Cancel")
        rule.onNodeWithContentDescription("Send").assertIsDisplayed()
    }

    // When the app can't be sure

    private val mask = "🕵️ You're wearing a mask"
    private val box get() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText))

    private fun missed(offline: Boolean) {
        rule.runOnUiThread { AnonChats.store.change(AnonChats.store.state.value.session) { withMissedEvents(offline) } }
        rule.waitForIdle()
    }

    @Test
    fun aRevealThatMayHaveWorkedHoldsTheTextBox() {
        open()
        waitForText(mask)
        tap("Take my mask off")
        chat.loses = { it.url.encodedPath.endsWith("/reveal") }
        chat.fails = { it.method == "GET" }
        answer("Mask off")
        waitForText("Try again")
        answer("Keep it on")
        assertFalse("nobody knows", isThere(mask))
        box.assertIsNotEnabled()
        assertActions()

        chat.fails = { false }
        tap("Try again")
        waitForText("They can see it's you")
        box.assertIsEnabled()
    }

    @Test
    fun theAnswerOfTheRevealIsEnough() {
        open()
        waitForText(mask)
        tap("Take my mask off")
        chat.fails = { it.method == "GET" }
        answer("Mask off")
        waitForText("They can see it's you")
        box.assertIsEnabled()
        assertFalse(isThere(mask))
    }

    @Test
    fun anOlderEventDoesNotPutTheMaskBackOn() {
        open(meRevealed = true)
        waitForText("They can see it's you")
        changed { copy(me = me.copy(revealed = false), lastMessage = message("late", 59)) }
        assertTrue(isThere("They can see it's you"))
        assertFalse(isThere(mask))
    }

    @Test
    fun whatTheAppKnewIsNotShownAsSureWhenTheScreenOpens() {
        AnonChats.store.change(AnonChats.store.state.value.session) {
            withFeatureOn().withChat(AnonChat.from(chatJson().apply { getJSONObject("me").put("revealed", false) })!!)
                .withHistory(CHAT, null, AnonMessagePage(listOf(message("m1", 1)), false))
        }
        chat.fails = { true }
        show(meRevealed = true) // on my other phone
        waitForText("Try again")
        assertFalse(isThere(mask))
        box.assertIsNotEnabled()
    }

    @Test
    fun aLostConnectionLoadsTheChatAgain() {
        open()
        waitForText(mask)
        chat.meRevealed = true
        chat.fails = { true }
        missed(offline = true)
        waitForText("Try again")
        assertFalse(isThere(mask))
        chat.fails = { false }
        missed(offline = false)
        waitForText("They can see it's you")
    }

    @Test
    fun withoutAConnectionMyOfferLeavesItOpenWhoSeesMe() {
        open("mine")
        waitForText(mask)
        missed(offline = true)
        rule.waitForIdle()
        assertFalse(isThere(mask))
        box.assertIsNotEnabled()
        missed(offline = false)
        waitForText(mask)
        box.assertIsEnabled()
    }

    @Test
    fun aBlockThatMayHaveWorkedHoldsTheTextBox() {
        open()
        waitForText(mask)
        rule.onNodeWithContentDescription("More options").performClick()
        tap("Block")
        chat.loses = { it.url.encodedPath.endsWith("/block") }
        chat.fails = { it.method == "GET" }
        answer("Block")
        waitForText("Try again")
        answer("Cancel")
        box.assertIsNotEnabled()
        chat.fails = { false }
        tap("Try again")
        waitForText("This chat ended.")
        box.assertDoesNotExist()
    }

    // A call that is still on its way

    /** Holds the answer to [path] back until the latch opens. */
    private fun hold(method: String, path: String): CountDownLatch {
        val latch = CountDownLatch(1)
        val fake = server.answer
        server.answer = { request ->
            if (request.method == method && request.url.encodedPath.endsWith("/$path")) latch.await(20, TimeUnit.SECONDS)
            fake(request)
        }
        return latch
    }

    private val state get() = AnonChats.store.state.value

    private fun openAgain() {
        val loads = calls("GET", CHAT)
        rule.runOnUiThread { rule.activity.addFragmentToContainer(AnonChatFragment.newInstance(CHAT)) }
        waitFor { calls("GET", CHAT) > loads && calls("GET", "messages") > loads }
        waitForText(SECRET_TEXT)
    }

    @Test
    fun aSecondScreenWaitsForTheRevealOfTheFirst() {
        open()
        waitForText(mask)
        val latch = hold("POST", "reveal")
        tap("Take my mask off")
        answer("Mask off")
        waitFor { calls("POST", "reveal") == 1 }
        openAgain()
        assertFalse("the server's answer is from before the reveal", isThere(mask))
        box.assertIsNotEnabled()
        latch.countDown()
        waitForText("They can see it's you")
        box.assertIsEnabled()
    }

    @Test
    fun aRevealGoesOnWhenItsScreenIsClosed() {
        open()
        waitForText(mask)
        val latch = hold("POST", "reveal")
        tap("Take my mask off")
        answer("Mask off")
        waitFor { calls("POST", "reveal") == 1 }
        rule.runOnUiThread { rule.activity.supportFragmentManager.popBackStackImmediate() }
        openAgain()
        assertFalse(isThere(mask))
        box.assertIsNotEnabled()
        latch.countDown()
        waitForText("They can see it's you")
    }

    @Test
    fun aLostRevealIsClearedUpOnTheSecondScreen() {
        open()
        waitForText(mask)
        val latch = hold("POST", "reveal")
        tap("Take my mask off")
        answer("Mask off")
        waitFor { calls("POST", "reveal") == 1 }
        openAgain()
        chat.loses = { it.url.encodedPath.endsWith("/reveal") }
        chat.fails = { it.method == "GET" }
        latch.countDown()
        waitForText("Try again")
        assertFalse(isThere(mask))
        box.assertIsNotEnabled()
        chat.fails = { false }
        tap("Try again")
        waitForText("They can see it's you")
    }

    @Test
    fun noMaskComesOffWhileMyNoIsOnItsWay() {
        open("theirs")
        waitForText(mask)
        val latch = hold("DELETE", "reveal-offer")
        tap("Not now")
        waitFor { calls("DELETE", "reveal-offer") == 1 }
        assertActions()
        assertMenu(hasReveal = false)
        latch.countDown()
        waitFor { chat.offer == "none" }
        waitFor { state.isSureAbout(state.chat(CHAT)!!) }
    }

    @Test
    fun anOfferITookBackStaysAwayWhenAnOlderAnswerComesLate() {
        open("mine")
        val done = CountDownLatch(1)
        val late = CountDownLatch(1)
        val fake = server.answer
        server.answer = { request ->
            val reply = fake(request)
            if (request.url.encodedPath.endsWith("/read")) {
                done.countDown()
                late.await(20, TimeUnit.SECONDS)
            }
            reply
        }
        chat.add(messageJson("m2", 40)) // so that the app says it was read
        missed(offline = false)
        waitFor { done.count == 0L }

        tap("Take it back")
        waitForText("Swap names")
        late.countDown()
        waitForNoCalls()
        waitFor { state.chat(CHAT)!!.unread == 0 }
        rule.waitForIdle()
        assertActions("Take my mask off", "Swap names")
    }
}
