package com.linute.linute.AnonChat

import android.content.Context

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

    /**
     * Sends a call and puts its answer into the store. Every call goes through here, because each
     * of them can find out that the feature is off or that the account is locked.
     */
    private suspend fun <T> call(
        send: suspend () -> AnonAnswer<T>,
        keep: AnonChatState.(T) -> AnonChatState,
    ): AnonAnswer<T> {
        val session = store.state.value.session
        val answer = send()
        val kept = store.change(session) {
            when (answer) {
                is AnonAnswer.Ok -> keep(answer.value)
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

        /** Call whenever the account on this phone goes: signing out, a ban, an expired login. */
        @JvmStatic
        fun signedOut() = store.clear()
    }
}
