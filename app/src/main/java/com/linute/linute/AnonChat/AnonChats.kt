package com.linute.linute.AnonChat

import android.content.Context
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton

/** The one store of the app, and the calls that fill it. */
class AnonChats(private val client: AnonChatClient, private val store: AnonChatStore = Companion.store) {

    constructor(context: Context) : this(AnonChatClient(context))

    /** Also asks whether the feature is on. Without an answer, what the app knew stays. */
    suspend fun loadSettings(): AnonAnswer<AnonChatSettings> =
        call({ client.settings() }) { withSettings(it) }

    /** Changes only the switches that are given. */
    suspend fun saveSettings(direct: Boolean? = null, random: Boolean? = null): AnonAnswer<AnonChatSettings> =
        call({ client.saveSettings(direct, random) }) { withSettings(it) }

    /** One page of the list. The first one also takes out the chats that are gone. */
    suspend fun loadChats(skip: Int = 0): AnonAnswer<AnonChatPage> {
        val before = store.state.value.chats
        return call({ client.chats(skip) }) {
            if (skip == 0) withFirstPage(it, before) else withFeatureOn().withChats(it.chats)
        }
    }

    suspend fun loadChat(id: String): AnonAnswer<AnonChat> = onChat(id, { client.chat(id) }) { withFeatureOn().withChat(it) }

    /** The newest messages, or the ones before the message [before]. */
    suspend fun loadMessages(id: String, before: String? = null): AnonAnswer<AnonMessagePage> =
        onChat(id, { client.messages(id, before) }) { withHistory(id, before, it) }

    /** The first message to someone I picked. They see it, and not who wrote it. */
    suspend fun ask(user: String, text: String): AnonAnswer<AnonChat> =
        call({ client.ask(user, text) }) { withFeatureOn().withChat(it) }

    /** The same to someone from the pool. Both stay hidden. */
    suspend fun askRandom(text: String): AnonAnswer<AnonChat> =
        call({ client.askRandom(text) }) { withFeatureOn().withChat(it) }

    suspend fun accept(id: String): AnonAnswer<AnonChat> = onChat(id, { client.accept(id) }) { withChat(it) }

    suspend fun decline(id: String): AnonAnswer<AnonChat> = onChat(id, { client.decline(id) }) { withChat(it) }

    /** Only for a chat that is open and on the screen: the other person sees it. */
    suspend fun read(id: String): AnonAnswer<AnonChat> = onChat(id, { client.read(id) }) { withChat(it) }

    suspend fun say(id: String, text: String): AnonAnswer<AnonMessage> =
        onChat(id, { client.say(id, text) }) { withMessage(id, it) }

    /** Shows them who I am, for good. */
    suspend fun reveal(id: String): AnonAnswer<AnonChat> = onChat(id, { client.reveal(id) }) { withChat(it) }

    /** Offers to take both masks off, or says yes to their offer. */
    suspend fun offerReveal(id: String): AnonAnswer<AnonChat> = onChat(id, { client.offerReveal(id) }) { withChat(it) }

    /** Takes my offer back, or says no to theirs. */
    suspend fun endRevealOffer(id: String): AnonAnswer<AnonChat> = onChat(id, { client.endRevealOffer(id) }) { withChat(it) }

    /** The answer is whether they are blocked now. The chat has ended either way. */
    suspend fun block(id: String): AnonAnswer<Boolean> = onChat(id, { client.block(id) }) { withBlocked(id, it) }

    suspend fun unblock(id: String): AnonAnswer<Boolean> = onChat(id, { client.unblock(id) }) { withBlocked(id, it) }

    /** Leaves the chat, or clears one that ended. If it was gone already, that is just as good. */
    suspend fun leave(id: String): AnonAnswer<Unit> {
        val answer = onChat(id, { client.leave(id) }) { withoutChat(id) }
        return if (answer == AnonAnswer.Refused(AnonRefusal.NOT_FOUND)) AnonAnswer.Ok(Unit) else answer
    }

    suspend fun report(id: String, reason: AnonReportReason): AnonAnswer<Unit> =
        call({ client.report(id, reason.number) }) { this }

    /** A call about one chat. If the server says this account has no such chat, it goes here too. */
    private suspend fun <T> onChat(
        id: String,
        send: suspend () -> AnonAnswer<T>,
        keep: AnonChatState.(T) -> AnonChatState,
    ): AnonAnswer<T> = call(send, { if (it == AnonRefusal.NOT_FOUND) withoutChat(id) else this }, keep)

    /**
     * Sends a call and puts its answer into the store. Every call goes through here, because each
     * of them can find out that the feature is off or that the account is locked.
     */
    private suspend fun <T> call(
        send: suspend () -> AnonAnswer<T>,
        refused: AnonChatState.(AnonRefusal) -> AnonChatState = { this },
        keep: AnonChatState.(T) -> AnonChatState,
    ): AnonAnswer<T> {
        val session = store.state.value.session
        val answer = send()
        val kept = store.change(session) {
            when (answer) {
                is AnonAnswer.Ok -> keep(answer.value)
                is AnonAnswer.Refused -> refused(answer.code)
                AnonAnswer.FeatureOff -> withFeatureOff()
                AnonAnswer.Locked -> withLocked()
                else -> this
            }
        }
        // Someone else may be signed in by now
        return if (kept) answer else AnonAnswer.SignedOut
    }

    companion object {
        @JvmField
        val store = AnonChatStore()

        /** The id of the chat someone is looking at. It needs no banner and no notification. */
        @Volatile
        var onScreen: String? = null

        /** Call whenever the account on this phone goes: signing out, a ban, an expired login. */
        @JvmStatic
        fun signedOut() {
            store.clear()
            NotificationsCounterSingleton.getInstance().numAnonChats = 0
            AnonChatNotifications.removeAll()
        }
    }
}
