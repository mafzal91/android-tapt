package com.linute.linute.AnonChat

import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import android.util.Log
import android.view.View
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.isDisplayed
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
import com.linute.linute.UtilsAndHelpers.Utils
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
import org.robolectric.shadows.ShadowLog

/**
 * Uses the list and a chat like a person would, with a server that even sends who the hidden person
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

    private val chat = FakeAnonChat(server).apply { leaksPerson = true }

    private val draft = "half a thought"
    private val sent = "something I said"

    /** What belongs to a hidden person and may be nowhere at all. */
    private val person = listOf(SECRET_NAME, SECRET_PERSON)

    /** What the screen shows, and nothing else may keep. */
    private val contents = listOf(SECRET_TEXT, SECRET_ALIAS, draft, sent)

    private fun waitFor(what: () -> Boolean) = rule.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idle()
        what()
    }

    private fun waitForText(text: String) = waitFor { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun openList() {
        rule.runOnUiThread { rule.activity.addFragmentToContainer(Inbox()) }
        waitFor { rule.onNodeWithText("Anonymous").isDisplayed() }
        rule.onNodeWithText("Anonymous").performClick()
        waitForText(SECRET_ALIAS)
    }

    private fun openChat() {
        openList()
        rule.onNodeWithText(SECRET_ALIAS).performClick()
        waitForText("Say something...")
    }

    private fun send(text: String) {
        rule.onNode(hasSetTextAction()).performTextReplacement(text)
        rule.onNodeWithContentDescription("Send").performClick()
    }

    /** Sending, a server error, a lost connection and a report, with [draft] left in the box. */
    private fun useIt() {
        openChat()
        send(sent)
        waitForText(sent)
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
        send(draft)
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
        assertEquals(0, shadowOf(manager).allNotifications.size)
        assertNull("no other screen gets anything", shadowOf(rule.activity).nextStartedActivity)
        assertNull(shadowOf(server.context as android.app.Application).nextStartedService)
        val routes = server.requests.map { it.url.pathSegments[1] }.toSet()
        assertEquals("no error report, no analytics, no presence", setOf("anon-chats"), routes)
    }

    @Test
    fun signingOutClearsTheMemory() {
        useIt()
        server.reply(401, "{}") // as for anyone who is signed out
        rule.runOnUiThread { Utils.resetUserInformation(server.preferences) }
        waitFor { rule.activity.supportFragmentManager.fragments.none { it is AnonChatFragment } }
        assertEquals(AnonChatState(session = AnonChats.store.state.value.session), AnonChats.store.state.value)
        assertNothingOf(person + contents, "the screen", screen())
    }
}
