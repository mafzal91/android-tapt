package com.linute.linute.MainContent.FindFriends

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import com.linute.linute.API.LSDKPeople
import com.linute.linute.Compose.Menu
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.MainContent.Chat.ChatFragment
import com.linute.linute.MainContent.EventBuses.NotificationEvent
import com.linute.linute.MainContent.EventBuses.NotificationEventBus
import com.linute.linute.MainContent.FindFriends.FindFriendsFragment.FriendSearchUser
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.UtilsAndHelpers.BaseFragment
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.Disposable
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException

/** Searches for people, everywhere or on my campus, to follow them or to write to them. */
class FindFriendsChoiceFragment : BaseFragment() {

    /** Opened from the menu, so the icon opens the menu again. Otherwise it goes back. */
    private var isFromMenu = false
    private var hasNews by mutableStateOf(false)
    private var news: Disposable? = null

    private val name = TextFieldState()
    private lateinit var searches: List<FriendSearch>
    private lateinit var pager: PagerState

    private val main get() = activity as MainActivity?

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isFromMenu = arguments?.getBoolean(ONLY_FRAGMENT_IN_STACK) == true
        val college = requireActivity().getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("collegeId", "")!!
        searches = listOf(emptyMap(), mapOf("college" to college)).map { FriendSearch(it) { activity } }
        pager = PagerState { searches.size }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        hasNews = false
        lockMenu()
        searches.forEach { it.open() }
        // Or more of the list would be of everyone
        if (name.text.isNotEmpty()) searches[pager.currentPage].search(name.text.toString())
        return ComposeView(requireContext()).apply {
            setContent {
                TaptTheme {
                    FindFriendsPage(
                        name, searches, pager,
                        menu = if (!isFromMenu) null else if (hasNews) Menu.WITH_NEWS else Menu.PLAIN,
                        onIcon = { if (isFromMenu) main?.openDrawer() else parentFragmentManager.popBackStack() },
                        onHideKeyboard = ::hideKeyboard,
                        onOpen = { open(TaptUserProfileFragment.newInstance(it.fullName, it.userId)) },
                        onButton = {
                            if (it.isFollowing) open(ChatFragment.newInstance(null, it.firstName, it.lastName, it.userId))
                            else follow(it)
                        },
                    )
                }
            }
        }
    }

    private fun open(page: Fragment) {
        main?.addFragmentToContainer(page)
    }

    /** The button changes at once, and back again when it didn't work. */
    private fun follow(user: FriendSearchUser) {
        val context = context ?: return
        user.isFollowing = true
        LSDKPeople(context).postFollow(mapOf("user" to user.userId), object : Callback {
            override fun onFailure(call: Call, e: IOException) = undo(Utils::showBadConnectionToast)

            override fun onResponse(call: Call, response: Response) {
                if (!response.isSuccessful) undo(Utils::showServerErrorToast)
                response.close()
            }

            private fun undo(tell: (Context) -> Unit) {
                user.isFollowing = false
                activity?.runOnUiThread { context.let(tell) }
            }
        })
    }

    private fun lockMenu() {
        main?.lockDrawer(if (isFromMenu) DrawerLayout.LOCK_MODE_UNLOCKED else DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
    }

    private fun hideKeyboard() {
        val view = view ?: return
        view.context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(view.windowToken, 0)
    }

    override fun onResume() {
        super.onResume()
        lockMenu()
        if (isFromMenu) {
            news = NotificationEventBus.getInstance().observable.observeOn(AndroidSchedulers.mainThread()).subscribe {
                if (it.type == NotificationEvent.DISCOVER) hasNews = it.hasNotification()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        hideKeyboard()
        main?.lockDrawer(DrawerLayout.LOCK_MODE_UNLOCKED)
        news?.dispose()
    }

    override fun onDestroy() {
        super.onDestroy()
        searches.forEach { it.close() }
    }

    companion object {
        private const val ONLY_FRAGMENT_IN_STACK = "key_only_frag_in_stack"

        @JvmStatic
        fun newInstance(onlyFragmentInStack: Boolean) = FindFriendsChoiceFragment().apply {
            arguments = Bundle().apply { putBoolean(ONLY_FRAGMENT_IN_STACK, onlyFragmentInStack) }
        }
    }
}
