package com.linute.linute.AnonChat

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Asks someone to agree to the terms when the server wants that before a call. A screen sends its
 * call through [run] and shows an [AnonTermsDialog] while [state] isn't null.
 *
 * Use it from the main thread, with the scope of the screen's view model.
 */
class AnonTermsGate(private val client: AnonChatClient, private val scope: CoroutineScope) {

    sealed interface State {
        data object Loading : State
        data object LoadFailed : State

        /** @param changed the terms are newer than the ones shown a moment ago */
        data class Shown(
            val terms: AnonChatTerms,
            val changed: Boolean = false,
            val sending: Boolean = false,
            val sendFailed: Boolean = false,
        ) : State
    }

    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()

    // Calls that wait for the same answer share it, so nobody is asked twice at once
    private var agreed: CompletableDeferred<Boolean>? = null
    private var job: Job? = null

    /**
     * Sends [call]. If the terms are missing, it asks for them and sends the call again, once.
     * [AnonAnswer.TermsNeeded] then means "Not now": keep the text and say nothing.
     */
    suspend fun <T> run(call: suspend () -> AnonAnswer<T>): AnonAnswer<T> {
        val first = call()
        if (first != AnonAnswer.TermsNeeded) return first
        if (!ask()) return first
        val second = call()
        return if (second == AnonAnswer.TermsNeeded) AnonAnswer.Failed else second
    }

    private suspend fun ask(): Boolean {
        val waiting = agreed ?: CompletableDeferred<Boolean>().also {
            agreed = it
            load(changed = false)
        }
        return waiting.await()
    }

    private fun load(changed: Boolean) {
        _state.value = State.Loading
        job = scope.launch {
            val answer = client.terms()
            _state.value = if (answer is AnonAnswer.Ok) State.Shown(answer.value, changed) else State.LoadFailed
        }
    }

    fun tryAgain() {
        if (_state.value == State.LoadFailed) load(changed = false)
    }

    /** Agrees to the version that is on the screen, and no other. */
    fun agree() {
        val shown = _state.value as? State.Shown ?: return
        if (shown.sending) return
        _state.value = shown.copy(sending = true, sendFailed = false)
        job = scope.launch {
            when (client.acceptTerms(shown.terms.version)) {
                is AnonAnswer.Ok -> close(true)
                AnonAnswer.Refused(AnonRefusal.TERMS_VERSION_MISMATCH) -> load(changed = true)
                else -> _state.value = shown.copy(sending = false, sendFailed = true)
            }
        }
    }

    fun notNow() {
        job?.cancel()
        close(false)
    }

    private fun close(answer: Boolean) {
        _state.value = null
        agreed?.complete(answer)
        agreed = null
    }
}
