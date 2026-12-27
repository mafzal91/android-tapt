package com.linute.linute.AnonChat

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.linute.linute.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One chat. The chat and its messages are in the store; this has what happens on the screen. Only
 * the chat's id is ever saved, so after Android closed the app everything is loaded again.
 */
class AnonChatModel(app: Application, saved: SavedStateHandle) : AndroidViewModel(app) {

    data class Page(
        val loading: Boolean = false,
        val loadFailed: Boolean = false,
        val loadingOlder: Boolean = false,
        val olderFailed: Boolean = false,
        /** An answer to the request is on its way. */
        val answering: Boolean = false,
        val answerFailed: Boolean = false,
        /** The message that is on its way. */
        val outgoing: String? = null,
        val notSent: Boolean = false,
        /** What the person is asked to confirm. */
        val asking: AnonChatStep? = null,
        /** They said yes, and it is on its way. */
        val stepping: Boolean = false,
        val stepFailed: Boolean = false,
        /** I'm taking my offer back, or saying no to theirs. */
        val endingOffer: Boolean = false,
        val endOfferFailed: Boolean = false,
        /** Something to say in passing, once. */
        val done: Int? = null,
        /** Leave the screen. */
        val closed: Boolean = false,
    )

    val id: String = saved[CHAT]!!

    private val client = AnonChatClient(app)
    private val chats = AnonChats(client)
    private val store = AnonChats.store
    val terms = AnonTermsGate(client, viewModelScope)

    private val _page = MutableStateFlow(Page())
    val page: StateFlow<Page> = _page.asStateFlow()

    /** What is in the text box. It must never be saved, not even for a moment by Android. */
    var draft by mutableStateOf("")

    private var load: Job? = null

    /** A message without an answer. It can still arrive after the app looked for it, so it stays one. */
    private class Unsure(val text: String, val mineBefore: Set<String>)

    private var unsure: Unsure? = null

    private val chat get() = store.state.value.chat(id)

    init {
        val session = store.state.value.session
        viewModelScope.launch {
            store.state.first {
                it.session != session || it.feature == AnonChatFeature.OFF || it.feature == AnonChatFeature.LOCKED
            }
            draft = ""
            _page.value = Page(closed = true)
        }
    }

    /**
     * Loads the chat when it comes to the screen, and each time events may have been missed. Until
     * the answer is there, what the app knows is old.
     */
    suspend fun keepLoaded() {
        chats.doubt(id)
        store.state.map { it.missed }.distinctUntilChanged().collect {
            load?.cancel()
            load()
        }
    }

    /** The screen goes. What was being typed when the chat ended was there to copy, and goes too. */
    fun left() {
        if (chat?.status == AnonChatStatus.ENDED) draft = ""
    }

    fun load() {
        if (load?.isActive == true) return
        _page.update { it.copy(loading = true, loadFailed = false, olderFailed = false) }
        load = viewModelScope.launch {
            val chat = chats.loadChat(id)
            val answer = if (chat is AnonAnswer.Ok) chats.loadMessages(id) else chat
            _page.update { it.copy(loading = false, loadFailed = answer.isFailure) }
        }
    }

    fun loadOlder() {
        val history = store.state.value.histories[id] ?: return
        if (!history.hasMore || _page.value.loadingOlder) return
        _page.update { it.copy(loadingOlder = true, olderFailed = false) }
        viewModelScope.launch {
            val answer = chats.loadMessages(id, before = history.messages.first().id)
            _page.update { it.copy(loadingOlder = false, olderFailed = answer.isFailure) }
        }
    }

    /**
     * Tells the server that I read the messages, for as long as it runs. Run it only while the chat
     * is on the screen. The other person sees it, so it waits until the chat is accepted.
     */
    suspend fun markRead() = store.state
        .map { state ->
            state.chat(id)
                ?.takeIf { it.status == AnonChatStatus.OPEN && it.unread > 0 && id in state.histories }
                ?.let { it.unread to it.lastMessage?.id }
        }
        .distinctUntilChanged()
        .collect { if (it != null) chats.read(id) }

    // The server may ask for the terms first
    fun accept() = answer { terms.run { chats.accept(id) } }

    fun decline() = answer { chats.decline(id) }

    private fun answer(send: suspend () -> AnonAnswer<AnonChat>) {
        if (_page.value.answering) return
        _page.update { it.copy(answering = true, answerFailed = false) }
        viewModelScope.launch {
            val answer = send()
            // It may have worked, or was answered on another phone, so look
            if (answer.isFailure) chats.loadChat(id)
            _page.update { it.copy(answering = false, answerFailed = answer.isFailure && chat?.isRequestToMe == true) }
        }
    }

    fun ask(step: AnonChatStep) = _page.update { it.copy(asking = step, stepFailed = false) }

    fun dismiss() = _page.update { if (it.stepping) it else it.copy(asking = null, stepFailed = false) }

