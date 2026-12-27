package com.linute.linute.AnonChat

import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.AnonChat.FakeAnonServer.Reply
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.CustomSnackbar
import com.linute.linute.UtilsAndHelpers.Utils
import io.socket.client.Socket
import io.socket.emitter.Emitter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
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

/** The socket's events, the banner, the dot and a tap on a notification. The socket never connects. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w400dp-h800dp")
class AnonChatLiveTest {

    private val server = FakeAnonServer()
    private val rule = createAndroidComposeRule<InboxHost>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(InboxHost.Known()).around(server).around(rule)

    private val chat = FakeAnonChat(server)
    private val store get() = AnonChats.store.state.value
    private val counter = NotificationsCounterSingleton.getInstance()
    private val socket: Socket get() = ReflectionHelpers.getField(TaptSocket.getInstance(), "mSocket")

    /** What the app asked the server to count again. */
    private val badges: Int
        get() = ReflectionHelpers.getField<java.util.Queue<*>>(socket, "sendBuffer").size

    @Before
    fun start() {
        TaptSocket.clear()
        TaptSocket.initSocketConnection(server.context)
        counter.numMessages = 0
        counter.numAnonChats = 0
        rule.runOnUiThread { AnonChatLive.attach(rule.activity) }
    }

    @After
    fun stop() = TaptSocket.clear()

    private fun waitFor(what: () -> Boolean) = rule.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idle()
        what()
    }

    /** Events come on the socket's own thread. */
    private fun event(name: String, vararg what: Any) {
        thread { socket.listeners(name).forEach { (it as Emitter.Listener).call(*what) } }.join()
        // Not rule.waitForIdle(): without a Compose screen it first waits two seconds for one
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun connect() {
        event(Socket.EVENT_CONNECT)
        waitFor { store.chats.isNotEmpty() }
    }

    private fun messageEvent(
        message: JSONObject = messageJson("m2", 2, text = "psst"),
        view: JSONObject = chatJson(last = message),
    ) = JSONObject().put("chat", view).put("message", message)

    private fun View.banner(): CustomSnackbar.SnackbarLayout? =
        this as? CustomSnackbar.SnackbarLayout
            ?: (this as? ViewGroup)?.run { (0 until childCount).firstNotNullOfOrNull { getChildAt(it).banner() } }

    // Asking the rule for it runs everything that waits on the main thread
    private val activity by lazy { rule.activity }
    private val banner get() = activity.window.decorView.banner()
    private val bannerText get() = banner?.findViewById<TextView>(R.id.snackbar_text)?.text?.toString()

    private fun openChat() {
        rule.runOnUiThread { rule.activity.addFragmentToContainer(AnonChatFragment.newInstance(CHAT)) }
        waitFor { AnonChats.onScreen == CHAT && CHAT in store.histories }
    }

    private val chatsOpen get() = rule.activity.supportFragmentManager.fragments.count { it is AnonChatFragment }

    @Test
    fun connectingLoadsTheList() {
        connect()
        assertTrue(store.isOn)
        assertNull("nothing on the screen needs messages", server.requests.find { it.url.encodedPath.endsWith("/messages") })
    }

    @Test
    fun connectingAgainAlsoLoadsTheOpenChat() {
        connect()
        openChat()
        chat.add(messageJson("missed", 5, text = "missed you"))
        event(Socket.EVENT_CONNECT)
        waitFor { store.histories[CHAT]!!.messages.any { it.id == "missed" } }
    }

    @Test
    fun withTheFeatureOffNothingHappens() {
        server.answer = { FakeAnonServer.OFF }
        event(Socket.EVENT_CONNECT)
        event("anon message", messageEvent())
        waitFor { store.feature == AnonChatFeature.OFF }
        assertTrue(store.chats.isEmpty())
        assertNull(banner)
        assertEquals("no question about the count either", 0, badges)
        assertEquals(setOf("/v9/anon-chats/settings"), server.requests.map { it.url.encodedPath }.toSet())
    }

    @Test
    fun aMessageGoesIntoTheListAndTheBanner() {
        connect()
        event("anon message", messageEvent())
        assertEquals("m2", store.chat(CHAT)!!.lastMessage!!.id)
        assertEquals("🕵️ $SECRET_ALIAS: psst", bannerText)
    }

    @Test
    fun aTapOnTheBannerOpensTheChat() {
        connect()
        event("anon message", messageEvent())
        rule.runOnUiThread { banner!!.performClick() }
        waitFor { chatsOpen == 1 && AnonChats.onScreen == CHAT }
    }

    @Test
    fun theChatOnTheScreenHasNoBanner() {
        connect()
        openChat()
        event("anon message", messageEvent())
        assertTrue(store.histories[CHAT]!!.messages.any { it.id == "m2" })
        assertNull(banner)
    }

    @Test
    fun aNewRequestIsSaidOnceAndNamesNobody() {
        chat.exists = false
        event(Socket.EVENT_CONNECT)
        waitFor { store.isOn }
        val request = chatJson(status = "requested", user = personJson())
        event("anon chat", request)
        assertEquals("🕵️ Someone's got something to say... anonymously", bannerText)
        rule.runOnUiThread { (banner!!.parent as ViewGroup).removeView(banner) }
        event("anon chat", request)
        assertNull(banner)
    }

    @Test
    fun myOwnRequestFromAnotherPhoneIsNotNews() {
        chat.exists = false
        event(Socket.EVENT_CONNECT)
        waitFor { store.isOn }
        event("anon chat", chatJson(status = "requested", role = "starter"))
        assertEquals(1, store.chats.size)
        assertNull(banner)
    }

    @Test
    fun theyReadIt() {
        val mine = messageJson("mine", 3, "me")
        chat.add(mine)
        connect()
        event("anon read", JSONObject().put("chat", chatJson(last = JSONObject(mine.toString()).put("read", true))))
        assertTrue(store.chat(CHAT)!!.lastMessage!!.read)
    }

    @Test
    fun somethingItCannotReadIsLeftOut() {
        connect()
        val before = store
        event("anon chat", JSONObject())
        event("anon message", "text")
        event("anon message", JSONObject().put("chat", chatJson()))
        event("anon read")
        assertEquals(before.chats, store.chats)
        event("anon message", messageEvent(messageJson("m2", 2, kind = "wink")))
        assertEquals(1, store.chats.size)
        assertNull(banner)
    }

    @Test
    fun theDotFollowsWhatIsUnread() {
        connect()
        waitFor { badges > 0 }
        val before = badges
        openChat()
        waitFor { store.chat(CHAT)!!.unread == 0 }
        waitFor { badges > before }

        counter.numAnonChats = 1
        assertTrue(counter.hasMessage())
        counter.numMessages = 0 // what the unread event does, which counts named rooms only
        assertTrue(counter.hasMessage())
        server.answer = { FakeAnonServer.OFF }
        rule.runOnUiThread { AnonChats.store.change(store.session) { withFeatureOff() } }
        waitFor { !counter.hasMessage() }
    }

    @Test
    fun afterSigningOutAnEventIsDropped() {
        connect()
        val listeners = socket.listeners("anon message").toList()
        rule.runOnUiThread { Utils.resetUserInformation(server.preferences) }
        AnonChats.store.change(store.session) { withFeatureOn() } // the next account
        listeners.forEach { (it as Emitter.Listener).call(messageEvent()) }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(store.chats.isEmpty())
        assertNull(banner)
    }

    @Test
    fun itListensOnlyWhileTheScreenIsThere() {
        connect()
        val used = socket
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        TaptSocket.clear() // signed out meanwhile
        for (name in listOf(Socket.EVENT_CONNECT, "anon chat", "anon message", "anon read")) {
            assertTrue(name, used.listeners(name).isEmpty())
        }
    }

    private fun tapNotification() = rule.runOnUiThread { AnonChatLive.open(rule.activity, CHAT) }

    @Test
    fun aTapOnANotificationOpensTheChatAndTakesItAway() {
        AnonChatNotifications.show(server.context, "tapt", mapOf("chat" to CHAT, "message" to "x"))
        val manager = server.context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals(1, manager.activeNotifications.size)
        tapNotification()
        waitFor { AnonChats.onScreen == CHAT }
        assertEquals(0, manager.activeNotifications.size)
        tapNotification()
        waitFor { chat.sent("GET", "/$CHAT").size >= 3 }
        rule.waitForIdle()
        assertEquals("not a second time", 1, chatsOpen)
    }

    @Test
    fun aTapOpensNothingWhenTheChatIsGoneOrTheFeatureIsOff() {
        for (answer in listOf(Reply(404, """{"code":"NOT_FOUND","error":""}"""), FakeAnonServer.OFF, Reply(403, "{}"))) {
            server.answer = { answer }
            val before = server.requests.size
            tapNotification()
            waitFor { server.requests.size > before }
            repeat(5) { Thread.sleep(20); shadowOf(Looper.getMainLooper()).idle() }
            assertEquals(0, chatsOpen)
        }
    }

    @Test
    fun aTapWithoutAConnectionOpensTheChatToTryAgain() {
        chat.fails = { true }
        tapNotification()
        waitFor { rule.onAllNodesWithText("Try again").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun nothingIsLogged() {
        connect()
        ShadowLog.clear()
        event("anon message", messageEvent(view = chatJson(user = personJson())))
        event("anon message", JSONObject().put("chat", chatJson().put("date", SECRET_TEXT)))
        Log.w("Canary", "seen")
        val log = ShadowLog.getLogs().joinToString { "${it.tag} ${it.msg} ${it.throwable?.let(Log::getStackTraceString)}" }
        assertTrue("Canary seen" in log)
        for (secret in listOf(CHAT, SECRET_ALIAS, SECRET_TEXT, SECRET_NAME, SECRET_PERSON, "psst")) assertFalse(secret, secret in log)
    }

    @Test
    fun readOnAnotherPhoneTheListLoadsAgain() {
        connect()
        assertEquals(1, store.chat(CHAT)!!.unread)
        chat.messages = listOf(messageJson(read = true))
        val before = server.requests.size
        event("badge", JSONObject().put("anonChats", 1))
        assertEquals("nothing to load", before, server.requests.size)
        event("badge", JSONObject().put("anonChats", 0))
        waitFor { store.chat(CHAT)!!.unread == 0 }
    }

    @Test
    fun aLostConnectionIsNoted() {
        connect()
        assertFalse(store.offline)
        event(Socket.EVENT_DISCONNECT, "transport close")
        assertTrue(store.offline)
        event(Socket.EVENT_CONNECT)
        assertFalse(store.offline)
    }

    @Test
    fun theBannerGoesWhenSomeoneSignsOut() {
        connect()
        event("anon message", messageEvent())
        assertTrue(banner != null)
        rule.runOnUiThread { Utils.resetUserInformation(server.preferences) }
        waitFor { banner == null }
        assertNull(AnonChats.onScreen)
    }

    private val waiting: Any?
        get() {
            val type = Class.forName("com.linute.linute.UtilsAndHelpers.CustomSnackbarManager")
            return ReflectionHelpers.getField(ReflectionHelpers.callStaticMethod<Any>(type, "getInstance"), "mNextSnackbar")
        }

    /** One banner on the screen, and a second one that waits until the first is gone. */
    private fun twoBanners() {
        connect()
        event("anon message", messageEvent())
        assertTrue(banner != null)
        val second = messageEvent(messageJson("m3", 3, text = "SECOND"))
        thread { socket.listeners("anon message").forEach { (it as Emitter.Listener).call(second) } }.join()
        // One thing at a time, or the animations are over before anyone can sign out
        repeat(100) { if (waiting == null) shadowOf(Looper.getMainLooper()).runOneTask() }
        assertTrue(waiting != null && "SECOND" !in bannerText.orEmpty())
    }

    /** Whether the second one is ever there, until long after it would have gone again. */
    private fun secondComes(): Boolean {
        var seen = false
        repeat(300) {
            if (!shadowOf(Looper.getMainLooper()).isIdle) shadowOf(Looper.getMainLooper()).runOneTask()
            else shadowOf(Looper.getMainLooper()).idleFor(20, TimeUnit.MILLISECONDS)
            seen = seen || "SECOND" in bannerText.orEmpty()
        }
        return seen
    }

    @Test
    fun theSecondBannerWaitsForTheFirst() {
        twoBanners()
        assertTrue("or the next two tests show nothing", secondComes())
    }

    @Test
    fun aBannerThatWaitsNeverComesAfterSigningOut() {
        twoBanners()
        AnonChats.signedOut()
        assertFalse(secondComes())
    }

    @Test
    fun aBannerThatWaitsNeverComesAfterABan() {
        twoBanners()
        AnonChats.store.change(store.session) { withLocked() }
        assertFalse(secondComes())
    }

    @Test
    fun anEventJustBeforeABanSaysNothing() {
        connect()
        // The event has been read, and its banner still waits for the main thread
        thread { socket.listeners("anon message").forEach { (it as Emitter.Listener).call(messageEvent()) } }.join()
        AnonChats.store.change(store.session) { withLocked() }
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(banner)
        assertTrue(store.chats.isEmpty())
    }

    private fun removeBanner() = rule.runOnUiThread { (banner!!.parent as ViewGroup).removeView(banner) }

    @Test
    fun aLateMessageDoesNotNameSomeoneWhoIsHiddenAgain() {
        connect()
        val named = chatJson(revealed = true, user = personJson(), last = messageJson("m2", 2))
        AnonChats.store.change(store.session) { withChat(chat(status = "ended")) }
        event("anon message", messageEvent(view = named))
        assertNull("the chat is over", banner)
        assertNull(store.chat(CHAT)!!.them.user)
    }

    @Test
    fun theBannerNamesTheChatAsTheStoreHasIt() {
        connect()
        AnonChats.store.change(store.session) { withChat(chat(revealed = true, user = personJson(), last = messageJson("m1", 1))) }
        event("anon message", messageEvent()) // made before the reveal
        assertEquals("🕵️ $SECRET_NAME: psst", bannerText)
    }

    @Test
    fun theSameMessageTwiceHasOneBanner() {
        connect()
        event("anon message", messageEvent())
        removeBanner()
        event("anon message", messageEvent())
        assertNull(banner)
        event("anon message", messageEvent(messageJson("m3", 3, text = "next")))
        assertEquals("🕵️ $SECRET_ALIAS: next", bannerText)
    }

    @Test
    fun aMessageThatWasOnTheScreenHasNoBannerLater() {
        connect()
        openChat()
        rule.runOnUiThread { rule.activity.supportFragmentManager.popBackStackImmediate() }
        waitFor { AnonChats.onScreen == null }
        event("anon message", messageEvent(messageJson()))
        assertNull(banner)
    }

    @Test
    fun aLateRequestForAChatILeftSaysNothing() {
        connect()
        AnonChats.store.change(store.session) { withoutChat(CHAT) }
        event("anon chat", chatJson(status = "requested"))
        assertNull(banner)
    }

    @Test
    fun aLateReadEventLeavesWhatISentSinceUnread() {
        connect()
        openChat()
        val first = message("mine1", 5, from = "me")
        val second = message("mine2", 6, from = "me")
        AnonChats.store.change(store.session) { withMessage(CHAT, first).withMessage(CHAT, second) }
        fun read() = store.histories[CHAT]!!.messages.filter { it.mine }.map { it.read }
        event("anon read", JSONObject().put("chat", chatJson(last = messageJson("mine1", 5, "me", read = true))))
        assertEquals(listOf(true, false), read())
        event("anon read", JSONObject().put("chat", chatJson(last = messageJson("mine2", 6, "me"))))
        assertEquals("sent before the event was made", listOf(true, false), read())
        event("anon read", JSONObject().put("chat", chatJson(last = messageJson("mine2", 6, "me", read = true))))
        assertEquals(listOf(true, true), read())
    }

    @Test
    fun aRequestThatComesWhileTheListLoadsStays() {
        connect()
        val answer = server.answer
        val asked = CountDownLatch(1)
        val go = CountDownLatch(1)
        server.answer = { request ->
            val page = answer(request) // as it was before the request
            if (request.url.encodedPath.endsWith("/anon-chats")) {
                asked.countDown()
                go.await(10, TimeUnit.SECONDS)
            }
            page
        }
        event(Socket.EVENT_CONNECT)
        waitFor { asked.count == 0L }
        event("anon chat", chatJson("new", status = "requested"))
        go.countDown()
        waitFor { com.linute.linute.API.API_Methods.CLIENT.dispatcher.runningCallsCount() == 0 }
        assertEquals(setOf(CHAT, "new"), store.chats.map { it.id }.toSet())
    }

    @Test
    fun aLateCountDoesNotLightTheDot() {
        connect()
        counter.numAnonChats = 1
        assertTrue(counter.hasMessage())
        for (end in listOf<AnonChatState.() -> AnonChatState>({ withFeatureOff() }, { withLocked() })) {
            AnonChats.store.change(store.session) { end() }
            shadowOf(Looper.getMainLooper()).idle()
            counter.numAnonChats = 1 // what the badge event does
            assertFalse(counter.hasMessage())
        }
    }

    @Test
    fun theRecentAppsDoNotShowTheBanner() {
        connect()
        assertTrue(activity.isInRecents)
        event("anon message", messageEvent())
        assertTrue(banner != null)
        assertFalse(activity.isInRecents)
        removeBanner()
        assertTrue(activity.isInRecents)
    }

    @Test
    fun theSecondBannerIsNotInTheRecentAppsEither() {
        twoBanners()
        repeat(300) {
            shadowOf(Looper.getMainLooper()).idleFor(20, TimeUnit.MILLISECONDS)
            assertEquals(banner == null, activity.isInRecents)
        }
        assertNull(banner)
    }

    @Test
    fun aBannerThatGoesLeavesAnOpenChatHidden() {
        connect()
        openChat()
        event("anon message", messageEvent(view = chatJson("other", last = messageJson("m2", 2))))
        assertTrue(banner != null)
        removeBanner()
        assertFalse(activity.isInRecents)
    }
}
