package com.linute.linute.AnonChat

import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.linute.linute.AnonChat.FakeAnonServer.Reply
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.LinuteUser
import com.linute.linute.UtilsAndHelpers.VideoClasses.SingleVideoPlaybackManager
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowToast

/** The button on a profile, and the first message. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w400dp-h800dp")
class AnonAskTest {

    private val server = FakeAnonServer().apply { answer = ::answer }
    private val rule = createAndroidComposeRule<InboxHost>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(InboxHost.Known()).around(server).around(rule)

    private val text = "you looked great today"

    /** What the server says to a request. Null loses the answer. */
    @Volatile private var onAsk: (Request) -> Reply? = { arrive(); Reply(201, asked().toString()) }
    @Volatile private var chats = listOf<JSONObject>()
    @Volatile private var listFails = false
    @Volatile private var profile = JSONObject().put("id", SECRET_PERSON).put("firstName", "Jo").put("lastName", "Doe")
        .put("allowsAnonChat", true)

    private fun asked(id: String = CHAT, said: String = text) = chatJson(
        id, "requested", "starter", revealed = true, user = personJson(), last = messageJson("q", from = "me", text = said),
    ).apply { getJSONObject("me").put("revealed", false) }

    private fun arrive() {
        chats = listOf(asked()) + chats
    }

    private fun refuse(status: Int, code: String) = Reply(status, """{"code":"$code","error":"$SECRET_TEXT"}""")

    private fun answer(request: Request): Reply? {
        val path = request.url.pathSegments.drop(1)
        return when {
            path.first() == "users" -> Reply(200, profile.toString())
            path.first() != "anon-chats" -> Reply(200, """{"skip":0,"events":[]}""")
            path.last() == "settings" -> Reply(200, """{"direct":true,"random":true}""")
            path.last() == "messages" -> Reply(200, """{"hasMore":false,"limit":50,"messages":[]}""")
            path.size > 1 -> Reply(200, chats.first { it.getString("id") == path[1] }.toString())
            request.method == "POST" -> onAsk(request)
            listFails -> null
            else -> {
                // Two a page, so finding a chat can take more than one
                val skip = request.url.queryParameter("skip")!!.toInt()
                Reply(200, listJson(*chats.drop(skip).take(2).toTypedArray(), skip = skip, limit = 2, total = chats.size).toString())
            }
        }
    }

    private fun waitFor(what: () -> Boolean) = rule.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idle()
        what()
    }

    private fun isThere(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitForText(text: String) = waitFor { isThere(text) }

    private val asks get() = server.requests.filter { it.method == "POST" && it.url.pathSegments.last() == "anon-chats" }

    private inline fun <reified T> shown() = rule.activity.supportFragmentManager.fragments.any { it is T }

    private fun user() = LinuteUser().apply { updateUserInformation(profile) }

    private fun turnOn() = AnonChats.store.change(AnonChats.store.state.value.session) { withFeatureOn() }

    private fun open() {
        turnOn()
        rule.runOnUiThread { AnonAskFragment.open(rule.activity, user()) }
        waitForText("Say it with a mask on")
    }

    private fun write(what: String = text) {
        rule.onNode(hasSetTextAction()).performTextReplacement(what)
        rule.waitForIdle()
    }

    private fun send() {
        rule.onNodeWithText("Send it").performClick()
        rule.waitForIdle()
    }

    private fun assertDraft(what: String = text) = rule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasText(what)).assertExists()

    @Test
    @Config(qualifiers = "w320dp-h570dp", fontScale = 2f)
    fun largeTextOnASmallPhone() {
        open()
        rule.onNodeWithText("Jo sees your message, not your name. They have to say yes before you can say more.").assertIsDisplayed()
        write()
        rule.onNodeWithText("Send it").performScrollTo().assertIsDisplayed().performClick()
        waitFor { asks.size == 1 }
    }

    @Test
    fun itSaysWhoSeesWhatBeforeAnythingIsSent() {
        open()
        rule.onNodeWithText("Jo sees your message, not your name. They have to say yes before you can say more.").assertExists()
        rule.onNodeWithText("What's on your mind?").assertExists()
        rule.onNodeWithText("Send it").assertIsNotEnabled()
        assertTrue(asks.isEmpty())
    }

    @Test
    fun aRequestGoesToTheChat() {
        open()
        write("  $text ")
        send()
        waitFor { shown<AnonChatFragment>() }
        val body = JSONObject(FakeAnonServer.bodyOf(asks.single()))
        assertEquals(setOf("user", "text"), body.keys().asSequence().toSet())
        assertEquals(SECRET_PERSON, body.getString("user"))
        assertEquals(text, body.getString("text"))
        assertEquals("Sent. Now we wait...", ShadowToast.getTextOfLatestToast())
        rule.runOnUiThread { rule.activity.supportFragmentManager.popBackStackImmediate() }
        assertFalse("the way back doesn't lead here", shown<AnonAskFragment>())
    }

    @Test
    fun theLimitCountsLikeTheServer() {
        open()
        write("🎭".repeat(250))
        rule.onNodeWithText("Send it").assertIsEnabled()
        write("🎭".repeat(250) + "a")
        rule.onNodeWithText("Send it").assertIsNotEnabled()
        waitForText("That's a bit much. Trim it down.")
        write("   ")
        rule.onNodeWithText("Send it").assertIsNotEnabled()
    }

    @Test
    fun aRefusalSaysSoAndKeepsTheText() {
        open()
        write()
        for ((reply, words) in listOf(
            refuse(403, "NOT_AVAILABLE") to "They're not up for anonymous chats right now.",
            refuse(429, "SLOW_DOWN") to "Easy there. Give it some time and try again later.",
            refuse(400, "INVALID_REQUEST") to "Didn't send. Try again.",
        )) {
            onAsk = { reply }
            send()
            waitForText(words)
            assertDraft()
            assertFalse(isThere(SECRET_TEXT))
        }
    }

    @Test
    fun aChatThatIsThereAlreadyIsFoundAndOpened() {
        val other = { id: String -> chatJson(id, "ended", revealed = true, user = personJson()) }
        chats = listOf(other("1"), chatJson("2"), other("3"), asked("4", "hello"))
        onAsk = { refuse(409, "ALREADY_CHATTING") }
        open()
        write()
        send()
        waitFor { shown<AnonChatFragment>() }
        assertEquals("4", rule.activity.supportFragmentManager.fragments.filterIsInstance<AnonChatFragment>().single().chat)
        rule.runOnUiThread { rule.activity.supportFragmentManager.popBackStackImmediate() }
        waitForText("You two already have a chat going.")
        assertDraft()
    }

    @Test
    fun ifItIsNotFoundTheWordsAreAllThereIs() {
        chats = listOf(chatJson("2"))
        onAsk = { refuse(409, "ALREADY_CHATTING") }
        open()
        write()
        send()
        waitForText("You two already have a chat going.")
        assertFalse(shown<AnonChatFragment>())
    }

    @Test
    fun aLostAnswerOfARequestThatArrivedOpensTheChat() {
        onAsk = { arrive(); null }
        open()
        write()
        send()
        waitFor { shown<AnonChatFragment>() }
        assertEquals("never sent again by itself", 1, asks.size)
    }

    @Test
    fun withoutAnyAnswerItLooksBeforeItSendsAgain() {
        onAsk = { arrive(); listFails = true; null }
        open()
        write()
        send()
        waitForText("Didn't send. Try again.")
        assertDraft()
        send()
        waitForText("Didn't send. Try again.")
        assertEquals("still nothing to go by", 1, asks.size)
        listFails = false
        send()
        waitFor { shown<AnonChatFragment>() }
        assertEquals(1, asks.size)
    }

    @Test
    fun aRequestThatNeverArrivedCanBeSentAgain() {
        // An earlier one to the same person must not be taken for this one
        chats = listOf(asked("1", "hello"), chatJson("2", "ended", "starter", true, personJson(), messageJson(from = "me", text = text)))
        onAsk = { null }
        open()
        write()
        send()
        waitForText("Didn't send. Try again.")
        onAsk = { arrive(); Reply(201, asked().toString()) }
        send()
        waitFor { shown<AnonChatFragment>() }
        assertEquals(2, asks.size)
    }

    @Test
    fun theFeatureGoesAway() {
        open()
        write()
        onAsk = { FakeAnonServer.OFF }
        send()
        waitFor { !shown<AnonAskFragment>() }
        assertFalse(shown<AnonChatFragment>())
    }

    @Test
    fun androidSavesNothingOfIt() {
        open()
        write()
        val saved = Bundle()
        rule.runOnUiThread { InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(rule.activity, saved) }
        val parcel = android.os.Parcel.obtain().apply { writeBundle(saved) }
        val bytes = parcel.marshall()
        val all = String(bytes, Charsets.UTF_8) + String(bytes, Charsets.UTF_16LE) + String(bytes, 1, bytes.size - 1, Charsets.UTF_16LE)
        assertTrue("the check sees what is there", "AnonAskFragment" in all)
        for (secret in listOf(SECRET_PERSON, "Jo", text)) assertFalse(secret, secret in all)
    }

    @Test
    fun madeAgainByAndroidItCloses() {
        turnOn()
        rule.runOnUiThread { rule.activity.addFragmentToContainer(AnonAskFragment()) }
        waitFor { !shown<AnonAskFragment>() }
    }

    @Test
    fun nothingIsLogged() {
        open()
        ShadowLog.clear()
        write()
        onAsk = { null }
        send()
        waitForText("Didn't send. Try again.")
        val log = ShadowLog.getLogs().joinToString { "${it.tag} ${it.msg} ${it.throwable}" }
        for (secret in listOf(SECRET_PERSON, text, SECRET_TEXT)) assertFalse(secret, secret in log)
    }

    // The profile

    private fun openProfile(): Button? {
        server.preferences.edit().putString("userID", "me").commit()
        SingleVideoPlaybackManager.initManager(server.context)
        rule.runOnUiThread {
            rule.activity.addFragmentToContainer(TaptUserProfileFragment.newInstance("Jo Doe", profile.getString("id")))
        }
        waitFor { rule.activity.findViewById<Button>(R.id.button)?.text.toString() in listOf("follow", "Edit profile") }
        return rule.activity.findViewById(R.id.anon_message)
    }

    private fun optionList() = (ShadowDialog.getLatestDialog() as AlertDialog).listView

    private fun options(): List<String> {
        rule.runOnUiThread { rule.activity.findViewById<View>(R.id.more).performClick() }
        rule.waitForIdle()
        return optionList().run { (0 until adapter.count).map { adapter.getItem(it).toString() } }
    }

    @Test
    fun theProfileHasAButtonAndAnOption() {
        turnOn()
        val button = openProfile()!!
        assertEquals(View.VISIBLE, button.visibility)
        assertEquals("Message anonymously", button.text.toString())
        assertEquals(listOf("Block user", "Report", "Get post notifications", "Message anonymously"), options())
        rule.runOnUiThread { shadowOf(optionList()).performItemClick(3) }
        waitForText("Say it with a mask on")
        assertTrue(isThere("Jo sees your message, not your name. They have to say yes before you can say more."))
    }

    @Test
    fun theButtonComesAndGoesWithTheFeature() {
        val button = openProfile()!!
        assertEquals(View.GONE, button.visibility)
        assertEquals(3, options().size)
        turnOn()
        waitFor { rule.activity.findViewById<View>(R.id.anon_message)?.visibility == View.VISIBLE }
        rule.runOnUiThread { rule.activity.findViewById<View>(R.id.anon_message).performClick() }
        waitForText("Say it with a mask on")
    }

    @Test
    fun theButtonGoesWhenTheFeatureGoesAway() {
        turnOn()
        assertEquals(View.VISIBLE, openProfile()!!.visibility)
        AnonChats.store.change(AnonChats.store.state.value.session) { withFeatureOff() }
        waitFor { rule.activity.findViewById<View>(R.id.anon_message)?.visibility == View.GONE }
        assertEquals(3, options().size)
    }

    @Test
    fun anOptionThatIsStillOnTheScreenOpensNothing() {
        turnOn()
        openProfile()
        assertEquals(4, options().size)
        AnonChats.store.change(AnonChats.store.state.value.session) { withFeatureOff() }
        rule.runOnUiThread { shadowOf(optionList()).performItemClick(3) }
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(shown<AnonAskFragment>())
    }

    @Test
    fun nothingIsSentWhenTheListCannotBeLoadedFirst() {
        listFails = true
        open()
        write()
        send()
        waitForText("Didn't send. Try again.")
        assertDraft()
        assertEquals("a lost answer could not be cleared up", 0, asks.size)
        listFails = false
        send()
        waitFor { shown<AnonChatFragment>() }
        assertEquals(1, asks.size)
    }

    @Test
    fun noButtonForSomeoneWhoDoesNotWantIt() {
        turnOn()
        profile.remove("allowsAnonChat") // what an older server sends
        assertEquals(View.GONE, openProfile()!!.visibility)
        assertEquals(3, options().size)
    }

    @Test
    fun noButtonForMeOrSomeoneIBlocked() {
        turnOn()
        assertTrue(AnonAskFragment.canAsk(user(), "me"))
        assertFalse(AnonAskFragment.canAsk(user(), SECRET_PERSON))
        assertFalse(AnonAskFragment.canAsk(user().apply { isBlocked = true }, "me"))
        assertFalse(AnonAskFragment.canAsk(LinuteUser(), "me"))
        assertNull(LinuteUser().userID)
    }

    @Test
    fun aChatThatStartedWhileTheAppWasAwayOpensOnTheWayBack() {
        val go = java.util.concurrent.CountDownLatch(1)
        onAsk = { go.await(10, java.util.concurrent.TimeUnit.SECONDS); arrive(); Reply(201, asked().toString()) }
        open()
        write()
        send()
        waitFor { asks.size == 1 }
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        go.countDown()
        waitFor { AnonChats.store.state.value.chat(CHAT) != null }
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        waitFor { shown<AnonChatFragment>() }
    }

    @Test
    fun aScreenOpenedWhileItIsSentStays() {
        val go = java.util.concurrent.CountDownLatch(1)
        onAsk = { go.await(10, java.util.concurrent.TimeUnit.SECONDS); arrive(); Reply(201, asked().toString()) }
        open()
        write()
        send()
        waitFor { asks.size == 1 }
        val other = androidx.fragment.app.Fragment()
        rule.runOnUiThread { rule.activity.addFragmentToContainer(other) }
        rule.waitForIdle()
        go.countDown()
        waitFor { AnonChats.store.state.value.chat(CHAT) != null }
        repeat(5) { Thread.sleep(20); shadowOf(Looper.getMainLooper()).idle() }
        assertTrue(other.isResumed)
        assertFalse(shown<AnonChatFragment>())
    }

    @Test
    fun theRecentAppsDoNotShowTheDraftOrTheChatAfterIt() {
        assertTrue(rule.activity.isInRecents)
        open()
        assertFalse(rule.activity.isInRecents)
        write()
        send()
        waitFor { shown<AnonChatFragment>() }
        rule.waitForIdle()
        assertFalse("one took the place of the other", rule.activity.isInRecents)
        rule.runOnUiThread { rule.activity.supportFragmentManager.popBackStackImmediate() }
        rule.waitForIdle()
        assertTrue(rule.activity.isInRecents)
    }
}
