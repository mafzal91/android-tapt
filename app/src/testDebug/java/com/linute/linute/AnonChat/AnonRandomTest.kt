package com.linute.linute.AnonChat

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.AnonChat.FakeAnonServer.Reply
import okhttp3.Request
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Meeting someone random, from the button in the list on. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w400dp-h800dp")
class AnonRandomTest {

    private val server = FakeAnonServer().apply { answer = ::answer }
    private val rule = createAndroidComposeRule<InboxHost>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(InboxHost.Known()).around(server).around(rule)

    private val text = "hello stranger"

    @Volatile private var inPool = true
    @Volatile private var messages = listOf<JSONObject>()
    @Volatile private var chats = listOf<JSONObject>()
    @Volatile private var onAsk: () -> Reply? = { arrive(); Reply(201, chats.first().toString()) }
    @Volatile private var onSave: () -> Reply? = { inPool = true; settings() }

    private fun arrive() {
        chats = listOf(random(CHAT, text))
    }

    private fun random(id: String, said: String) =
        chatJson(id, "requested", "starter", last = messageJson("q", from = "me", text = said)).put("kind", "random")
            .apply { getJSONObject("me").put("revealed", false) }

    private fun settings() = Reply(200, """{"direct":false,"random":$inPool}""")

    private fun refuse(status: Int, code: String) = Reply(status, """{"code":"$code","error":"$SECRET_TEXT"}""")

    private fun answer(request: Request): Reply? {
        val path = request.url.pathSegments.drop(1)
        return when {
            path.last() == "settings" -> if (request.method == "PUT") onSave() else settings()
            path.last() == "messages" -> Reply(200, """{"hasMore":false,"limit":50,"messages":$messages}""")
            path.size > 1 -> Reply(200, chats.first().toString())
            request.method == "POST" -> if (inPool) onAsk() else refuse(403, "NOT_IN_POOL")
            else -> {
                val skip = request.url.queryParameter("skip")!!.toInt()
                Reply(200, listJson(*chats.drop(skip).take(20).toTypedArray(), skip = skip, total = chats.size).toString())
            }
        }
    }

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

    private fun assertDraft() = rule.onNode(hasSetTextAction() and hasText(text)).assertExists()

    private val asks get() = server.requests.filter { it.method == "POST" && it.url.pathSegments.last() == "anon-chats" }
    private val isInChat get() = rule.activity.supportFragmentManager.fragments.any { it is AnonChatFragment }

    @Before
    fun open() {
        rule.runOnUiThread { rule.activity.addFragmentToContainer(AnonInboxTest.Inbox()) }
        waitFor { rule.onNodeWithText("Anonymous").isDisplayed() }
        tap("Anonymous")
        waitForText("Meet someone random")
        tap("Meet someone random")
        waitForText("Say it with a mask on")
        rule.onNode(hasSetTextAction()).performTextReplacement(text)
        rule.waitForIdle()
    }

    @Test
    fun itSaysThatBothAreHiddenAndSendsNoName() {
        assertTrue(isThere("You'll both wear a mask. Your match has to say yes first."))
        tap("Send it")
        waitFor { isInChat }
        val body = JSONObject(FakeAnonServer.bodyOf(asks.single()))
        assertEquals(setOf("random", "text"), body.keys().asSequence().toSet())
        assertEquals(true, body.get("random"))
        waitForText("Sent. If they say yes, you can keep talking.")
    }

    @Test
    fun whoeverIsNotInThePoolCanJoinIt() {
        inPool = false
        tap("Send it")
        waitForText("You're not in the mix yet")
        assertTrue(isThere("Turn on random matches first. Then other people can find you too."))
        assertDraft()

        onSave = { null }
        tap("Count me in")
        waitForText("That didn't stick. Try again.")
        assertTrue(isThere("Count me in"))

        onSave = { inPool = true; null } // saved, but the answer got lost
        tap("Count me in")
        waitFor { !isThere("Count me in") }
        val saved = server.requests.last { it.method == "PUT" }
        assertEquals("the other switch stays as it is", """{"random":true}""", FakeAnonServer.bodyOf(saved))
        assertDraft()
        assertEquals("nothing is sent before they say so", 1, asks.size)

        tap("Send it")
        waitFor { isInChat }
    }

    @Test
    fun nobodyIsAround() {
        onAsk = { refuse(409, "NO_ONE_AROUND") }
        tap("Send it")
        waitForText("Nobody's around right now. Try again later.")
        assertDraft()
    }

    @Test
    fun aLostAnswerLooksForTheChatFirst() {
        onAsk = { arrive(); null }
        tap("Send it")
        waitFor { isInChat }
        assertEquals(1, asks.size)
    }

    @Test
    fun anotherChatIsNotTakenForIt() {
        chats = listOf(random("1", "something else"), chatJson("2", "requested", "starter", last = messageJson(from = "me", text = text)))
        onAsk = { null }
        tap("Send it")
        waitForText("Didn't send. Try again.")
        assertFalse(isInChat)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun withLargeLettersOnASmallPhone() {
        RuntimeEnvironment.setFontScale(2f)
        rule.waitForIdle()
        inPool = false
        rule.onNodeWithText("Send it").performScrollTo().performClick()
        waitForText("Count me in")
        rule.onNodeWithText("Count me in").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Send it").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aLostRequestThatWasAlreadyAnsweredIsFound() {
        onAsk = {
            chats = listOf(random(CHAT, text).put("status", "open").put("lastMessage", messageJson("a", 3, text = "hey you")))
            null
        }
        messages = listOf(messageJson("a", 3, text = "hey you"), messageJson("q", from = "me", text = text))
        tap("Send it")
        waitFor { isInChat }
    }

    @Test
    fun aRequestThatArrivesAfterTheAppLookedIsNotSentTwice() {
        onAsk = { null }
        tap("Send it")
        waitForText("Didn't send. Try again.")
        arrive()
        tap("Send it")
        waitFor { isInChat }
        assertEquals(1, asks.size)
    }

    /** One that the app hasn't seen: 20 newer chats are before it in the list. */
    private fun withAnOldOneFurtherDown() {
        chats = (1..20).map { chatJson("n$it", last = messageJson(minute = 30)) } +
            random("old", text).put("date", "2026-12-20T09:00:00.000Z")
    }

    @Test
    fun anOldRequestWithTheSameWordsIsNotTakenForIt() {
        withAnOldOneFurtherDown()
        onAsk = { null }
        tap("Send it")
        waitForText("Didn't send. Try again.")
        assertFalse(isInChat)
        tap("Send it")
        waitFor { asks.size == 2 }
        waitForText("Didn't send. Try again.")
        assertFalse(isInChat)
    }

    @Test
    fun theNewOneIsFoundBesideAnOldOneWithTheSameWords() {
        withAnOldOneFurtherDown()
        onAsk = { chats = listOf(random(CHAT, text).put("date", "2026-12-26T23:00:00.000Z")) + chats; null }
        tap("Send it")
        waitFor { isInChat }
        val open = rule.activity.supportFragmentManager.fragments.filterIsInstance<AnonChatFragment>().single()
        assertEquals(CHAT, open.chat)
    }
}
