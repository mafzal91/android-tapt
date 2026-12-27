package com.linute.linute.AnonChat

import android.content.Context
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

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
        val before = store.state.value
        return call({ client.chats(skip) }) {
            if (skip == 0) withFirstPage(it, before) else withFeatureOn().withChats(it.chats, before)
        }
    }

    suspend fun loadChat(id: String): AnonAnswer<AnonChat> = theChat(id) { client.chat(id) }

    /** The newest messages, or the ones before the message [before]. */
    suspend fun loadMessages(id: String, before: String? = null): AnonAnswer<AnonMessagePage> =
        onChat(id, { client.messages(id, before) }) { withHistory(id, before, it) }

    /** The first message to someone I picked. They see it, and not who wrote it. */
    suspend fun ask(user: String, message: AnonOutgoing): AnonAnswer<AnonChat> =
        orAgain { call({ client.ask(user, message) }) { withFeatureOn().withChat(it) } }

    /** The same to someone from the pool. Both stay hidden. */
    suspend fun askRandom(message: AnonOutgoing): AnonAnswer<AnonChat> =
        orAgain { call({ client.askRandom(message) }) { withFeatureOn().withChat(it) } }

    suspend fun accept(id: String): AnonAnswer<AnonChat> = theChat(id) { client.accept(id) }

    suspend fun decline(id: String): AnonAnswer<AnonChat> = theChat(id) { client.decline(id) }

    /** Only for a chat that is open and on the screen: the other person sees it. */
    suspend fun read(id: String): AnonAnswer<AnonChat> = theChat(id) { client.read(id) }

    /** @param revealed what the screen said about me when I sent it */
    suspend fun say(id: String, message: AnonOutgoing, revealed: Boolean): AnonAnswer<AnonMessage> =
        orAgain { onChat(id, { client.say(id, message, revealed) }) { withMessage(id, it) } }

    /** Without an answer, the same call goes once more. The server says whether it had worked already. */
    private suspend fun <T> orAgain(send: suspend () -> AnonAnswer<T>): AnonAnswer<T> {
        val answer = send()
        return if (answer == AnonAnswer.Lost || answer == AnonAnswer.Failed) send() else answer
    }

    /** Shows them who I am, for good. */
    suspend fun reveal(id: String): AnonAnswer<AnonChat> = theChat(id) { client.reveal(id) }

    /** Offers to take both masks off. */
    suspend fun offerReveal(id: String): AnonAnswer<AnonChat> = theChat(id) { client.offerReveal(id) }

    /** Says yes to this [offer] of theirs, and to no other. */
    suspend fun acceptReveal(id: String, offer: String): AnonAnswer<AnonChat> =
        orAgain { theChat(id) { client.acceptReveal(id, offer) } }

    /** Takes my offer back, or says no to theirs. */
    suspend fun endRevealOffer(id: String): AnonAnswer<AnonChat> = theChat(id) { client.endRevealOffer(id) }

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

    /** What the app knows about the chat is old. */
    fun doubt(id: String) = store.change(store.state.value.session) { withDoubt(id) }

    /**
     * For a call that can change who sees me, or whether I can write. Every screen of the chat
     * waits for it. It goes on when its own screen is gone, because the server may do it anyway.
     */
    suspend fun <T> changing(id: String, send: suspend AnonChats.() -> AnonAnswer<T>): AnonAnswer<T> = withContext(NonCancellable) {
        val session = store.state.value.session
        store.change(session) { withCallOut(id) }
        var answer: AnonAnswer<T>? = null
        try {
            send().also { answer = it }
        } finally {
            store.change(session) { withCallBack(id, worked = answer?.saysHowItIs == true) }
        }
    }

    /** A call that answers with the chat as it is now. */
    private suspend fun theChat(id: String, send: suspend () -> AnonAnswer<AnonChat>): AnonAnswer<AnonChat> {
        val before = store.state.value
        return onChat(id, send) { withFeatureOn().withAnswer(it, before) }
    }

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
        val before = store.state.value
        val answer = send()
        var isLate = false
        val kept = store.change(before.session) {
            isLate = ends != before.ends
            when (answer) {
                is AnonAnswer.Ok -> if (isLate) this else keep(answer.value)
                is AnonAnswer.Refused -> when {
                    isLate -> this
                    answer.chat != null -> withAnswer(answer.chat, before)
                    else -> refused(answer.code)
                }
                AnonAnswer.FeatureOff -> withFeatureOff()
                AnonAnswer.Locked -> withLocked()
                else -> this
            }
        }
        // What they say is no longer for anyone to read, and a tap would open nothing
        if (kept && (answer == AnonAnswer.FeatureOff || answer == AnonAnswer.Locked)) AnonChatNotifications.removeAll()
        // Someone else may be signed in by now
        return if (!kept) AnonAnswer.SignedOut else if (isLate) AnonAnswer.FeatureOff else answer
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
            onScreen = null
            NotificationsCounterSingleton.getInstance().numAnonChats = 0
            AnonChatNotifications.removeAll()
        }
    }
}
