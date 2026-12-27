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

    /** What I sent last. The same words are the same request, until the server says that it has it. */
    private var unsent: AnonOutgoing? = null

    init {
        val session = store.state.value.session
        viewModelScope.launch {
            store.state.first {
                it.session != session || it.feature == AnonChatFeature.OFF || it.feature == AnonChatFeature.LOCKED
            }
            draft = ""
            whom = null
            unsent = null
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
        val message = unsent?.takeIf { it.text == text } ?: AnonOutgoing(text)
        unsent = message
        return when (val answer = terms.run { ask(message) }) {
            is AnonAnswer.Ok -> Page(chat = Going(answer.value.id, sent = true))
            is AnonAnswer.Refused -> refused(answer.code)
            AnonAnswer.Lost, AnonAnswer.Failed -> Page(problem = R.string.anon_not_sent)
            AnonAnswer.TermsNeeded, AnonAnswer.FeatureOff, AnonAnswer.Locked, AnonAnswer.SignedOut -> Page()
        }
    }

    private suspend fun ask(message: AnonOutgoing) = when (val whom = whom!!) {
        is AnonAskWhom.Person -> chats.ask(whom.id, message)
        AnonAskWhom.Anyone -> chats.askRandom(message)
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
            chat = allChats()?.find { it.status != AnonChatStatus.ENDED && it.them.user?.id == (whom as? AnonAskWhom.Person)?.id }
                ?.let { Going(it.id, sent = false) },
        )
        // It did arrive, and I left that chat on another phone. From here it is a new one.
        AnonRefusal.NOT_FOUND -> Page(problem = R.string.anon_not_sent).also { unsent = null }
        else -> Page(problem = R.string.anon_not_sent)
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
