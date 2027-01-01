package com.linute.linute.AnonChat

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.AnonChat.AnonTermsGate.State
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class AnonTermsGateTest {

    @get:Rule
    val server = FakeAnonServer()

    // The server's side
    private var version = "1"
    private var accepted: String? = null
    private var calls = 0

    private val terms get() = AnonChatTerms("https://tapt.test/terms", version)

    /** Answers the terms routes, and wants the present version before the call "say". */
    private fun answer(request: okhttp3.Request): FakeAnonServer.Reply? {
        val refusal = """{"code":"%s","error":"","url":"${terms.url}","version":"$version"}"""
        return when (request.url.encodedPath) {
            "/v9/terms" -> FakeAnonServer.Reply(200, """{"url":"${terms.url}","version":"$version"}""")
            "/v9/terms/accept" ->
                if (FakeAnonServer.bodyOf(request) == """{"version":"$version"}""") {
                    accepted = version
                    FakeAnonServer.Reply(200, "{}")
                } else {
                    FakeAnonServer.Reply(409, refusal.format("TERMS_VERSION_MISMATCH"))
                }
            else -> {
                calls++
                if (accepted == version) FakeAnonServer.Reply(201, messageJson().toString())
                else FakeAnonServer.Reply(428, refusal.format("TERMS_NOT_ACCEPTED"))
            }
        }
    }

    private fun test(run: suspend Screen.() -> Unit) = runBlocking {
        server.answer = ::answer
        withTimeout(20_000) { Screen(coroutineContext).run() }
    }

    private inner class Screen(override val coroutineContext: CoroutineContext) : CoroutineScope {
        val client = AnonChatClient(server.context)
        val gate = AnonTermsGate(client, this)

        /** Answers that came back. Counted on the thread of the test, unlike [calls], so none is lost. */
        var answers = 0

        fun say(): Deferred<AnonAnswer<AnonMessage>> = async {
            gate.run { client.say(CHAT, AnonOutgoing("hi"), revealed = false).also { answers++ } }
        }

        suspend fun shown(check: (State.Shown) -> Boolean = { true }) =
            gate.state.first { it is State.Shown && check(it) } as State.Shown
    }

    @Test
    fun saysNothingWhenTheTermsAreAccepted() = test {
        accepted = version
        assertTrue(say().await() is AnonAnswer.Ok)
        assertNull(gate.state.value)
        assertEquals(1, server.requests.size)
    }

    @Test
    fun agreeingSendsTheCallAgainOnce() = test {
        val said = say()
        assertEquals(State.Shown(terms), shown())
        gate.agree()
        gate.agree()
        assertTrue(said.await() is AnonAnswer.Ok)
        assertNull(gate.state.value)
        assertEquals(2, calls)
        assertEquals("a second tap sends nothing", 4, server.requests.size)
    }

    @Test
    fun notNowGoesBackWithoutSending() = test {
        val said = say()
        shown()
        gate.notNow()
        assertEquals(AnonAnswer.TermsNeeded, said.await())
        assertNull(gate.state.value)
        assertNull(accepted)
        assertEquals(1, calls)

        // And it asks again the next time
        val again = say()
        shown()
        gate.agree()
        assertTrue(again.await() is AnonAnswer.Ok)
    }

    @Test
    fun newTermsAreShownBeforeAnyoneAgreesToThem() = test {
        val said = say()
        shown()
        version = "2"
        gate.agree()
        val new = shown { it.changed }
        assertEquals("2", new.terms.version)
        assertNull("nobody agreed to these yet", accepted)
        gate.agree()
        assertTrue(said.await() is AnonAnswer.Ok)
        assertEquals("2", accepted)
    }

    @Test
    fun agreeingCanFailAndBeTriedAgain() = test {
        val said = say()
        shown()
        server.answer = { null }
        gate.agree()
        assertFalse(shown { it.sendFailed }.sending)
        server.answer = ::answer
        gate.agree()
        assertTrue(said.await() is AnonAnswer.Ok)
    }

    @Test
    fun loadingCanFailAndBeTriedAgain() = test {
        server.answer = { if (it.url.encodedPath == "/v9/terms") null else answer(it) }
        val said = say()
        gate.state.first { it == State.LoadFailed }
        gate.agree()
        assertEquals("nothing to agree to", State.LoadFailed, gate.state.value)
        server.answer = ::answer
        gate.tryAgain()
        shown()
        gate.agree()
        assertTrue(said.await() is AnonAnswer.Ok)
    }

    @Test
    fun notNowWorksWhileTheTermsLoad() = test {
        val go = CompletableDeferred<Unit>()
        server.answer = {
            if (it.url.encodedPath == "/v9/terms") runBlocking { go.await() }
            answer(it)
        }
        val said = say()
        gate.state.first { it == State.Loading }
        gate.notNow()
        assertEquals(AnonAnswer.TermsNeeded, said.await())
        go.complete(Unit)
        assertNull(gate.state.value)
    }

    @Test
    fun twoCallsAskOnce() = test {
        val one = say()
        val two = say()
        shown()
        while (answers < 2) kotlinx.coroutines.delay(10)
        gate.agree()
        assertTrue(one.await() is AnonAnswer.Ok)
        assertTrue(two.await() is AnonAnswer.Ok)
        assertEquals(1, server.requests.count { it.url.encodedPath == "/v9/terms/accept" })
    }

    @Test
    fun aServerThatNeverAcceptsDoesNotAskForever() = test {
        server.answer = {
            answer(it).also { accepted = null }
        }
        val said = say()
        shown()
        gate.agree()
        assertEquals(AnonAnswer.Failed, said.await())
        assertEquals(2, calls)
    }
}
