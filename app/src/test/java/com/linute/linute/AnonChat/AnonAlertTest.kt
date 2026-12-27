package com.linute.linute.AnonChat

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The words must stay the same as those of the server's push, in services/anon-chat.ts. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class AnonAlertTest {

    private val hidden = chat(user = personJson())
    private val seen = chat(revealed = true, user = personJson().put("fullName", "Quentin Q"))

    private fun alert(
        chat: AnonChat = hidden, kind: String = "text", from: String = "them", text: String = "hi", read: Boolean = false,
    ) = AnonMessage.from(messageJson(kind = kind, from = from, text = text, read = read))!!
        .alert(chat, ApplicationProvider.getApplicationContext<android.app.Application>().resources)

    @Test
    fun aMessageHasTheAliasUntilTheyAreRevealed() {
        assertEquals("🕵️ Sneaky Llama: hi", alert())
        assertEquals("🕵️ Quentin Q: hi", alert(seen))
        assertEquals("🕵️ Sneaky Llama: 100% %s", alert(text = "100% %s"))
    }

    @Test
    fun aLongMessageIsCutWhereTheServerCutsIt() {
        assertEquals("🕵️ Sneaky Llama: " + "🎭".repeat(200), alert(text = "🎭".repeat(200)))
        assertEquals("🕵️ Sneaky Llama: " + "🎭".repeat(199) + "…", alert(text = "🎭".repeat(201)))
    }

    @Test
    fun aRevealHasTheNameTheReaderKnows() {
        assertEquals("🎭 Sneaky Llama just took the mask off", alert(seen, "revealed"))
        assertEquals("🎭 Sneaky Llama wants to swap names. You in?", alert(kind = "reveal_offer"))
    }

    @Test
    fun theRestIsQuiet() {
        assertNull("they said no", alert(kind = "reveal_declined"))
        assertNull("mine", alert(from = "me"))
        assertNull("I said yes to their offer", alert(seen, "revealed", read = true))
    }
}
