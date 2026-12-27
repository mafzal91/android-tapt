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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        val outgoing: AnonOutgoing? = null,
        val notSent: Boolean = false,
        /** What the person is asked to confirm. */
        val asking: AnonChatStep? = null,
        /** Their offer to swap names that the question is about. A yes is to that one. */
        val offer: String? = null,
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

    /** The newest message that the screen has in view. */
    private val shown = MutableStateFlow<String?>(null)

    private var load: Job? = null

    /** The last text I sent, until the app knows that it arrived. */
    private var unsent: AnonOutgoing? = null

    private val chat get() = store.state.value.chat(id)

    init {
        val session = store.state.value.session
        viewModelScope.launch {
            store.state.first {
                it.session != session || it.feature == AnonChatFeature.OFF || it.feature == AnonChatFeature.LOCKED
            }
            draft = ""
            unsent = null
            _page.value = Page(closed = true)
        }
        viewModelScope.launch { store.state.collect { clearArrived() } }
    }

    /**
     * Loads the chat when it comes to the screen, and each time something may have been missed. Until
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
     * is on the screen. The other person sees it, so it waits until the chat is accepted, and until
     * the newest message is loaded and in view: the server then marks all of them.
     */
    suspend fun markRead() = combine(store.state, _page, shown) { state, page, shown ->
        val newest = state.histories[id]?.messages?.lastOrNull()?.takeIf { it.id == shown }
        state.chat(id)
            ?.takeIf { it.status == AnonChatStatus.OPEN && it.unread > 0 && !page.loading && !page.loadFailed }
            // The chat can know of a newer one that isn't loaded
            ?.takeIf { newest != null && (it.lastMessage == null || it.lastMessage <= newest) }
            ?.let { it.unread to it.lastMessage?.id }
    }
        .distinctUntilChanged()
        .collect { if (it != null) chats.read(id) }

    fun shows(message: String?) {
        shown.value = message
    }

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

    /** @param offer the one the button was drawn with, if the question is about their offer */
    fun ask(step: AnonChatStep, offer: String? = null) = _page.update { it.copy(asking = step, offer = offer, stepFailed = false) }

    fun dismiss() = _page.update { if (it.stepping) it else it.copy(asking = null, stepFailed = false) }

    /** Yes to the question on the screen. */
    fun confirm() {
        when (_page.value.asking) {
            AnonChatStep.LEAVE, AnonChatStep.CLEAR -> step(leaves = true) { orLook { leave(id) } }
            AnonChatStep.BLOCK -> step(R.string.anon_blocked) { orLook { block(id) } }
            AnonChatStep.UNBLOCK -> step { orLook { unblock(id) } }
            AnonChatStep.REVEAL -> step { orLook { reveal(id) } }
            AnonChatStep.SWAP -> step { orLook { offerReveal(id) } }
            AnonChatStep.ACCEPT_SWAP -> _page.value.offer?.let { offer -> step { orLook { acceptReveal(id, offer) } } }
            AnonChatStep.REPORT, null -> Unit
        }
    }

    /** Without a question, because it takes no mask off. */
    fun endOffer() {
        if (_page.value.endingOffer) return
        val offer = chat?.revealOffer
        _page.update { it.copy(endingOffer = true, endOfferFailed = false) }
        viewModelScope.launch {
            val failed = orLook { endRevealOffer(id) }.isFailure
            _page.update { it.copy(endingOffer = false, endOfferFailed = failed && chat?.revealOffer == offer) }
        }
    }

    /**
     * Sends a call that can change who sees me, or end the chat. Its own answer counts. After a
     * failure it may have worked all the same, so the app looks, and until it knows, nobody can write.
     */
    private suspend fun <T> orLook(send: suspend AnonChats.() -> AnonAnswer<T>): AnonAnswer<T> = withContext(NonCancellable) {
        val answer = chats.changing(id, send)
        if (answer.isFailure && !answer.saysHowItIs) {
            val look = chats.loadChat(id)
            _page.update { it.copy(loadFailed = look.isFailure && !it.closed) }
        }
        answer
    }

    fun report(reason: AnonReportReason) = step(R.string.anon_report_done) { chats.report(id, reason) }

    fun saidDone() = _page.update { it.copy(done = null) }

    private fun step(done: Int? = null, leaves: Boolean = false, send: suspend () -> AnonAnswer<*>) {
        if (_page.value.stepping) return
        _page.update { it.copy(stepping = true, stepFailed = false) }
        viewModelScope.launch {
            val worked = send() is AnonAnswer.Ok
            _page.update {
                val over = it.asking?.let { step -> chat?.canStill(step, it.offer) } == false
                if (worked || over) it.copy(asking = null, stepping = false, done = done, closed = leaves)
                else it.copy(stepping = false, stepFailed = true)
            }
        }
    }

    /** @param revealed what the screen said about me when I pressed Send */
    fun send(revealed: Boolean) {
        if (_page.value.outgoing != null || !AnonChatText.fits(draft, AnonChatText.MESSAGE_LIMIT)) return
        val text = AnonChatText.clean(draft)
        // Other words are another message
        val message = unsent?.takeIf { it.text == text } ?: AnonOutgoing(text)
        unsent = message
        draft = ""
        _page.update { it.copy(outgoing = message, notSent = false) }
        viewModelScope.launch {
            val answer = terms.run { chats.say(id, message, revealed) }
            if (answer is AnonAnswer.Refused && !answer.saysHowItIs) chats.loadChat(id)
            // Back into the box, before whatever was typed since
            if (answer is AnonAnswer.Ok) unsent = null else draft = if (draft.isBlank()) text else "$text\n$draft"
            val isOpen = store.state.value.chat(id)?.status == AnonChatStatus.OPEN
            _page.update { it.copy(outgoing = null, notSent = answer.isFailure && isOpen) }
            clearArrived()
        }
    }

    /** A text without an answer can still arrive. Then it is in the chat, and not in the box as well. */
    private fun clearArrived() {
        val message = unsent ?: return
        if (_page.value.outgoing != null || store.state.value.histories[id]?.has(message) != true) return
        unsent = null
        if (AnonChatText.clean(draft) == message.text) draft = ""
        _page.update { it.copy(notSent = false) }
    }

    companion object {
        const val CHAT = "chat"
    }
}
