package com.linute.linute.AnonChat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loads the list. The chats themselves are in the store. */
class AnonListModel(app: Application) : AndroidViewModel(app) {

    data class Page(
        /** The server has answered at least once, so an empty list is really empty. */
        val loaded: Boolean = false,
        val loading: Boolean = false,
        val failed: Boolean = false,
        val hasMore: Boolean = false,
        val moreFailed: Boolean = false,
    )

    private val chats = AnonChats(app)
    private val _page = MutableStateFlow(Page())
    val page: StateFlow<Page> = _page.asStateFlow()

    /** Whether the inbox shows the anonymous part. */
    val isOpen = MutableStateFlow(false)

    private var nextSkip = 0
    private var first: Job? = null
    private var more: Job? = null

    /** Loads the first page again. */
    fun load() {
        if (first?.isActive == true) return
        more?.cancel()
        _page.update { it.copy(loading = true, failed = false, moreFailed = false) }
        first = viewModelScope.launch {
            val answer = chats.loadChats()
            keep(answer)
            _page.update { it.copy(loading = false, failed = answer.isFailure) }
        }
    }

    fun loadMore() {
        if (!_page.value.hasMore || first?.isActive == true || more?.isActive == true) return
        _page.update { it.copy(moreFailed = false) }
        more = viewModelScope.launch {
            val answer = chats.loadChats(nextSkip)
            keep(answer)
            _page.update { it.copy(moreFailed = answer.isFailure) }
        }
    }

    private fun keep(answer: AnonAnswer<AnonChatPage>) {
        if (answer is AnonAnswer.Ok) {
            val page = answer.value
            nextSkip = page.skip + page.limit
            _page.update { it.copy(loaded = true, hasMore = nextSkip < page.totalCount) }
        }
    }
}
