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
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.BaseTaptActivity
import com.linute.linute.UtilsAndHelpers.LinuteUser
import com.linute.linute.UtilsAndHelpers.Utils
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Writes the first message to someone. It has no arguments, because Android would save them. */
class AnonAskFragment : Fragment() {

    /** Set by whoever opens the screen, and gone if Android makes it again. */
    private var whom: AnonAskWhom? = null

    private val model: AnonAskModel by lazy { ViewModelProvider(this)[AnonAskModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        whom?.let { model.whom = it }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val page by model.page.collectAsState()
                TaptTheme {
                    AnonAskScreen(
                        note = when (val whom = model.whom) {
                            is AnonAskWhom.Person -> stringResource(R.string.anon_ask_note, whom.name)
                            AnonAskWhom.Anyone -> stringResource(R.string.anon_random_note)
                            null -> ""
                        },
                        page = page,
                        draft = model.draft,
                        onType = { model.draft = it },
                        onSend = model::send,
                        onJoin = model::join,
                        onBack = ::close,
                    )
                    AnonTermsDialog(model.terms)
                }
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val screen = viewLifecycleOwner
        hideFromRecents()
        screen.lifecycleScope.launch {
            model.page.collect { page ->
                // Not earlier: coming back to the app, the main screen opens nothing before it is resumed
                screen.withResumed {
                    when {
                        page.closed || model.whom == null -> {
                            if (AnonChats.store.state.value.feature == AnonChatFeature.LOCKED) Utils.showServerErrorToast(context)
                            close()
                        }
                        page.chat != null -> goTo(page.chat)
                    }
                }
            }
        }
    }

    private fun goTo(chat: AnonAskModel.Going) {
        if (parentFragmentManager.isStateSaved) return
        model.went()
        if (chat.sent) {
            Toast.makeText(context, R.string.anon_ask_sent, Toast.LENGTH_SHORT).show()
            parentFragmentManager.popBackStack()
        }
        // Otherwise the way back leads here, where the text still is
        (activity as? BaseTaptActivity)?.addFragmentToContainer(AnonChatFragment.newInstance(chat.id))
    }

    private fun close() {
        if (!parentFragmentManager.isStateSaved) parentFragmentManager.popBackStack()
    }

    companion object {
        private fun newInstance(whom: AnonAskWhom) = AnonAskFragment().apply { this.whom = whom }

        /** Whether [me] may write to this person behind a mask. The server says whether they want that. */
        @JvmStatic
        fun canAsk(user: LinuteUser, me: String?): Boolean =
            AnonChats.store.state.value.isOn && user.allowsAnonChat() && !user.isBlocked && user.userID != null && user.userID != me

        /** Only for someone [canAsk] allows, so they have an id. */
        @JvmStatic
        fun open(activity: BaseTaptActivity, user: LinuteUser) =
            activity.addFragmentToContainer(newInstance(AnonAskWhom.Person(user.userID!!, user.firstName.orEmpty())))

        fun openRandom(activity: BaseTaptActivity) = activity.addFragmentToContainer(newInstance(AnonAskWhom.Anyone))

        /** Runs [change] when the feature is turned on or off while a profile is on the screen. */
        @JvmStatic
        fun whenFeatureChanges(profile: Fragment, change: Runnable) {
            profile.viewLifecycleOwner.lifecycleScope.launch {
                AnonChats.store.state.map { it.isOn }.distinctUntilChanged().drop(1).collect { change.run() }
            }
        }
    }
}
