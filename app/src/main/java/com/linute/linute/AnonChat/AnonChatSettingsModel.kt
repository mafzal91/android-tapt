package com.linute.linute.AnonChat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The two switches: they move at once, and go back when the server didn't save them. */
class AnonChatSettingsModel(app: Application) : AndroidViewModel(app) {

    enum class Switch { DIRECT, RANDOM }

    enum class Closed {
        /** The server doesn't have the feature any more. */
        FEATURE_OFF,

        /** The account is banned or deleted. */
        LOCKED,
    }

    data class Page(
        /** As the server has them. Null until it has answered. */
        val saved: AnonChatSettings? = null,
        /** What was tapped and isn't saved yet. */
        val saving: Map<Switch, Boolean> = emptyMap(),
        val loadFailed: Boolean = false,
        val saveFailed: Boolean = false,
        /** Leave the page. */
        val closed: Closed? = null,
    ) {
        fun isOn(switch: Switch): Boolean = saving[switch] ?: when (switch) {
            Switch.DIRECT -> saved?.direct
            Switch.RANDOM -> saved?.random
        } ?: false
    }

    private val chats = AnonChats(app)
    private val _page = MutableStateFlow(Page(AnonChats.store.state.value.settings))
    val page: StateFlow<Page> = _page.asStateFlow()

    // One call at a time: each answer has both switches, and an old one would undo a newer one
    private val calls = Mutex()

    fun load() {
        _page.update { it.copy(loadFailed = false) }
        viewModelScope.launch {
            val answer = calls.withLock { chats.loadSettings() }
            keep(answer)
            if (answer !is AnonAnswer.Ok) _page.update { it.copy(loadFailed = it.saved == null) }
        }
    }

    fun set(switch: Switch, on: Boolean) {
        if (switch in _page.value.saving) return
        _page.update { it.copy(saving = it.saving + (switch to on), saveFailed = false) }
        viewModelScope.launch {
            calls.withLock {
                val answer = when (switch) {
                    Switch.DIRECT -> chats.saveSettings(direct = on)
                    Switch.RANDOM -> chats.saveSettings(random = on)
                }
                keep(answer)
                if (answer !is AnonAnswer.Ok) _page.update { it.copy(saveFailed = true) }
                // It may have been saved all the same, so look
                if (answer == AnonAnswer.Lost) keep(chats.loadSettings())
            }
            _page.update { it.copy(saving = it.saving - switch) }
        }
    }

    private fun keep(answer: AnonAnswer<AnonChatSettings>) = _page.update {
        when (answer) {
            is AnonAnswer.Ok -> it.copy(saved = answer.value, loadFailed = false)
            AnonAnswer.FeatureOff -> it.copy(closed = Closed.FEATURE_OFF)
            AnonAnswer.Locked -> it.copy(closed = Closed.LOCKED)
            else -> it
        }
    }
}