    /** Yes to the question on the screen. */
    fun confirm() {
        when (_page.value.asking) {
            AnonChatStep.LEAVE, AnonChatStep.CLEAR -> step(leaves = true) { orLook { chats.leave(id) } }
            AnonChatStep.BLOCK -> step(R.string.anon_blocked) { orLook { chats.block(id) } }
            AnonChatStep.UNBLOCK -> step { orLook { chats.unblock(id) } }
            AnonChatStep.REVEAL -> step { orLook { chats.reveal(id) } }
            AnonChatStep.SWAP -> step { orLook { chats.offerReveal(id) } }
            AnonChatStep.ACCEPT_SWAP -> step { acceptSwap() }
            AnonChatStep.REPORT, null -> Unit
        }
    }

    /** Without a question, because it takes no mask off. */
    fun endOffer() {
        if (_page.value.endingOffer) return
        val offer = chat?.revealOffer
        _page.update { it.copy(endingOffer = true, endOfferFailed = false) }
        viewModelScope.launch {
            val failed = orLook { chats.endRevealOffer(id) }.isFailure
            _page.update { it.copy(endingOffer = false, endOfferFailed = failed && chat?.revealOffer == offer) }
        }
    }

    /**
     * The server has one call for an offer and for a yes. If they took theirs back a moment ago, my
     * yes has just become an offer that I never made, so it goes at once.
     */
    private suspend fun acceptSwap(): AnonAnswer<AnonChat> {
        val answer = orLook { chats.offerReveal(id) }
        return if (chat?.revealOffer == AnonRevealOffer.MINE) orLook { chats.endRevealOffer(id) } else answer
    }

    /**
     * Sends a call that can change who sees me, or end the chat. Its own answer counts. After a
     * failure it may have worked all the same, so the app looks, and until it knows, nobody can write.
     */
    private suspend fun <T> orLook(send: suspend () -> AnonAnswer<T>): AnonAnswer<T> {
        chats.doubt(id)
        val answer = send()
        if (answer.isFailure) {
            chats.doubt(id)
            val look = chats.loadChat(id)
            _page.update { it.copy(loadFailed = look.isFailure && !it.closed) }
        } else if (answer is AnonAnswer.Ok && chat != null) {
            // Neither a block nor an unblock answers with the chat, but both leave it ended.
            // The lines about a mask come from the socket too, if there is a connection.
            viewModelScope.launch {
                if (answer.value !is AnonChat) chats.loadChat(id)
                chats.loadMessages(id)
            }
        }
        return answer
    }

    fun report(reason: AnonReportReason) = step(R.string.anon_report_done) { chats.report(id, reason) }

    fun saidDone() = _page.update { it.copy(done = null) }

    private fun step(done: Int? = null, leaves: Boolean = false, send: suspend () -> AnonAnswer<*>) {
        if (_page.value.stepping) return
        _page.update { it.copy(stepping = true, stepFailed = false) }
        viewModelScope.launch {
            val worked = send() is AnonAnswer.Ok
            _page.update {
                val over = it.asking?.let { step -> chat?.canStill(step) } == false
                if (worked || over) it.copy(asking = null, stepping = false, done = done, closed = leaves)
                else it.copy(stepping = false, stepFailed = true)
            }
        }
    }

    fun send() {
        val text = AnonChatText.clean(draft)
        if (_page.value.outgoing != null || !AnonChatText.fits(text, AnonChatText.MESSAGE_LIMIT)) return
        draft = ""
        _page.update { it.copy(outgoing = text, notSent = false) }
        viewModelScope.launch {
            val result = trySend(text)
            // Back into the box, before whatever was typed since
            if (result != Sent.YES) draft = if (draft.isBlank()) text else "$text\n$draft"
            _page.update { it.copy(outgoing = null, notSent = result == Sent.NO) }
        }
    }

    private enum class Sent { YES, NO, /** Not sent, and there is nothing to say about it. */ QUIET }

    private suspend fun trySend(text: String): Sent {
        unsure?.let { before ->
            val arrived = hasArrived(before) ?: return Sent.NO
            if (arrived) unsure = null
            if (arrived && before.text == text) return Sent.YES
        }
        val attempt = Unsure(text, mine().mapTo(HashSet()) { it.id })
        return when (terms.run { chats.say(id, text) }) {
            is AnonAnswer.Ok -> Sent.YES.also { unsure = null }
            is AnonAnswer.Refused -> {
                chats.loadChat(id)
                if (chat?.status == AnonChatStatus.OPEN) Sent.NO else Sent.QUIET
            }
            // It may have arrived all the same. Never send it again without looking.
            AnonAnswer.Lost, AnonAnswer.Failed -> when (hasArrived(attempt)) {
                true -> Sent.YES.also { unsure = null }
                else -> Sent.NO.also { unsure = attempt }
            }
            AnonAnswer.TermsNeeded, AnonAnswer.FeatureOff, AnonAnswer.Locked, AnonAnswer.SignedOut -> Sent.QUIET
        }
    }

    private fun mine() = store.state.value.histories[id]?.messages.orEmpty().filter { it.mine }

    /** Null when the server can't be asked. */
    private suspend fun hasArrived(message: Unsure): Boolean? {
        val answer = chats.loadMessages(id) as? AnonAnswer.Ok ?: return null
        return answer.value.messages.any { it.mine && it.text == message.text && it.id !in message.mineBefore }
    }

    companion object {
        const val CHAT = "chat"
    }
}
