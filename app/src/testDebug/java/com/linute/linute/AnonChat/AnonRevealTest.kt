package com.linute.linute.AnonChat

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import okhttp3.Request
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

    private fun open(offer: String = "none", revealed: Boolean = false, meRevealed: Boolean = false, status: String = "open") {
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
        assertEquals(0, calls("POST", "reveal-offer"))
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
        assertEquals(0, calls("POST", "reveal-offer") + calls("POST", "reveal"))
    }

    @Test
    fun twoOffersAtTheSameMomentAreAYesFromBoth() {
        open()
        tap("Swap names")
        chat.offer = "theirs" // it reached the server first, and no event has come yet
        answer("Make the offer")
        waitForText(SECRET_NAME)
        assertTrue(isThere("They can see it's you"))
        assertActions()
        assertFalse(isThere("You offered to swap names"))
        waitForText("You took your mask off 🎭")
        waitForText("$SECRET_NAME took their mask off 🎭")
    }

    @Test
    fun aNewOfferClosesTheQuestionAboutMine() {
        open()
        tap("Swap names")
        changed { copy(revealOffer = AnonRevealOffer.THEIRS) }
        assertFalse(isThere(swapNote))
        assertActions(asked, "Swap names", "Not now")
    }

    @Test
    fun anOfferTheyTookBackClosesTheQuestion() {
        open("theirs")
        tap("Swap names")
        changed { copy(revealOffer = AnonRevealOffer.NONE) }
        assertFalse(isThere(swapNote))
        assertEquals(0, calls("POST", "reveal-offer"))
    }

    @Test
    fun aYesThatComesTooLateDoesNotStayAsMyOffer() {
        open("theirs")
        tap("Swap names")
        chat.offer = "none" // taken back, and no event has come yet
        answer("Masks off")
        waitFor { calls("DELETE", "reveal-offer") == 1 }
        waitFor { !isThere(swapNote) }
        assertActions("Take my mask off", "Swap names")
        assertEquals("none", chat.offer)
        assertTrue(isThere("🕵️ You're wearing a mask"))
    }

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
}
