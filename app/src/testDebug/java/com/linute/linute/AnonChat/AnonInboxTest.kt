package com.linute.linute.AnonChat

import android.os.Looper
import android.view.View
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.AnonChat.FakeAnonServer.Reply
import com.linute.linute.R
import okhttp3.Request
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.util.concurrent.TimeUnit

/** The switch in the inbox and the list, in the inbox's own layout. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w400dp-h800dp")
class AnonInboxTest {

    /** The inbox's layout, without the named chats. */
    class Inbox : Fragment(R.layout.fragment_rooms) {
        override fun onViewCreated(view: View, savedInstanceState: android.os.Bundle?) = AnonInbox.attach(this, view)
    }

    private val server = FakeAnonServer().apply { answer = ::answer }
    private val rule = createAndroidComposeRule<InboxHost>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(InboxHost.Known()).around(server).around(rule)

    @Volatile
    private var chats = listOf<JSONObject>()

    private fun answer(request: Request): Reply {
        if (request.url.pathSegments.last() == "settings") return Reply(200, """{"direct":true,"random":true}""")
        val skip = request.url.queryParameter("skip")!!.toInt()
        val page = chats.drop(skip).take(20)
        return Reply(200, listJson(*page.toTypedArray(), skip = skip, total = chats.size).toString())
    }

    private fun lists() = server.requests.filter { it.url.pathSegments.last() == "anon-chats" }

    @Before
    fun open() = rule.runOnUiThread { rule.activity.addFragmentToContainer(Inbox()) }

    private fun view(id: Int): View = rule.activity.findViewById(id)

    private fun waitFor(what: () -> Boolean) = try {
        rule.waitUntil(10_000) {
            // While the spinner turns, nothing else runs what the network posted to the main thread
            shadowOf(Looper.getMainLooper()).idle()
            what()
        }
    } catch (e: ComposeTimeoutException) {
        // closesWithAMessageForABannedAccount did this once in a full run, and nobody knows why yet
        val state = AnonChats.store.state.value
        throw AssertionError(
            "feature ${state.feature}, ended ${state.ends} times, toast ${ShadowToast.getLatestToast() != null}, " +
                "tabs ${view(R.id.anon_tabs).visibility}, list ${view(R.id.anon_list).visibility}, " +
                "calls ${server.requests.map { it.url.encodedPath }}",
            e,
        )
    }

    private fun waitForText(text: String) =
        waitFor { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    /** Not just composed: the switch is made before the server says that there is anything to show. */
    private fun waitForTabs() = waitFor { rule.onNodeWithText("Anonymous").isDisplayed() }

    private fun openList() {
        waitForTabs()
        rule.onNodeWithText("Anonymous").performClick()
    }

    private fun comeBack() {
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    }

    @Test
    fun theInboxStaysAsItIsWhenTheServerDoesNotHaveIt() {
        server.answer = { FakeAnonServer.OFF }
        AnonChats.store.clear()
        comeBack()
        waitFor { AnonChats.store.state.value.feature == AnonChatFeature.OFF }
        rule.waitForIdle()
        assertEquals(View.GONE, view(R.id.anon_tabs).visibility)
        assertEquals(View.GONE, view(R.id.anon_list).visibility)
        assertEquals(View.VISIBLE, view(R.id.rooms_messages).visibility)
        assertEquals("right below the toolbar", view(R.id.rooms_toolbar).bottom, view(R.id.rooms_messages).top)
    }

    @Test
    fun theSwitchShowsOneListAtATime() {
        chats = listOf(chatJson())
        waitForText("Messages")
        rule.onNodeWithText("Messages").assertIsSelected()
        assertEquals("nothing is loaded before it is asked for", 0, lists().size)

        openList()
        waitForText(SECRET_ALIAS)
        assertEquals("so TalkBack doesn't find the list underneath", View.GONE, view(R.id.rooms_messages).visibility)
        rule.onNodeWithText("Messages").performClick()
        rule.waitForIdle()
        assertEquals(View.VISIBLE, view(R.id.rooms_messages).visibility)
        assertEquals(View.GONE, view(R.id.anon_list).visibility)
    }

    @Test
    fun groupsAndSummaries() {
        chats = listOf(
            chatJson("1", status = "requested"),
            chatJson("2", status = "requested", role = "starter", last = messageJson(text = "my own request")),
            chatJson("3", status = "ended", last = messageJson(text = "the last word")),
            chatJson("4", last = messageJson(text = "how are you")),
        )
        openList()
        waitForText("Requests")
        rule.onNodeWithText("Chats").assertIsDisplayed()
        rule.onNodeWithText(SECRET_TEXT).assertIsDisplayed()
        rule.onNodeWithText("Waiting for an answer").assertIsDisplayed()
        rule.onNodeWithText("This chat ended.").assertIsDisplayed()
        rule.onNodeWithText("how are you").assertIsDisplayed()
        rule.onNodeWithText("my own request").assertDoesNotExist()
        rule.onNodeWithText("the last word").assertDoesNotExist()
    }

    @Test
    fun talkBackHearsWhoIsHidden() {
        chats = listOf(chatJson("1"), chatJson("2", revealed = true, user = personJson()))
        openList()
        waitForText(SECRET_NAME)
        rule.onNodeWithContentDescription("Hidden, $SECRET_ALIAS", substring = true).assertIsDisplayed()
        rule.onNodeWithContentDescription(SECRET_NAME, substring = true).assertIsDisplayed()
        rule.onNode(hasContentDescription("Hidden, $SECRET_NAME", substring = true)).assertDoesNotExist()
    }

    @Test
    fun empty() {
        openList()
        waitForText("No secrets here yet")
        rule.onNodeWithText("Message someone anonymously from their profile, or meet someone random.").assertIsDisplayed()
    }

    @Test
    fun loadingCanFailAndBeTriedAgain() {
        chats = listOf(chatJson())
        waitForTabs()
        server.answer = { null }
        openList()
        waitForText("Couldn't load your chats. Try again.")
        rule.onNodeWithText("No secrets here yet").assertDoesNotExist()
        server.answer = ::answer
        rule.onNodeWithText("Try again").performClick()
        waitForText(SECRET_ALIAS)
        rule.onNodeWithText("Couldn't load your chats. Try again.").assertDoesNotExist()
    }

    @Test
    fun morePagesLoadAtTheEnd() {
        chats = List(45) { chatJson("c%02d".format(it), last = messageJson(minute = 59 - it, text = "text $it")) }
        openList()
        waitForText("text 0")
        assertEquals("only what is asked for", 1, lists().size)
        waitFor {
            rule.onNode(hasScrollToNodeAction()).performTouchInput { swipeUp() }
            rule.onAllNodesWithText("text 44").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(listOf("0", "20", "40"), lists().map { it.url.queryParameter("skip") })
    }

    @Test
    fun loadsAgainWhenTheAppComesBack() {
        chats = listOf(chatJson("1"), chatJson("2", last = messageJson(text = "left on my other phone")))
        openList()
        waitForText("left on my other phone")
        chats = chats.take(1)
        comeBack()
        waitFor { rule.onAllNodesWithText("left on my other phone").fetchSemanticsNodes().isEmpty() }
        assertEquals(2, lists().size)
    }

    @Test
    fun closesQuietlyWhenTheFeatureIsSwitchedOff() {
        openList()
        waitForText("No secrets here yet")
        server.answer = { FakeAnonServer.OFF }
        comeBack()
        waitFor { view(R.id.anon_tabs).visibility == View.GONE }
        rule.waitForIdle()
        assertEquals(View.GONE, view(R.id.anon_list).visibility)
        assertEquals(View.VISIBLE, view(R.id.rooms_messages).visibility)
        assertNull(ShadowToast.getLatestToast())
    }

    @Test
    fun closesWithAMessageForABannedAccount() {
        openList()
        waitForText("No secrets here yet")
        server.reply(403, "{}")
        comeBack()
        waitFor { view(R.id.anon_tabs).visibility == View.GONE && ShadowToast.getLatestToast() != null }
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("Error communicating with server."))
    }

    @Test
    fun isGoneAfterSigningOut() {
        chats = listOf(chatJson())
        openList()
        waitForText(SECRET_ALIAS)
        rule.runOnUiThread { AnonChats.signedOut() }
        rule.waitForIdle()
        assertEquals(View.GONE, view(R.id.anon_list).visibility)
        rule.onNodeWithText(SECRET_ALIAS).assertDoesNotExist()
    }

    @Test
    fun theRecentAppsDoNotShowTheAnonymousPart() {
        chats = listOf(chatJson())
        waitForText("Messages")
        rule.waitForIdle()
        assertTrue(rule.activity.isInRecents)
        openList()
        waitForText(SECRET_ALIAS)
        assertFalse(rule.activity.isInRecents)
        rule.onNodeWithText("Messages").performClick()
        rule.waitForIdle()
        assertTrue(rule.activity.isInRecents)
    }
}
