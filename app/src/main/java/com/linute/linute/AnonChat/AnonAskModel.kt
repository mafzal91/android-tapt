package com.linute.linute.AnonChat

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.linute.linute.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Whom a request goes to. */
sealed interface AnonAskWhom {
    class Person(val id: String, val name: String) : AnonAskWhom {
        override fun toString() = "Person"
    }

    /** Someone from the pool, whom the server picks. */
    data object Anyone : AnonAskWhom
}

/**
 * The first message to someone. The person and the text are in memory only: saved, they would show
 * whom I wrote to behind a mask. So after Android closed the app, this screen closes too.
 */
class AnonAskModel(app: Application) : AndroidViewModel(app) {

    data class Page(
        val sending: Boolean = false,
        /** Why it wasn't sent, as a string resource. */
        val problem: Int? = null,
        /** Whoever wants to meet someone random has to be in the pool too. */
        val notInPool: Boolean = false,
        val joining: Boolean = false,
        /** The chat to go to. */
        val chat: Going? = null,
        /** Leave the screen. */
        val closed: Boolean = false,
    )

    /** @param sent it is the request I just sent, and not one that was there before */
    data class Going(val id: String, val sent: Boolean)

    var whom: AnonAskWhom? = null

    private val client = AnonChatClient(app)
    private val chats = AnonChats(client)
    private val store = AnonChats.store
    val terms = AnonTermsGate(client, viewModelScope)

    private val _page = MutableStateFlow(Page())
    val page: StateFlow<Page> = _page.asStateFlow()

    var draft by mutableStateOf("")

    /** A request without an answer. It can still arrive after the app looked for it, so it stays one. */
    private class Unsure(val text: String, val before: Before)

    /**
     * The chats before the request. The list has the last active one first, so a chat that isn't
     * [known] and began before [lastActive] is an old one from further down. Both are the server's times.
     */
    private class Before(chats: List<AnonChat>) {
        val known = chats.mapTo(HashSet()) { it.id }
        val lastActive = chats.maxOfOrNull { it.lastActive } ?: Long.MIN_VALUE

        fun had(chat: AnonChat) = chat.id in known || chat.date < lastActive
    }

    private var unsure: Unsure? = null

    init {
        val session = store.state.value.session
        viewModelScope.launch {
            store.state.first {
                it.session != session || it.feature == AnonChatFeature.OFF || it.feature == AnonChatFeature.LOCKED
            }
            draft = ""
            whom = null
            _page.value = Page(closed = true)
        }
    }

    fun send() {
        val text = AnonChatText.clean(draft)
        if (_page.value.sending || !AnonChatText.fits(text, AnonChatText.REQUEST_LIMIT)) return
        _page.update { it.copy(sending = true, problem = null) }
        viewModelScope.launch {
            val page = trySend(text)
            // The screen may have closed meanwhile
            _page.update { if (it.closed) it else page }
        }
    }

    /** The screen went to the chat. */
    fun went() = _page.update { it.copy(chat = null) }

    private suspend fun trySend(text: String): Page {
        val last = unsure
        val before = if (last != null) {
            val chats = allChats() ?: return Page(problem = R.string.anon_not_sent)
            find(last, chats)?.let { return Page(chat = Going(it.id, sent = true)) }
            chats
        } else {
            // If the answer gets lost, this is how to tell the new chat from an old one
            when (val page = chats.loadChats()) {
                is AnonAnswer.Ok -> page.value.chats
                else -> return Page(problem = R.string.anon_not_sent.takeIf { page.isFailure })
            }
        }
        val attempt = Unsure(text, Before(before))
        return when (val answer = terms.run { ask(text) }) {
            is AnonAnswer.Ok -> Page(chat = Going(answer.value.id, sent = true))
            is AnonAnswer.Refused -> refused(answer.code)
            // It may have arrived all the same. Never send it again without looking.
            AnonAnswer.Lost, AnonAnswer.Failed -> {
                unsure = attempt
                val sent = allChats()?.let { find(attempt, it) }
                if (sent != null) Page(chat = Going(sent.id, sent = true)) else Page(problem = R.string.anon_not_sent)
            }
            AnonAnswer.TermsNeeded, AnonAnswer.FeatureOff, AnonAnswer.Locked, AnonAnswer.SignedOut -> Page()
        }
    }

    private suspend fun ask(text: String) = when (val whom = whom!!) {
        is AnonAskWhom.Person -> chats.ask(whom.id, text)
        AnonAskWhom.Anyone -> chats.askRandom(text)
    }

    /** Turns on random matches. The text waits until they send it. */
    fun join() {
        if (_page.value.joining) return
        _page.update { it.copy(joining = true, problem = null) }
        viewModelScope.launch {
            var answer = chats.saveSettings(random = true)
            // It may have been saved all the same, so look
            if (answer == AnonAnswer.Lost) answer = chats.loadSettings()
            val joined = answer is AnonAnswer.Ok && answer.value.random
            _page.update {
                it.copy(joining = false, notInPool = !joined, problem = if (joined) null else R.string.anon_settings_failed)
            }
        }
    }

    private suspend fun refused(code: AnonRefusal): Page = when (code) {
        AnonRefusal.NOT_AVAILABLE -> Page(problem = R.string.anon_ask_not_available)
        AnonRefusal.NOT_IN_POOL -> Page(notInPool = true)
        AnonRefusal.NO_ONE_AROUND -> Page(problem = R.string.anon_random_nobody)
        AnonRefusal.SLOW_DOWN -> Page(problem = R.string.anon_ask_slow_down)
        // The server doesn't say which chat. It only says this when I know who they are there.
        AnonRefusal.ALREADY_CHATTING -> Page(
            problem = R.string.anon_ask_already,
            chat = allChats()?.find { it.isGoing && it.isWith(whom) }?.let { Going(it.id, sent = false) },
        )
        else -> Page(problem = R.string.anon_not_sent)
    }

    private val AnonChat.isGoing get() = status != AnonChatStatus.ENDED

    /** The chat that [request] started, if it did arrive. They may have said yes and answered by now. */
    private suspend fun find(request: Unsure, all: List<AnonChat>): AnonChat? = all.find { chat ->
        chat.isGoing && chat.role == AnonChatRole.STARTER && chat.isWith(whom) && !request.before.had(chat) &&
            (chat.lastMessage.says(request.text) ||
                (chats.loadMessages(chat.id) as? AnonAnswer.Ok)?.value?.messages.orEmpty().any { it.says(request.text) })
    }

    private fun AnonMessage?.says(text: String) = this != null && mine && this.text == text

    private fun AnonChat.isWith(whom: AnonAskWhom?): Boolean = when (whom) {
        is AnonAskWhom.Person -> them.user?.id == whom.id
        AnonAskWhom.Anyone -> kind == AnonChatKind.RANDOM
        null -> false
    }

    /** The whole list, or null when the server can't be asked. */
    private suspend fun allChats(): List<AnonChat>? {
        val all = mutableListOf<AnonChat>()
        var skip = 0
        do {
            val page = (chats.loadChats(skip) as? AnonAnswer.Ok ?: return null).value
            all += page.chats
            skip = page.skip + page.limit
        } while (page.limit > 0 && skip < page.totalCount)
        return all
    }
}
