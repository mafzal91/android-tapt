package com.linute.linute.AnonChat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnonChatStoreTest {

    private val empty = AnonChatState(feature = AnonChatFeature.ON)

    private fun page(vararg messages: AnonMessage, hasMore: Boolean = false) =
        AnonMessagePage(messages.toList().sortedDescending(), hasMore)

    private fun AnonChatState.ids(chat: String = CHAT) = histories.getValue(chat).messages.map { it.id }

    @Test
    fun theLastActiveChatIsFirst() {
        val a = chat("a", last = messageJson(minute = 1))
        val b = chat("b", last = messageJson(minute = 2))
        val c = chat("c", last = null)
        assertEquals(listOf("b", "a", "c"), empty.withChats(listOf(c, a, b)).chats.map { it.id })

        val moved = empty.withChats(listOf(c, a, b)).withMessage("a", message("m9", 9))
        assertEquals(listOf("a", "b", "c"), moved.chats.map { it.id })
    }

    @Test
    fun aChatIsNeverThereTwice() {
        val state = empty.withChat(chat()).withChat(chat())
        assertEquals(1, state.chats.size)
    }

    @Test
    fun theOrderOfAnswerAndEventDoesNotMatter() {
        val steps = listOf(
            chat(status = "requested") to chat(status = "open"),
            chat(status = "open") to chat(status = "ended"),
            chat(last = messageJson("m1", 1)) to chat(last = messageJson("m2", 2)),
            chat() to chat(revealed = true, user = personJson()),
            // Ending says nothing new, so its last message can be the same or missing
            chat(last = messageJson("m1", 1)) to chat(status = "ended", last = null),
        )
        for ((old, new) in steps) {
            assertEquals(new, empty.withChat(old).withChat(new).chat(CHAT))
            assertEquals(new, empty.withChat(new).withChat(old).chat(CHAT))
        }
    }

    @Test
    fun aLastMessageOfAnUnknownKindDoesNotStopAChat() {
        val state = empty.withChat(chat(last = messageJson("m1", 1)))
            .withChat(chat(last = messageJson("m2", 2, kind = "sticker")))
        assertNull(state.chat(CHAT)!!.lastMessage)
    }

    @Test
    fun theFirstPageTakesOutWhatIsGone() {
        fun at(id: String, minute: Int) = chat(id, last = messageJson(minute = minute))
        fun page(vararg chats: AnonChat, total: Int) = AnonChatPage(chats.toList(), 0, chats.size, total)
        val a = at("a", 9)
        val b = at("b", 8)
        val c = at("c", 7)
        val old = at("old", 1)
        val state = empty.withChats(listOf(a, b, c, old)).withHistory("b", null, page(message("m1", 1)))

        // "b" belongs between the two. "old" may be on a later page.
        val part = state.withFirstPage(page(a, c, total = 3), state)
        assertEquals(listOf("a", "c", "old"), part.chats.map { it.id })
        assertTrue(part.histories.isEmpty())
        assertEquals(listOf("a", "c"), state.withFirstPage(page(a, c, total = 2), state).chats.map { it.id })

        // These came or changed after the call was sent
        val now = state.withChat(at("new", 10)).withMessage("b", message("m9", 9))
        val late = now.withFirstPage(page(a, c, total = 2), state)
        assertEquals(listOf("new", "b", "a", "c"), late.chats.map { it.id })

        // A page of kinds this app doesn't know says nothing about the others
        val unknown = AnonChatPage(emptyList(), 0, 2, 6)
        assertEquals(state.chats, state.withFirstPage(unknown, state).chats)
    }

    @Test
    fun aLeftChatStaysAway() {
        val state = empty.withChat(chat()).withHistory(CHAT, null, page(message("m1", 1))).withoutChat(CHAT)
        assertNull(state.chat(CHAT))

        val late = state.withChat(chat()).withMessage(CHAT, message("m2", 2)).withHistory(CHAT, null, page(message("m1", 1)))
        assertTrue(late.chats.isEmpty())
        assertTrue(late.histories.isEmpty())
    }

    @Test
    fun aMessageIsAddedOnceAndInItsPlace() {
        val state = empty.withChat(chat()).withHistory(CHAT, null, page(message("m1", 1), message("m3", 3)))
        val new = state.withMessage(CHAT, message("m4", 4)).withMessage(CHAT, message("m2", 2)).withMessage(CHAT, message("m4", 4))
        assertEquals(listOf("m1", "m2", "m3", "m4"), new.ids())
        assertEquals("m4", new.chat(CHAT)!!.lastMessage!!.id)
    }

    @Test
    fun withoutAHistoryOnlyTheRowChanges() {
        val state = empty.withChat(chat()).withMessage(CHAT, message("m5", 5))
        assertEquals("m5", state.chat(CHAT)!!.lastMessage!!.id)
        assertTrue(state.histories.isEmpty())
        assertTrue(empty.withMessage(CHAT, message("m5", 5)).chats.isEmpty())
    }

    @Test
    fun olderPagesGoBeforeTheRest() {
        val state = empty.withHistory(CHAT, null, page(message("m3", 3), message("m4", 4), hasMore = true))
        assertTrue(state.histories.getValue(CHAT).hasMore)

        val all = state.withHistory(CHAT, "m3", page(message("m1", 1), message("m2", 2)))
        assertEquals(listOf("m1", "m2", "m3", "m4"), all.ids())
        assertFalse(all.histories.getValue(CHAT).hasMore)
    }

    @Test
    fun loadingAgainKeepsOlderMessagesWhenNothingIsMissing() {
        val state = empty.withHistory(CHAT, null, page(message("m1", 1), message("m2", 2), message("m3", 3)))
            .withHistory(CHAT, null, page(message("m2", 2), message("m3", 3), message("m4", 4), hasMore = true))
        assertEquals(listOf("m1", "m2", "m3", "m4"), state.ids())
        assertFalse("m1 is still the first one", state.histories.getValue(CHAT).hasMore)
    }

    @Test
    fun loadingAgainLeavesNoGap() {
        // m9 came as an event while the page was on its way
        val state = empty.withHistory(CHAT, null, page(message("m1", 1), message("m2", 2)))
            .withMessage(CHAT, message("m9", 9))
        val again = state.withHistory(CHAT, null, page(message("m7", 7), message("m8", 8), hasMore = true))
        assertEquals(listOf("m7", "m8", "m9"), again.ids())
        assertTrue(again.histories.getValue(CHAT).hasMore)

        // An older page that was asked for before that belongs nowhere now
        assertEquals(again, again.withHistory(CHAT, "m1", page(message("m0", 0))))
    }

    @Test
    fun whatWasReadStaysRead() {
        val state = empty.withChat(chat(last = messageJson("m2", 2, from = "me")))
            .withHistory(CHAT, null, page(message("m1", 1), message("m2", 2, from = "me")))
            .withMineRead(CHAT, message("m2", 2, from = "me"))
        assertTrue(state.chat(CHAT)!!.lastMessage!!.read)
        assertEquals("only mine", listOf(false, true), state.histories.getValue(CHAT).messages.map { it.read })

        val late = state.withMessage(CHAT, message("m2", 2, from = "me"))
        assertEquals(listOf(false, true), late.histories.getValue(CHAT).messages.map { it.read })
    }

    @Test
    fun switchingTheFeatureOffForgetsEverything() {
        val state = empty.withSettings(AnonChatSettings(direct = true, random = false)).withChat(chat())
        assertTrue(state.isOn)
        val off = state.withFeatureOff()
        assertFalse(off.isOn)
        assertEquals(AnonChatState(feature = AnonChatFeature.OFF, ends = 1), off)
    }

    @Test
    fun signingOutForgetsEverythingAndDropsLateAnswers() {
        val store = AnonChatStore()
        val session = store.state.value.session
        assertTrue(store.change(session) { withChat(chat()) })
        store.clear()
        assertTrue(store.state.value.chats.isEmpty())
        assertEquals(AnonChatFeature.UNKNOWN, store.state.value.feature)

        assertFalse(store.change(session) { withChat(chat()) })
        assertTrue(store.state.value.chats.isEmpty())
    }

    @Test
    fun anAnswerFromBeforeADoubtSettlesNothing() {
        val masked = chat().run { copy(me = me.copy(revealed = false)) }
        val asked = AnonChatState().withFeatureOn()
        val doubted = asked.withDoubt(CHAT)
        val late = doubted.withAnswer(masked, asked)
        assertFalse(late.isSureAbout(late.chat(CHAT)!!))
        val now = late.withAnswer(masked, late)
        assertTrue(now.isSureAbout(now.chat(CHAT)!!))
        assertFalse("an event says nothing about it", doubted.withChat(masked).isSureAbout(masked))
        assertTrue("a mask that is off stays off", doubted.isSureAbout(chat()))
    }

    private val masked = chat().run { copy(me = me.copy(revealed = false)) }

    @Test
    fun onlyTheCallItselfEndsItsDoubt() {
        val on = AnonChatState().withFeatureOn().run { withAnswer(masked, this) }
        assertTrue(on.isSureAbout(masked))
        val out = on.withCallOut(CHAT)
        val asked = out.withAnswer(masked, out)
        assertFalse("an answer to another call", asked.isSureAbout(masked))
        assertFalse("lost", asked.withCallBack(CHAT, worked = false).isSureAbout(masked))
        assertTrue(asked.withCallBack(CHAT, worked = true).isSureAbout(masked))
        val two = out.withCallOut(CHAT).run { withAnswer(masked, this) }.withCallBack(CHAT, worked = true)
        assertFalse("the other one is still out", two.isSureAbout(masked))
    }

    @Test
    fun aListWithoutTheChatKeepsTheDoubt() {
        val nothing = AnonChatPage(emptyList(), 0, 20, 0)
        val on = AnonChatState().withFeatureOn().run { withAnswer(masked, this) }
        for (state in listOf(on, on.withDoubt(CHAT), on.withCallOut(CHAT))) {
            val back = state.withFirstPage(nothing, state).also { assertTrue(it.chats.isEmpty()) }.withChat(masked)
            assertFalse(back.isSureAbout(masked))
        }
    }

    @Test
    fun aDeletedPersonStaysHiddenAfterTheEnd() {
        val named = chat(status = "ended", revealed = true, user = personJson())
        val hidden = chat(status = "ended")
        assertEquals(hidden, empty.withChat(named).withChat(hidden).chat(CHAT))
        assertEquals("an older answer", hidden, empty.withChat(hidden).withChat(named).chat(CHAT))
        assertEquals("also in the list", hidden, empty.withChat(hidden).run { withFirstPage(page(named), this) }.chat(CHAT))
    }

    private fun page(chat: AnonChat) = AnonChatPage(listOf(chat), 0, 20, 1)

    @Test
    fun anOlderAnswerDoesNotUndoABlock() {
        val ended = chat(status = "ended")
        val other = chat("b", status = "ended")
        val asked = empty.withChats(listOf(ended, other))
        val blocked = asked.withBlocked(CHAT, true)
        assertTrue(blocked.withFirstPage(page(ended), asked).chat(CHAT)!!.blocked)
        assertTrue(blocked.withAnswer(ended, asked).chat(CHAT)!!.blocked)
        val undone = blocked.withBlocked(CHAT, false)
        assertFalse("nor an unblock", undone.withAnswer(ended.copy(blocked = true), blocked).chat(CHAT)!!.blocked)
        assertFalse("a newer answer counts", blocked.withAnswer(ended, blocked).chat(CHAT)!!.blocked)
        assertTrue("as does one about another chat", blocked.withAnswer(other.copy(blocked = true), asked).chat("b")!!.blocked)
    }

    /** Each new offer has its own id, and brings a message. */
    private fun offer(of: AnonRevealOffer, id: String? = "o1", last: String = "m1", minute: Int = 1, unread: Int = 1) =
        chat(last = messageJson(last, minute)).copy(revealOffer = of, offerId = id, unread = unread)

    private val none = offer(AnonRevealOffer.NONE, id = null)
    private val mine = offer(AnonRevealOffer.MINE)
    private val theirs = offer(AnonRevealOffer.THEIRS)

    /** My offer is there, and then the answer says that it is gone. */
    private val offered = empty.withAnswer(mine, empty)
    private val takingBack = offered.withCallOut(CHAT)
    private val tookBack = takingBack.withAnswer(none, takingBack).withCallBack(CHAT, worked = true)

    @Test
    fun anOlderAnswerDoesNotBringBackAnOffer() {
        // An answer from before, alone or in the list
        val old = mine.copy(unread = 0)
        for (late in listOf(tookBack.withAnswer(old, offered), tookBack.withFirstPage(page(old), offered))) {
            assertEquals(AnonRevealOffer.NONE, late.chat(CHAT)!!.revealOffer)
            assertNull(late.chat(CHAT)!!.offerId)
            assertEquals("the rest of it counts", 0, late.chat(CHAT)!!.unread)
            assertTrue(late.isSureAbout(late.chat(CHAT)!!))
        }
        // As long as nobody knows how it went, any answer is better than none
        val lost = takingBack.withCallBack(CHAT, worked = false)
        assertEquals(mine, lost.withAnswer(mine, offered).chat(CHAT))
    }

    @Test
    fun aListAskedForWhileAnOfferEndsDoesNotBringItBack() {
        assertEquals(none, tookBack.withFirstPage(page(mine), takingBack).chat(CHAT))
        assertEquals(none, tookBack.withAnswer(mine, takingBack).chat(CHAT))
    }

    @Test
    fun loadingAgainWhileAnOfferEndsDoesNotKeepIt() {
        val again = takingBack.withMissedEvents(offline = false)
        val loaded = again.withAnswer(mine, again)
        val done = loaded.withAnswer(none, takingBack).withCallBack(CHAT, worked = true)
        assertEquals(none, done.chat(CHAT))
        assertEquals("the other way round", none, tookBack.withAnswer(mine, again).chat(CHAT))
    }

    @Test
    fun aNewOfferAfterOneThatEndedIsThere() {
        for (of in listOf(AnonRevealOffer.MINE, AnonRevealOffer.THEIRS)) {
            val new = offer(of, id = "o2", last = "m2", minute = 2)
            assertEquals("an event", new, tookBack.withChat(new).chat(CHAT))
            assertEquals("an answer", new, tookBack.withAnswer(new, tookBack).chat(CHAT))
            assertEquals("a late answer", new, tookBack.withAnswer(new, offered).chat(CHAT))
            // The server makes the offer a moment before its message
            assertEquals(new.copy(lastMessage = mine.lastMessage), tookBack.withAnswer(new.copy(lastMessage = mine.lastMessage), offered).chat(CHAT))
            assertEquals("the first one stays away", new, tookBack.withChat(new).withAnswer(mine, offered).chat(CHAT))
        }
    }

    @Test
    fun anOfferTheyTookBackStaysAway() {
        val asked = empty.withChat(theirs)
        val gone = asked.withChat(none)
        assertEquals("a late answer", none, gone.withAnswer(theirs, asked).chat(CHAT))
        assertEquals("a late event", none, gone.withChat(theirs).chat(CHAT))
    }

    /** An older copy can only hide it until the chat is loaded the next time. */
    @Test
    fun anOfferThatIsStillThereComesBack() {
        val hidden = empty.withAnswer(theirs, empty).withAnswer(none, empty)
        assertEquals(none, hidden.chat(CHAT))
        val loaded = hidden.withAnswer(theirs, hidden)
        assertEquals(theirs, loaded.chat(CHAT))
        assertEquals(theirs, loaded.withChat(theirs.copy(unread = 0)).chat(CHAT)!!.copy(unread = 1))
        assertEquals("and can end", none, loaded.withChat(none).withAnswer(theirs, loaded).chat(CHAT))
    }

    @Test
    fun whatISentAfterTheyReadIsNotSeen() {
        val m1 = message("m1", 1, from = "me")
        val state = empty.withChat(chat(last = messageJson("m2", 2, from = "me")))
            .withHistory(CHAT, null, page(m1, message("m2", 2, from = "me")))
            .withMineRead(CHAT, m1)
        assertEquals(listOf(true, false), state.histories.getValue(CHAT).messages.map { it.read })
        assertFalse(state.chat(CHAT)!!.lastMessage!!.read)
    }
}
