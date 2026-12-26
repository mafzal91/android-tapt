package com.linute.linute.AnonChat

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AnonChatModelsTest {

    @Test
    fun readsAChat() {
        val chat = chat(revealed = true, user = personJson())

        assertEquals(CHAT, chat.id)
        assertEquals(AnonChatKind.DIRECT, chat.kind)
        assertEquals(AnonChatStatus.OPEN, chat.status)
        assertEquals(AnonChatRole.RECEIVER, chat.role)
        assertEquals(AnonRevealOffer.NONE, chat.revealOffer)
        assertEquals("Quiet Panda", chat.me.alias)
        assertTrue(chat.me.revealed)
        assertEquals(SECRET_ALIAS, chat.them.alias)
        assertEquals("llama", chat.them.image)
        assertEquals(1, chat.unread)
        assertFalse(chat.blocked)
        assertEquals(1798275600000, chat.date)

        val person = chat.them.user!!
        assertEquals(SECRET_PERSON, person.id)
        assertEquals(SECRET_NAME, person.firstName)
        assertNull("a missing name is not the word null", person.lastName)

        val message = chat.lastMessage!!
        assertEquals(SECRET_TEXT, message.text)
        assertFalse(message.mine)
        assertEquals(1798279260000, message.date)
    }

    @Test
    fun aHiddenPersonIsDroppedEvenIfTheServerSentThem() {
        assertNull(chat(revealed = false, user = personJson()).them.user)
    }

    @Test
    fun aChatWithoutAMessageIsFine() {
        val chat = chat(last = null)
        assertNull(chat.lastMessage)
        assertEquals(chat.date, chat.lastActive)
    }

    @Test
    fun leavesOutWhatThisVersionDoesNotKnow() {
        assertNull(AnonMessage.from(messageJson(kind = "sticker")))
        assertNull(AnonChat.from(chatJson(status = "paused")))
        assertNull(AnonChat.from(chatJson().put("kind", "group")))
        assertNull(chat(last = messageJson(kind = "sticker")).lastMessage)
        assertEquals(AnonRevealOffer.NONE, AnonChat.from(chatJson().put("revealOffer", "maybe"))!!.revealOffer)

        val page = AnonMessagePage.from(
            JSONObject().put("hasMore", true).put("limit", 50)
                .put("messages", JSONArray().put(messageJson("m2", kind = "sticker")).put(messageJson("m1"))),
        )
        assertEquals(listOf("m1"), page.messages.map { it.id })
        assertTrue(page.hasMore)
    }

    @Test
    fun readsEachKindOfLine() {
        val kinds = listOf("text", "revealed", "reveal_offer", "reveal_declined").map { AnonMessage.from(messageJson(kind = it))!!.kind }
        assertEquals(AnonMessageKind.entries, kinds)
    }

    @Test
    fun nothingWritesItsContents() {
        val chat = chat(revealed = true, user = personJson())
        val history = AnonHistory(listOf(chat.lastMessage!!))
        val state = AnonChatState(chats = listOf(chat), histories = mapOf(CHAT to history))
        val all = listOf(chat, chat.them, chat.them.user, chat.lastMessage, history, state, AnonAnswer.Ok(chat))
        assertNoSecrets(all.joinToString() + listOf(chat) + setOf(state))
    }

    @Test
    fun aBrokenAnswerDoesNotQuoteItself() {
        val broken = listOf(
            messageJson().put("read", SECRET_TEXT),
            messageJson().put("from", SECRET_NAME),
            messageJson().put("date", SECRET_TEXT),
            messageJson().put("text", JSONArray().put(SECRET_TEXT)),
        )
        for (json in broken) {
            assertNoSecrets(assertThrows(JSONException::class.java) { AnonMessage.from(json) }.toString())
        }
    }

    @Test
    fun textIsCountedWithoutTheSpacesAroundIt() {
        assertFalse(AnonChatText.fits(" \n ", 5))
        assertTrue(AnonChatText.fits("  12345  ", 5))
        assertFalse(AnonChatText.fits("123456", 5))
        // As the server counts: two units for one emoji
        assertTrue(AnonChatText.fits("🎭🎭", 4))
        assertFalse(AnonChatText.fits("🎭🎭", 3))
        assertEquals("hi", AnonChatText.clean(" hi\n"))
    }
}

fun assertNoSecrets(text: String) {
    for (secret in listOf(SECRET_TEXT, SECRET_ALIAS, SECRET_NAME, SECRET_PERSON)) {
        assertFalse("shows \"$secret\"", text.contains(secret, ignoreCase = true))
    }
}
