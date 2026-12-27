package com.linute.linute.AnonChat

import android.view.View
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.BaseTaptActivity
import com.linute.linute.UtilsAndHelpers.Utils
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The anonymous part of the inbox: a two-part switch under the toolbar, and the list. Neither is
 * there unless the server has the feature.
 */
object AnonInbox {

    /** Call it once for each [view] of the inbox. */
    @JvmStatic
    fun attach(inbox: Fragment, view: View) {
        val model = ViewModelProvider(inbox)[AnonListModel::class.java]
        val tabs = view.findViewById<ComposeView>(R.id.anon_tabs)
        val list = view.findViewById<ComposeView>(R.id.anon_list)
        val messages = view.findViewById<View>(R.id.rooms_messages)
        val screen = inbox.viewLifecycleOwner

        tabs.show {
            val isOpen by model.isOpen.collectAsState()
            AnonTabs(isOpen) { model.isOpen.value = it }
        }
        list.show {
            val state by AnonChats.store.state.collectAsState()
            val page by model.page.collectAsState()
            AnonListScreen(
                state.chats, page, model::load, model::loadMore,
                onOpen = { (inbox.activity as? BaseTaptActivity)?.addFragmentToContainer(AnonChatFragment.newInstance(it.id)) },
                onMeetSomeone = { (inbox.activity as? BaseTaptActivity)?.let(AnonAskFragment::openRandom) },
            )
        }

        val isOn = AnonChats.store.state.map { it.isOn }
        inbox.hideFromRecents(model.isOpen)
        screen.lifecycleScope.launch {
            combine(isOn, model.isOpen) { on, open -> on to (on && open) }.collect { (on, open) ->
                if (!on) model.isOpen.value = false
                tabs.isVisible = on
                list.isVisible = open
                messages.isVisible = !open
            }
        }
        screen.lifecycleScope.launch {
            screen.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { AnonChats(inbox.requireContext()).loadSettings() }
                model.isOpen.collect { open -> if (open) model.load() }
            }
        }
        screen.lifecycleScope.launch {
            AnonChats.store.state.first { it.feature == AnonChatFeature.LOCKED }
            Utils.showServerErrorToast(inbox.context)
        }
    }

    private fun ComposeView.show(content: @Composable () -> Unit) {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent { TaptTheme(content) }
    }
}

@Composable
private fun AnonTabs(isOpen: Boolean, onOpen: (Boolean) -> Unit) {
    SecondaryTabRow(selectedTabIndex = if (isOpen) 1 else 0) {
        Tab(!isOpen, { onOpen(false) }, text = { Text(stringResource(R.string.anon_tab_messages)) })
        Tab(isOpen, { onOpen(true) }, text = { Text(stringResource(R.string.anon_tab_anonymous)) })
    }
}
