package com.linute.linute.AnonChat

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withStarted
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.UtilsAndHelpers.Utils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

/** One anonymous chat. Its arguments hold the chat's id and nothing else. */
class AnonChatFragment : Fragment() {

    /** The chat's id. */
    val chat: String get() = requireArguments().getString(AnonChatModel.CHAT)!!

    private val model: AnonChatModel by lazy { ViewModelProvider(this)[AnonChatModel::class.java] }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by AnonChats.store.state.collectAsState()
                val page by model.page.collectAsState()
                TaptTheme {
                    AnonChatScreen(
                        chat = state.chat(model.id),
                        history = state.histories[model.id],
                        isGone = model.id in state.left,
                        isSure = state.chat(model.id)?.let(state::isSureAbout) == true,
                        page = page,
                        draft = model.draft,
                        on = AnonChatActions(
                            back = ::close,
                            load = model::load,
                            loadOlder = model::loadOlder,
                            shows = model::shows,
                            accept = model::accept,
                            decline = model::decline,
                            type = { model.draft = it },
                            send = model::send,
                            ask = { model.ask(it) },
                            askToAccept = { model.ask(AnonChatStep.ACCEPT_SWAP, it) },
                            dismiss = model::dismiss,
                            confirm = model::confirm,
                            report = model::report,
                            endOffer = model::endOffer,
                        ),
                    )
                    AnonTermsDialog(model.terms)
                }
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val screen = viewLifecycleOwner
        hideFromRecents()
        screen.lifecycleScope.launch {
            screen.repeatOnLifecycle(Lifecycle.State.STARTED) { model.keepLoaded() }
        }
        screen.lifecycleScope.launch {
            screen.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                AnonChats.onScreen = chat
                AnonChatNotifications.remove(requireContext(), chat)
                try {
                    model.markRead()
                } finally {
                    if (AnonChats.onScreen == chat) AnonChats.onScreen = null
                }
            }
        }
        screen.lifecycleScope.launch {
            model.page.mapNotNull { it.done }.collect {
                Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                model.saidDone()
            }
        }
        screen.lifecycleScope.launch {
            model.page.first { it.closed }
            screen.withStarted {
                if (AnonChats.store.state.value.feature == AnonChatFeature.LOCKED) Utils.showServerErrorToast(context)
                close()
            }
        }
    }

    override fun onDestroyView() {
        model.left()
        super.onDestroyView()
    }

    private fun close() {
        if (!parentFragmentManager.isStateSaved) parentFragmentManager.popBackStack()
    }

    companion object {
        fun newInstance(chat: String) = AnonChatFragment().apply { arguments = bundleOf(AnonChatModel.CHAT to chat) }
    }
}
