package com.linute.linute.AnonChat

import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import android.util.Log
import android.view.View
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.LinuteUser
import com.linute.linute.UtilsAndHelpers.Utils
import io.socket.client.Socket
import io.socket.emitter.Emitter
import io.socket.parser.Packet
import org.json.JSONObject
import org.junit.After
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
import org.robolectric.shadows.ShadowLog
import org.robolectric.util.ReflectionHelpers

/**
 * Uses the whole feature like a person would, with a server that even sends who the hidden person
 * is, and then looks for it everywhere it must not be.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w400dp-h800dp")
class AnonLeakTest {

    class Inbox : Fragment(R.layout.fragment_rooms) {
        override fun onViewCreated(view: View, savedInstanceState: Bundle?) = AnonInbox.attach(this, view)
    }

    private val server = FakeAnonServer()
    private val rule = createAndroidComposeRule<InboxHost>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(InboxHost.Known()).around(server).around(rule)

    @Before
    fun start() = AnonChatNotifications.init(server.context)

    @After
    fun stop() = TaptSocket.clear()

    private val chat = FakeAnonChat(server).apply {
        leaksPerson = true
        meRevealed = false
    }

    private val draft = "half a thought"
    private val sent = "something I said"
    private val asked = "something I asked"
    private val heard = "something I heard"

    /** Whom I wrote to. They aren't hidden, but that I wrote to them is. */
    private val friendId = "5c5c5c5c5c5c5c5c5c5c5c5c"
    private val friendName = "Wilhelmina"

    /** What belongs to a hidden person and may be nowhere at all. */
    private val person = listOf(SECRET_NAME, SECRET_PERSON)

    /** What the screen shows, and nothing else may keep. */
    private val contents = listOf(SECRET_TEXT, SECRET_ALIAS, draft, sent, asked, heard, friendId, friendName)

    private fun waitFor(step: String, what: () -> Boolean) = try {
        rule.waitUntil(10_000) {
            shadowOf(Looper.getMainLooper()).idle()
            what()
        }
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("Waited for $step. On the screen: ${texts()}", e)
    }

    /** All of it is made up by this test. */
    private fun texts() = rule.onAllNodes(SemanticsMatcher("says something") { node ->
        listOf(SemanticsProperties.Text, SemanticsProperties.EditableText, SemanticsProperties.ContentDescription).any { it in node.config }
    }).fetchSemanticsNodes().map { node ->
            val config = node.config
            val text = listOfNotNull(
                config.getOrNull(SemanticsProperties.Text)?.joinToString(),
                config.getOrNull(SemanticsProperties.EditableText)?.let { "typed: \"$it\"" },
                config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(),
            ).joinToString(" / ")
            if (SemanticsProperties.Disabled in config) "$text (off)" else text
        }

    private fun waitForText(text: String) = waitFor("\"$text\"") { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun openList() {
        rule.runOnUiThread { rule.activity.addFragmentToContainer(Inbox()) }
        waitFor("the inbox") { rule.onNodeWithText("Anonymous").isDisplayed() }
        rule.onNodeWithText("Anonymous").performClick()
        // A chat that only came as an event is in the list too, until the server's list is there
        waitFor("the list from the server") { rule.onAllNodesWithText(SECRET_ALIAS).fetchSemanticsNodes().size == 1 }
    }

    private fun openChat() {
        openList()
        rule.onNodeWithText(SECRET_ALIAS).performClick()
        waitForText("Say something...")
    }

    private fun send(text: String) {
        rule.onNode(hasSetTextAction()).performTextReplacement(text)
        // Send does nothing until the answer to the last message is there
        waitFor("Send to work") { rule.onAllNodes(hasContentDescription("Send") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Send").performClick()
    }

    /** An event, a push and a banner, with everything in them that the server should have left out. */
    private fun hear() {
        TaptSocket.clear()
        TaptSocket.initSocketConnection(server.context)
        rule.runOnUiThread { AnonChatLive.attach(rule.activity) }
        val socket: Socket = ReflectionHelpers.getField(TaptSocket.getInstance(), "mSocket")
        fun event(name: String, what: Any?) {
            socket.listeners(name).forEach { (it as Emitter.Listener).call(what) }
            // Not rule.waitForIdle(): without a Compose screen it first waits two seconds for one
            shadowOf(Looper.getMainLooper()).idle()
        }
        event(Socket.EVENT_CONNECT, null)
        waitFor("the chats after connecting") { AnonChats.store.state.value.chats.isNotEmpty() }
        val message = messageJson("heard", 2, text = heard)
        event("anon message", JSONObject().put("message", message).put("chat", hidden(chatJson(user = personJson(), last = message))))
        event("anon chat", chatJson("bbbbbbbbbbbbbbbbbbbbbbbb", "requested", user = personJson(), last = messageJson(text = heard)))
        event("anon chat", JSONObject().put("id", CHAT).put("date", heard))
        AnonChatNotifications.show(
            server.context, "tapt",
            mapOf(
                "chat" to "cccccccccccccccccccccccc", "message" to "🕵️ $SECRET_ALIAS: $heard",
                "ownerFullName" to SECRET_NAME, "ownerID" to SECRET_PERSON,
            ),
        )
    }

    private fun hidden(chat: JSONObject) = chat.apply { getJSONObject("me").put("revealed", false) }

    /** A request to someone, and one to anyone, both without an answer. */
    private fun ask() {
        chat.fails = { it.method == "POST" }
        val friend = LinuteUser().apply {
            updateUserInformation(JSONObject().put("id", friendId).put("firstName", friendName).put("allowsAnonChat", true))
        }
        for (open in listOf({ AnonAskFragment.open(rule.activity, friend) }, { AnonAskFragment.openRandom(rule.activity) })) {
            rule.runOnUiThread(open)
            waitForText("Say it with a mask on")
            rule.onNode(hasSetTextAction()).performTextReplacement(asked)
            rule.onNodeWithText("Send it").performClick()
            waitForText("Didn't send. Try again.")
            rule.runOnUiThread { rule.activity.supportFragmentManager.popBackStackImmediate() }
            shadowOf(Looper.getMainLooper()).idle()
        }
        chat.fails = { false }
    }

    /** An offer that is taken back, and a mask that stays on. */
    private fun playWithTheMask() {
        rule.onNodeWithText("Swap names").performClick()
        rule.onNodeWithText("Make the offer").performClick()
        waitForText("Take it back")
        rule.onNodeWithText("Take it back").performClick()
        waitForText("Swap names")
        rule.onNodeWithText("Take my mask off").performClick()
        rule.onNodeWithText("Keep it on").performClick()
        rule.waitForIdle()
    }

    /** All of it, and then a lost connection with [draft] left in the box. */
    private fun useIt() {
        hear()
        ask()
        openChat()
        playWithTheMask()
        send(sent)
        waitForText(sent)
        // The screen shows it before the server has it, and from here on the server gets nothing
        waitFor("the sent message to arrive") { AnonChats.store.state.value.histories[CHAT]!!.messages.any { it.text == sent } }
        chat.fails = { it.method == "POST" }
        send(draft)
        waitForText("Didn't send. Try again.")
        rule.waitForIdle()
    }

    private fun assertNothingOf(secrets: List<String>, where: String, text: String) {
        for (secret in secrets) assertFalse("$where has \"$secret\"", secret in text)
    }

    /** Both ways Android writes text. */
    private fun ByteArray.asText() = String(this, Charsets.UTF_8) + String(this, Charsets.UTF_16LE) +
        String(this, 1, maxOf(size - 1, 0), Charsets.UTF_16LE)

    private fun Bundle.bytes(): ByteArray {
        val parcel = Parcel.obtain()
        parcel.writeBundle(this)
        return parcel.marshall().also { parcel.recycle() }
    }

    /** Everything a node says, to a person or to TalkBack. */
    private fun SemanticsNode.says(): String = config.toString() + config.joinToString { "${it.value}" } + children.joinToString { it.says() }

    private fun screen() = rule.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().joinToString { it.says() }

    @Test
    fun theScreenAndTalkBackNeverSayWhoIsHidden() {
        openList()
        assertTrue("the check sees what is there", SECRET_ALIAS in screen())
        assertNothingOf(person, "the list", screen())

        rule.onNodeWithText(SECRET_ALIAS).performClick()
        waitForText("Say something...")
        assertTrue(SECRET_TEXT in screen())
        assertNothingOf(person, "the chat", screen())

        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithText("Block").performClick()
        rule.waitForIdle()
        assertNothingOf(person, "the question", screen())
    }

    @Test
    fun aHiddenPersonIsNotEvenInMemory() {
        openChat()
        assertNull(AnonChats.store.state.value.chat(CHAT)!!.them.user)
    }

    @Test
    fun theLogHasNothing() {
        ShadowLog.clear()
        useIt()
        server.reply(500, """{"error":"$SECRET_TEXT","user":"$SECRET_PERSON"}""")
        val tries = chat.said.size
        send(draft)
        // The first try left the same words on the screen. They go when the second one starts, and come back at its end.
        waitFor("the second try") { chat.said.size > tries }
        waitForText("Didn't send. Try again.")
        Log.w("Canary", "seen")
        val log = ShadowLog.getLogs().joinToString("\n") { "${it.tag} ${it.msg} ${it.throwable?.let(Log::getStackTraceString)}" }
        assertTrue("the check sees what is there", "Canary seen" in log)
        assertNothingOf(person + contents + CHAT, "the log", log)
    }

    @Test
    fun nothingIsWrittenToTheDisk() {
        useIt()
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        val files = server.context.dataDir.walk().filter { it.isFile }.toList()
        assertTrue("the check sees what is there", files.any { "userToken" in it.readBytes().asText() })
        for (file in files) {
            assertNothingOf(person + contents + CHAT, file.name, file.name + file.readBytes().asText())
        }
        assertNull("no HTTP cache", server.realClient.cache)
        assertTrue(server.requests.all { it.cacheControl.noStore })
    }

    @Test
    fun androidSavesTheIdOfTheChatAndNothingElse() {
        useIt()
        val saved = Bundle()
        rule.runOnUiThread { InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(rule.activity, saved) }
        val text = saved.bytes().asText()
        assertTrue("the check sees what is there", CHAT in text)
        assertNothingOf(person + contents, "the saved state", text)
    }

    @Test
    fun afterAndroidClosedTheAppEverythingIsLoadedAgain() {
        openChat()
        rule.onNode(hasSetTextAction()).performTextReplacement(draft)
        val fragments = rule.activity.supportFragmentManager
        rule.runOnUiThread {
            val old = fragments.fragments.single { it is AnonChatFragment }
            val state = fragments.saveFragmentInstanceState(old)
            val arguments = Bundle(old.arguments)
            fragments.popBackStackImmediate()
            AnonChats.store.clear()
            rule.activity.addFragmentToContainer(
                AnonChatFragment().apply {
                    this.arguments = arguments
                    setInitialSavedState(state)
                },
            )
        }
        waitForText(SECRET_TEXT)
        rule.onNodeWithText(draft).assertDoesNotExist()
    }

    @Test
    fun nothingIsShownOrSentOutsideOfTheScreen() {
        useIt()
        val manager = server.context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val only = manager.activeNotifications.single() // the push. The app makes none by itself.
        val says = only.notification.extras.run { keySet().joinToString { "${get(it)}" } }
        assertTrue(heard in says)
        assertNothingOf(person, "the notification", says + only.tag)
        assertNull("no other screen gets anything", shadowOf(rule.activity).nextStartedActivity)
        assertNull(shadowOf(server.context as android.app.Application).nextStartedService)
        val routes = server.requests.map { it.url.pathSegments[1] }.toSet()
        assertEquals("no error report, no analytics, no presence", setOf("anon-chats"), routes)
    }

    @Test
    fun aPhotoThatDoesNotLoadIsNotLoggedByItsAddress() {
        chat.revealed = true
        ShadowLog.clear()
        rule.runOnUiThread { rule.activity.addFragmentToContainer(AnonChatFragment.newInstance(CHAT)) }
        fun log() = ShadowLog.getLogs().joinToString("\n") { "${it.tag} ${it.msg} ${it.throwable?.let(Log::getStackTraceString)}" }
        waitFor("the failed picture in the log") { "Load failed" in log() }
        assertNothingOf(listOf(Utils.getImageUrlOfUser("face"), "face."), "the log", log())
    }

    @Test
    fun screenshotsAndTypingTellNobody() {
        useIt()
        val socket: Socket = ReflectionHelpers.getField(TaptSocket.getInstance(), "mSocket")
        val sent = ReflectionHelpers.getField<java.util.Queue<*>>(socket, "sendBuffer")
            .map { (it as Packet<*>).data.toString() }.toSet()
        assertEquals("only the question what is unread", setOf("[\"v9:badge\"]"), sent)
    }

    @Test
    fun signingOutClearsTheMemory() {
        useIt()
        server.reply(401, "{}") // as for anyone who is signed out
        rule.runOnUiThread { Utils.resetUserInformation(server.preferences) }
        waitFor("the chat to close") { rule.activity.supportFragmentManager.fragments.none { it is AnonChatFragment } }
        assertEquals(AnonChatState(session = AnonChats.store.state.value.session), AnonChats.store.state.value)
        assertNothingOf(person + contents, "the screen", screen())
        val manager = server.context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals(0, manager.activeNotifications.size)
    }
}
