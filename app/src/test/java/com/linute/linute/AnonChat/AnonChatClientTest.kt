package com.linute.linute.AnonChat

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.UtilsAndHelpers.Utils
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class AnonChatClientTest {

    @get:Rule
    val server = FakeAnonServer()

    private lateinit var client: AnonChatClient
    private lateinit var chats: AnonChats
    private val state get() = AnonChats.store.state.value

    @Before
    fun setUp() {
        client = AnonChatClient(server.context)
        chats = AnonChats(client)
    }

    private fun assertSent(method: String, path: String, body: String?) {
        val request = server.requests.last()
        assertEquals(method, request.method)
        assertEquals("/v9/$path", request.url.encodedPath + (request.url.encodedQuery?.let { "?$it" } ?: ""))
        if (body == null) {
            assertNull(request.body)
        } else {
            assertEquals(fields(body), fields(FakeAnonServer.bodyOf(request)))
        }
        assertEquals("Basic dG9rZW4=", request.header("authorization"))
        assertEquals("no-store", request.header("Cache-Control"))
        assertNull("could turn on checks for other routes", request.header("X-Tapt-Client"))
    }

    /** Without caring about the order. */
    private fun fields(json: String) = JSONObject(json).let { all -> all.keys().asSequence().associateWith(all::get) }

    @Test
    fun sendsEachCallAsTheServerWantsIt() = runBlocking {
        val hi = AnonOutgoing(" hi\n")
        val calls: List<Pair<suspend () -> Any, () -> Unit>> = listOf(
            suspend { client.settings() } to { assertSent("GET", "anon-chats/settings", null) },
            suspend { client.saveSettings(direct = true) } to { assertSent("PUT", "anon-chats/settings", """{"direct":true}""") },
            suspend { client.saveSettings(random = false) } to { assertSent("PUT", "anon-chats/settings", """{"random":false}""") },
            suspend { client.ask("u1", hi) } to
                { assertSent("POST", "anon-chats", """{"user":"u1","text":"hi","revealed":false,"sendId":"${hi.sendId}"}""") },
            suspend { client.askRandom(hi) } to
                { assertSent("POST", "anon-chats", """{"random":true,"text":"hi","revealed":false,"sendId":"${hi.sendId}"}""") },
            suspend { client.chats(20) } to { assertSent("GET", "anon-chats?limit=20&skip=20", null) },
            suspend { client.chat("c1") } to { assertSent("GET", "anon-chats/c1", null) },
            suspend { client.accept("c1") } to { assertSent("POST", "anon-chats/c1/accept", "{}") },
            suspend { client.decline("c1") } to { assertSent("POST", "anon-chats/c1/decline", "{}") },
            suspend { client.messages("c1") } to { assertSent("GET", "anon-chats/c1/messages?limit=50", null) },
            suspend { client.messages("c1", "m1") } to { assertSent("GET", "anon-chats/c1/messages?limit=50&before=m1", null) },
            suspend { client.say("c1", hi, revealed = true) } to
                { assertSent("POST", "anon-chats/c1/messages", """{"text":"hi","revealed":true,"sendId":"${hi.sendId}"}""") },
            suspend { client.read("c1") } to { assertSent("POST", "anon-chats/c1/read", "{}") },
            suspend { client.reveal("c1") } to { assertSent("POST", "anon-chats/c1/reveal", "{}") },
            suspend { client.offerReveal("c1") } to { assertSent("POST", "anon-chats/c1/reveal-offer", "{}") },
            suspend { client.acceptReveal("c1", "o1") } to { assertSent("POST", "anon-chats/c1/reveal-offer/accept", """{"offer":"o1"}""") },
            suspend { client.endRevealOffer("c1") } to { assertSent("DELETE", "anon-chats/c1/reveal-offer", null) },
            suspend { client.block("c1") } to { assertSent("POST", "anon-chats/c1/block", "{}") },
            suspend { client.unblock("c1") } to { assertSent("DELETE", "anon-chats/c1/block", null) },
            suspend { client.leave("c1") } to { assertSent("DELETE", "anon-chats/c1", null) },
            suspend { client.report("c1", 2) } to { assertSent("POST", "reports", """{"anonChat":"c1","reason":2}""") },
            suspend { client.terms() } to { assertSent("GET", "terms", null) },
            suspend { client.acceptTerms("v1") } to { assertSent("POST", "terms/accept", """{"version":"v1"}""") },
        )
        for ((call, check) in calls) {
            call()
            check()
        }
        assertEquals(calls.size, server.requests.size)
    }

    @Test
    fun readsTheAnswers() = runBlocking {
        server.reply(200, JSONObject().put("direct", true).put("random", false))
        assertEquals(AnonChatSettings(direct = true, random = false), client.settings().value())

        server.reply(201, chatJson(status = "requested", role = "starter"))
        assertEquals(chat(status = "requested", role = "starter"), client.ask("u1", AnonOutgoing("hi")).value())

        server.reply(200, JSONObject().put("chats", JSONArray().put(chatJson()).put(chatJson("b", status = "paused")))
            .put("limit", 20).put("skip", 0).put("totalCount", 2))
        assertEquals(listOf(CHAT), client.chats().value().chats.map { it.id })

        server.reply(200, JSONObject().put("messages", JSONArray().put(messageJson())).put("limit", 50).put("hasMore", true))
        assertTrue(client.messages(CHAT).value().hasMore)

        server.reply(201, messageJson("m7", from = "me"))
        assertEquals("m7", client.say(CHAT, AnonOutgoing("hi"), revealed = false).value().id)

        server.reply(200, """{"blocked":true}""")
        assertTrue(client.block(CHAT).value())

        server.reply(200, """{"ok":true}""")
        assertNotNull(client.leave(CHAT).value())

        server.reply(200, """{"url":"https://tapt.test/terms","version":"2026"}""")
        assertEquals(AnonChatTerms("https://tapt.test/terms", "2026"), client.terms().value())
    }

    private fun <T> AnonAnswer<T>.value(): T = (this as AnonAnswer.Ok).value

    @Test
    fun theCodeDecides() = runBlocking {
        fun coded(code: String) = """{"code":"$code","error":"$SECRET_TEXT"}"""
        for (code in AnonRefusal.entries) {
            server.reply(409, coded(code.name))
            assertEquals(AnonAnswer.Refused(code), client.chat(CHAT))
        }
        val others = listOf(
            Triple(428, coded("TERMS_NOT_ACCEPTED"), AnonAnswer.TermsNeeded),
            Triple(403, "{}", AnonAnswer.Locked),
            Triple(410, "{}", AnonAnswer.Locked),
            Triple(403, coded("NOT_AVAILABLE"), AnonAnswer.Refused(AnonRefusal.NOT_AVAILABLE)),
            Triple(404, coded("NOT_FOUND"), AnonAnswer.Refused(AnonRefusal.NOT_FOUND)),
            Triple(404, FakeAnonServer.OFF.body, AnonAnswer.FeatureOff),
            Triple(401, "{}", AnonAnswer.SignedOut),
            Triple(500, coded("SOMETHING_BROKE"), AnonAnswer.Failed),
            // Whatever the code, a server error settles nothing
            Triple(500, coded("NOT_FOUND"), AnonAnswer.Failed),
            Triple(503, coded("CHAT_ENDED"), AnonAnswer.Failed),
            Triple(503, coded("TERMS_NOT_ACCEPTED"), AnonAnswer.Failed),
            Triple(502, "<html>", AnonAnswer.Failed),
            Triple(200, "<html>", AnonAnswer.Failed),
            Triple(200, """{"id":"$SECRET_PERSON"}""", AnonAnswer.Failed),
        )
        for ((status, body, expected) in others) {
            server.reply(status, body)
            assertEquals("$status", expected, client.chat(CHAT))
        }

        // The terms are there with or without the feature, so this says nothing about it
        server.answer = { FakeAnonServer.OFF }
        assertEquals(AnonAnswer.Failed, client.terms())

        server.answer = { null }
        assertEquals(AnonAnswer.Lost, client.chat(CHAT))
    }

    @Test
    fun aRefusalCanBringTheChatAsItIs() = runBlocking {
        fun refusal(code: String, chat: Any) = JSONObject().put("code", code).put("error", SECRET_TEXT).put("chat", chat)
        server.reply(409, refusal("OFFER_CHANGED", chatJson()))
        assertEquals(AnonAnswer.Refused(AnonRefusal.OFFER_CHANGED, chat()), client.acceptReveal(CHAT, "o1"))
        assertNoSecrets(client.acceptReveal(CHAT, "o1").toString())
        server.reply(409, refusal("MASK_CHANGED", JSONObject().put("id", CHAT)))
        assertEquals("a chat it can't read", AnonAnswer.Failed, client.say(CHAT, AnonOutgoing("hi"), revealed = false))
    }

    @Test
    fun withoutAnAnswerTheSameTextGoesOnceMore() = runBlocking {
        for (reply in listOf(null, FakeAnonServer.Reply(502, "bad gateway"))) {
            server.answer = { reply }
            for (send in listOf<suspend (AnonOutgoing) -> AnonAnswer<*>>(
                { chats.ask("u1", it) }, { chats.askRandom(it) }, { chats.say(CHAT, it, revealed = false) },
            )) {
                val before = server.requests.size
                send(AnonOutgoing("hi"))
                val sent = server.requests.drop(before).map { FakeAnonServer.bodyOf(it) }
                assertEquals(2, sent.size)
                assertEquals(1, sent.toSet().size)
            }
        }
    }

    @Test
    fun nothingIsSentAgainForTheNextAccount() = runBlocking {
        server.answer = { AnonChats.signedOut(); null }
        assertEquals(AnonAnswer.SignedOut, chats.say(CHAT, AnonOutgoing("hi"), revealed = false))
        assertEquals(1, server.requests.size)
    }

    @Test
    fun theFeatureIsOnOnlyAfterAGoodAnswer() = runBlocking {
        assertFalse(state.isOn)
        server.answer = { null }
        chats.loadSettings()
        assertEquals(AnonChatFeature.UNKNOWN, state.feature)

        server.reply(200, JSONObject().put("direct", true).put("random", false))
        chats.loadSettings()
        assertTrue(state.isOn)
        assertEquals(AnonChatSettings(direct = true, random = false), state.settings)

        // No answer, or a broken one: what the app knew stays
        server.answer = { null }
        chats.loadSettings()
        server.reply(500, "{}")
        chats.loadSettings()
        assertTrue(state.isOn)

        server.answer = { FakeAnonServer.OFF }
        chats.loadSettings()
        assertEquals(AnonChatFeature.OFF, state.feature)
        assertNull(state.settings)
    }

    @Test
    fun aBannedAccountSeesNothingOfIt() = runBlocking {
        server.reply(200, JSONObject().put("direct", true).put("random", false))
        chats.loadSettings()
        server.reply(403, "{}")
        assertEquals(AnonAnswer.Locked, chats.loadSettings())
        assertFalse(state.isOn)
    }

    @Test
    fun signingOutDropsAnAnswerThatIsStillOnItsWay() = runBlocking {
        val asked = CountDownLatch(1)
        val signedOut = CountDownLatch(1)
        server.answer = {
            asked.countDown()
            signedOut.await(10, TimeUnit.SECONDS)
            FakeAnonServer.Reply(200, """{"direct":true,"random":true}""")
        }
        val answer = async(kotlinx.coroutines.Dispatchers.IO) { chats.loadSettings() }
        assertTrue(asked.await(10, TimeUnit.SECONDS))
        Utils.resetUserInformation(server.preferences)
        signedOut.countDown()

        assertEquals(AnonAnswer.SignedOut, answer.await())
        assertEquals(AnonChatFeature.UNKNOWN, state.feature)
    }

    @Test
    fun aLateNoToTheLastAccountLeavesTheNextOneAlone() = runBlocking {
        for (late in listOf(FakeAnonServer.Reply(401, "{}"), FakeAnonServer.Reply(403, "{}"), FakeAnonServer.Reply(410, "{}"), FakeAnonServer.OFF)) {
            server.answer = {
                Utils.resetUserInformation(server.preferences)
                server.preferences.edit().putString("userToken", "next").putBoolean("isLoggedIn", true).commit()
                AnonChats.store.change(state.session) { withFeatureOn().withChat(chat()) }
                late
            }
            assertEquals(AnonAnswer.SignedOut, chats.loadChat(CHAT))
            assertTrue("${late.status}", state.isOn)
            assertEquals(1, state.chats.size)
        }
    }

    @Test
    fun logsNothingAndStoresNothing() = runBlocking {
        val before = server.preferences.all.toString()
        val replies = listOf(
            FakeAnonServer.Reply(200, chatJson(revealed = true, user = personJson()).toString()),
            FakeAnonServer.Reply(200, """{"id":"$SECRET_TEXT","kind":3}"""),
            FakeAnonServer.Reply(409, """{"code":"$SECRET_NAME","error":"$SECRET_TEXT"}"""),
            FakeAnonServer.Reply(500, SECRET_TEXT),
            null,
        )
        for (reply in replies) {
            server.answer = { reply }
            assertNoSecrets(client.chat(CHAT).toString())
            assertNoSecrets(client.say(CHAT, AnonOutgoing(SECRET_TEXT), revealed = false).toString())
        }
        val log = ShadowLog.getLogs().filter { it.type >= Log.VERBOSE }
        assertNoSecrets(log.joinToString("\n") { "${it.tag} ${it.msg} ${it.throwable?.stackTraceToString()}" })
        assertEquals(before, server.preferences.all.toString())
        assertNull("keeps no answers on disk", com.linute.linute.API.API_Methods.CLIENT.cache)
    }

    @Test
    fun offStaysOffUntilTheServerSaysOtherwise() = kotlinx.coroutines.runBlocking {
        val store = AnonChats.store
        server.reply(200, chatJson())
        chats.loadChat(CHAT)
        assertTrue(store.state.value.isOn)

        // An answer that was on its way while another one said that it's off
        server.answer = {
            store.change(store.state.value.session) { withFeatureOff() }
            FakeAnonServer.Reply(200, chatJson().toString())
        }
        assertEquals(AnonAnswer.FeatureOff, chats.loadChat(CHAT))
        assertEquals(AnonChatFeature.OFF, store.state.value.feature)

        for (reply in listOf(null, FakeAnonServer.Reply(502, "bad gateway"), FakeAnonServer.Reply(409, """{"code":"CHAT_ENDED"}"""))) {
            server.answer = { reply }
            chats.loadSettings()
            assertEquals(AnonChatFeature.OFF, store.state.value.feature)
            assertTrue(store.state.value.chats.isEmpty())
        }
        server.reply(200, """{"direct":true,"random":false}""")
        chats.loadSettings()
        assertTrue(store.state.value.isOn)
    }
}
