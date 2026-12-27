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
class AnonAskPerson(val id: String, val name: String) {
    override fun toString() = "AnonAskPerson"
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
        /** The chat to go to. */
        val chat: Going? = null,
        /** Leave the screen. */
        val closed: Boolean = false,
    )

    /** @param sent it is the request I just sent, and not one that was there before */
    data class Going(val id: String, val sent: Boolean)

    var person: AnonAskPerson? = null

    private val client = AnonChatClient(app)
    private val chats = AnonChats(client)
    private val store = AnonChats.store
    val terms = AnonTermsGate(client, viewModelScope)

    private val _page = MutableStateFlow(Page())
    val page: StateFlow<Page> = _page.asStateFlow()

    var draft by mutableStateOf("")

    /** A request without an answer, and nothing could say whether it arrived. */
    private var unsure: String? = null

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
        unsure?.let { before ->
            val chats = allChats() ?: return Page(problem = R.string.anon_not_sent)
            unsure = null
            chats.find { it.isMyRequest(before) }?.let { return Page(chat = Going(it.id, sent = true)) }
        }
        return when (val answer = terms.run { ask(text) }) {
            is AnonAnswer.Ok -> Page(chat = Going(answer.value.id, sent = true))
            is AnonAnswer.Refused -> refused(answer.code)
            // It may have arrived all the same. Never send it again without looking.
            AnonAnswer.Lost, AnonAnswer.Failed -> {
                val chats = allChats()
                if (chats == null) unsure = text
                val sent = chats?.find { it.isMyRequest(text) }
                if (sent != null) Page(chat = Going(sent.id, sent = true)) else Page(problem = R.string.anon_not_sent)
            }
            AnonAnswer.TermsNeeded, AnonAnswer.FeatureOff, AnonAnswer.Locked, AnonAnswer.SignedOut -> Page()
        }
    }

    private suspend fun ask(text: String) = chats.ask(person!!.id, text)

    private suspend fun refused(code: AnonRefusal): Page = when (code) {
        AnonRefusal.NOT_AVAILABLE -> Page(problem = R.string.anon_ask_not_available)
        AnonRefusal.SLOW_DOWN -> Page(problem = R.string.anon_ask_slow_down)
        // The server doesn't say which chat. It only says this when I know who they are there.
        AnonRefusal.ALREADY_CHATTING -> Page(
            problem = R.string.anon_ask_already,
            chat = allChats()?.find { it.isGoing && it.them.user?.id == person?.id }?.let { Going(it.id, sent = false) },
        )
        else -> Page(problem = R.string.anon_not_sent)
    }

    private val AnonChat.isGoing get() = status != AnonChatStatus.ENDED

    /** The request that says [text], if it did arrive. */
    private fun AnonChat.isMyRequest(text: String): Boolean =
        isGoing && role == AnonChatRole.STARTER && lastMessage?.run { mine && this.text == text } == true &&
            kind == AnonChatKind.DIRECT && them.user?.id == person?.id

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
