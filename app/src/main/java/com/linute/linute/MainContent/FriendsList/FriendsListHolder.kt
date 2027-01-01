package com.linute.linute.MainContent.FriendsList

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.Fragment
import com.linute.linute.Compose.TaptPages
import com.linute.linute.Compose.TaptTabs
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.Compose.TaptToolbar
import com.linute.linute.MainContent.EditScreen.PostOptions
import com.linute.linute.MainContent.FindFriends.FindFriendsChoiceFragment
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.ModesDisabled
import com.linute.linute.SquareCamera.CameraActivity
import com.linute.linute.SquareCamera.CameraType
import com.linute.linute.UtilsAndHelpers.BaseFragment
import com.linute.linute.UtilsAndHelpers.BaseTaptActivity
import com.linute.linute.UtilsAndHelpers.LinuteConstants

/** Who follows a user. In my own profile also whom I follow, on a second page. */
class FriendsListHolder : BaseFragment() {

    private var isMine = false
    private lateinit var lists: List<FriendsList>
    private lateinit var pager: PagerState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val owner = requireArguments().getString(USER_ID_KEY)
        isMine = owner == requireActivity()
            .getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userID", "")
        lists = (if (isMine) listOf(false, true) else listOf(false)).map { FriendsList(owner, isFollowing = it) { activity } }
        pager = PagerState { lists.size }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        lists.forEach { it.open() }
        return ComposeView(requireContext()).apply {
            setContent {
                TaptTheme {
                    Column {
                        TaptToolbar(TITLES[pager.currentPage], onBack = { parentFragmentManager.popBackStack() })
                        if (isMine) TaptTabs(TITLES, pager)
                        TaptPages(pager) { page ->
                            FriendsPage(lists[page], advice[page].takeIf { isMine }) { name, id ->
                                open(TaptUserProfileFragment.newInstance(name, id))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun open(page: Fragment) {
        (activity as BaseTaptActivity?)?.addFragmentToContainer(page)
    }

    private val advice = listOf(
        Advice("You don't have any followers", "Try making a post", ::makeAPost),
        Advice("You're not following anyone", "Look for friends") { open(FindFriendsChoiceFragment()) },
    )

    private fun makeAPost() {
        val activity = activity ?: return
        val disabled = ModesDisabled.getInstance()
        if (disabled.realPosts && disabled.anonPosts) {
            Toast.makeText(activity, "You have been banned from posting content", Toast.LENGTH_SHORT).show()
            return
        }
        val camera = Intent(activity, CameraActivity::class.java)
            .putExtra(CameraActivity.EXTRA_CAMERA_TYPE, CameraType(CameraType.CAMERA_EVERYTHING))
            .putExtra(CameraActivity.EXTRA_POST_OPTIONS, PostOptions(PostOptions.ContentType.None, PostOptions.ContentSubType.Post, null))
            .putExtra(CameraActivity.EXTRA_RETURN_TYPE, CameraActivity.SEND_POST)
        activity.startActivityForResult(camera, MainActivity.PHOTO_STATUS_POSTED)
    }

    companion object {
        private const val USER_ID_KEY = "user_id"
        private val TITLES = listOf("Followers", "Following")

        @JvmStatic
        fun newInstance(userId: String?) = FriendsListHolder().apply {
            arguments = Bundle().apply { putString(USER_ID_KEY, userId) }
        }
    }
}
