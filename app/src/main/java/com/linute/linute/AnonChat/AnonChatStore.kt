package com.linute.linute.AnonChat

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Everything the app knows about anonymous chats, for all screens. It lives in memory only and
 * must never be written anywhere: no preferences, files, saved state or logs.
 *
 * Answers and socket events can arrive in any order and more than once. Every change gives the
 * same result either way.
 */
class AnonChatStore {

    private val _state = MutableStateFlow(AnonChatState())
    val state: StateFlow<AnonChatState> = _state.asStateFlow()

    /**
     * Changes the state, but only for the account that asked. [session] is the one from when the
     * call was sent. After signing out, answers for the old account are dropped.
     */
    fun change(session: Int, change: AnonChatState.() -> AnonChatState): Boolean {
        var kept = false
        _state.update { state ->
            kept = state.session == session
            if (kept) state.change() else state
        }
        return kept
    }

    /** Forgets everything, when the account on this phone changes. */
    fun clear() = _state.update { AnonChatState(session = it.session + 1) }
}

enum class AnonChatFeature {
    UNKNOWN, ON, OFF,

    /** The account is banned or deleted. */
    LOCKED,
}

data class AnonChatState(
    /** Goes up each time someone signs out. */
    val session: Int = 0,
    val feature: AnonChatFeature = AnonChatFeature.UNKNOWN,
    val settings: AnonChatSettings? = null,
    /** The last one that was active first. */
    val chats: List<AnonChat> = emptyList(),
    /** The messages of the chats that were opened. */
    val histories: Map<String, AnonHistory> = emptyMap(),
    /** Chats I left. They are gone for good, even if an older answer still has them. */
    val left: Set<String> = emptySet(),
    /** The chats the server has told about since anything could last have been missed. */
    val sure: Set<String> = emptySet(),
    /**
     * The chats with a call on its way that can change who sees me, once for each call. Until it is
     * back, no other answer settles that, whichever screen asked.
     */
    val out: List<String> = emptyList(),
    /** Goes up with each doubt. An answer to an older question settles nothing. */
    val doubts: Int = 0,
    /** How often I blocked or unblocked someone in each chat. An older answer doesn't undo that. */
    val blocks: Map<String, Int> = emptyMap(),
    /** The offers to swap names that were there and are gone. Each has its own id, so none comes back. */
    val endedOffers: Set<String> = emptySet(),
    /** Goes up when something may have been missed, so whatever is on the screen loads again. */
    val missed: Int = 0,
    /** The socket is gone, and the other person can say yes to my offer without a word of it here. */
    val offline: Boolean = false,
    /** Goes up each time the feature goes away. Answers from before don't bring it back. */
    val ends: Int = 0,
) {
    /** Whether anything about anonymous chat may be shown. */
    val isOn: Boolean get() = feature == AnonChatFeature.ON

    override fun toString() = "AnonChatState"

    fun chat(id: String): AnonChat? = chats.find { it.id == id }

    /** Whether a push about this chat may be shown. The app may know nothing yet when one comes. */
    fun canHaveNews(id: String): Boolean =
        feature != AnonChatFeature.OFF && feature != AnonChatFeature.LOCKED &&
            id !in left && chat(id)?.status != AnonChatStatus.ENDED

    /**
     * Whether I may be told that I'm wearing a mask here, and write as if I were. A mask that came
     * off stays off, so that is always sure.
     */
    fun isSureAbout(chat: AnonChat): Boolean =
        chat.me.revealed || chat.id in sure && chat.id !in out && !(offline && chat.revealOffer == AnonRevealOffer.MINE)

    /** Something is on its way that can change who sees me in this chat, or its answer got lost. */
    fun withDoubt(id: String) = copy(sure = sure - id, doubts = doubts + 1)

    fun withCallOut(id: String) = withDoubt(id).copy(out = out + id)

    /** Whatever shows the chat loads it again, because the call changed it, or may have. */
    fun withCallBack(id: String, worked: Boolean) =
        (if (worked) this else withDoubt(id)).copy(out = out - id, missed = missed + 1)

    /** The connection came or went. */
    fun withMissedEvents(offline: Boolean) =
        copy(sure = emptySet(), doubts = doubts + 1, missed = missed + 1, offline = offline)

    /** A chat from an answer. [before] is the state from when the question was asked. */
    fun withAnswer(chat: AnonChat, before: AnonChatState) =
        withChats(listOf(chat), before).let { if (doubts == before.doubts) it.copy(sure = it.sure + chat.id) else it }

    /** The server answered one of the feature's own calls. */
    fun withFeatureOn() = copy(feature = AnonChatFeature.ON)

    fun withSettings(settings: AnonChatSettings) = withFeatureOn().copy(settings = settings)

    /** The server doesn't have the feature now. Nothing of it stays. */
    fun withFeatureOff() = AnonChatState(session = session, feature = AnonChatFeature.OFF, ends = ends + 1)

    /** The account may not use it any more, so nothing of it stays either. */
    fun withLocked() = AnonChatState(session = session, feature = AnonChatFeature.LOCKED, ends = ends + 1)

    /** Adds a chat, or puts it in the place of the copy the app has. */
    fun withChat(chat: AnonChat): AnonChatState = withChats(listOf(chat))

    /** @param before the state from when these were asked for, and null for an event */
    fun withChats(new: List<AnonChat>, before: AnonChatState? = null): AnonChatState {
        val byId = chats.associateByTo(LinkedHashMap()) { it.id }
        var ended = endedOffers
        for (chat in new) {
            if (chat.id in left) continue
            val old = byId[chat.id]
            if (old != null && chat.isOlderThan(old)) continue
            var now = chat
            if (old != null && before != null && blocks[chat.id] != before.blocks[chat.id]) now = now.copy(blocked = old.blocked)
            // Taking an offer back leaves no message, so the dates can't tell that this copy is older. If it
            // was asked for after the offer had gone and still has it, then the offer is there after all.
            if (now.offerId in ended && (before == null || now.offerId !in before.endedOffers)) {
                now = now.copy(revealOffer = old?.revealOffer ?: AnonRevealOffer.NONE, offerId = old?.offerId)
            }
            if (old?.offerId != now.offerId) ended = ended + setOfNotNull(old?.offerId) - setOfNotNull(now.offerId)
            byId[chat.id] = now
        }
        return copy(
            chats = byId.values.sortedWith(compareByDescending<AnonChat> { it.lastActive }.thenByDescending { it.id }),
            endedOffers = ended,
        )
    }

    /**
     * The start of the list, loaded again. A chat that should be on this page and isn't was left on
     * another phone. [before] is the state from when the call was sent: whatever came or changed
     * since then is newer than this page and stays.
     */
    fun withFirstPage(page: AnonChatPage, before: AnonChatState): AnonChatState {
        val here = page.chats.mapTo(HashSet()) { it.id }
        val isAll = page.skip + page.limit >= page.totalCount
        val end = if (isAll) Long.MIN_VALUE else page.chats.lastOrNull()?.lastActive ?: Long.MAX_VALUE
        val gone = chats.filter { it.lastActive > end && it.id !in here && it in before.chats }
        return withFeatureOn()
            .copy(
                chats = chats - gone.toSet(),
                histories = histories - gone.map { it.id }.toSet(),
                sure = sure - gone.map { it.id }.toSet(),
            )
            .withChats(page.chats, before)
    }

    fun withoutChat(id: String) =
        copy(chats = chats.filter { it.id != id }, histories = histories - id, left = left + id)

    /** I blocked or unblocked them. Both leave the chat ended. */
    fun withBlocked(id: String, blocked: Boolean) = copy(
        chats = chats.map { if (it.id == id) it.copy(status = AnonChatStatus.ENDED, blocked = blocked, unread = 0) else it },
        blocks = blocks + (id to (blocks[id] ?: 0) + 1),
    )

    /**
     * A new message, mine or theirs. Without an opened history only the row changes, because a
     * lone message would look like the whole chat.
     */
    fun withMessage(id: String, message: AnonMessage): AnonChatState {
        if (id in left) return this
        val chat = chat(id)
        val last = chat?.lastMessage
        val newRow = when {
            chat == null -> this
            last == null || last < message -> withChat(chat.copy(lastMessage = message))
            else -> this
        }
        val history = histories[id] ?: return newRow
        return newRow.copy(histories = histories + (id to history.with(listOf(message))))
    }

    /** The newest messages, or older ones when [before] is the message they come before. */
    fun withHistory(id: String, before: String?, page: AnonMessagePage): AnonChatState {
        if (id in left) return this
        val old = histories[id]
        val new = when {
            before == null -> (old ?: AnonHistory()).withNewest(page)
            // The history was loaded again since, so there may be a gap now
            old == null || old.messages.none { it.id == before } -> return this
            else -> old.with(page.messages).copy(hasMore = page.hasMore)
        }
        return copy(histories = histories + (id to new))
    }

    /**
     * The other person has read what I wrote, up to [last]. That is the chat's last message as the
     * server told it, and what I sent since may still be unread.
     */
    fun withMineRead(id: String, last: AnonMessage): AnonChatState {
        fun AnonMessage.seen() = if (mine && this <= last) copy(read = true) else this
        return copy(
            chats = chats.map { if (it.id == id) it.copy(lastMessage = it.lastMessage?.seen()) else it },
            histories = histories.mapValues { (chat, history) ->
                if (chat == id) history.copy(messages = history.messages.map { it.seen() }) else history
            },
        )
    }
}

/** The messages of one chat, oldest first and without gaps. */
data class AnonHistory(val messages: List<AnonMessage> = emptyList(), val hasMore: Boolean = false) {

    override fun toString() = "AnonHistory"

    /** Whether a text of mine has arrived. */
    fun has(message: AnonOutgoing) = messages.any { it.sendId == message.sendId }

    /** Adds messages that aren't there yet. One that was read stays read. */
    fun with(new: List<AnonMessage>): AnonHistory {
        val byId = messages.associateByTo(HashMap()) { it.id }
        for (message in new) {
            val wasRead = byId[message.id]?.read == true
            byId[message.id] = if (wasRead) message.copy(read = true) else message
        }
        return copy(messages = byId.values.sorted())
    }

    /**
     * The newest page, loaded again. If it doesn't reach back to what is here, messages in between
     * are missing, so the older ones go and are loaded again when someone scrolls up.
     */
    fun withNewest(page: AnonMessagePage): AnonHistory {
        val oldest = page.messages.minOrNull()
        val all = with(page.messages)
        if (oldest == null || messages.any { it.id == oldest.id }) {
            return if (page.hasMore) all else all.copy(hasMore = false)
        }
        return AnonHistory(all.messages.filter { it >= oldest }, page.hasMore)
    }
}
