package com.linute.linute.MainContent.DiscoverFragment

import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.IntSize
import androidx.core.net.toUri
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.RequestManager
import com.linute.linute.API.API_Methods
import com.linute.linute.MainContent.FeedDetailFragment.FeedDetailPage
import com.linute.linute.MainContent.FeedDetailFragment.ViewFullScreenFragment
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.BaseFeedClasses.BaseFeedAdapter
import com.linute.linute.UtilsAndHelpers.BaseTaptActivity
import com.linute.linute.UtilsAndHelpers.CustomSnackbar
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import com.linute.linute.UtilsAndHelpers.VideoClasses.SingleVideoPlaybackManager
import org.json.JSONObject

// Rows made with Compose in the old list. The list keeps and reuses them as it does with its others.

private fun row(parent: ViewGroup) = ComposeView(parent.context).apply {
    layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}

/** A post with words or a picture. */
internal class PostRowHolder(
    parent: ViewGroup,
    pictures: RequestManager,
    private val actions: BaseFeedAdapter.PostAction,
) : RecyclerView.ViewHolder(row(parent)), PostTaps {

    private val activity = parent.context as BaseTaptActivity
    private lateinit var post: Post
    private var times = 0

    private var look by mutableStateOf<PostLook?>(null)
    private var photo by mutableStateOf<Photo?>(null)
    private var sharing by mutableStateOf<Sharing?>(null)

    init {
        (itemView as ComposeView).setContent { look?.let { PostRow(it, photo, sharing, pictures, this) } }
    }

    fun bind(post: Post) {
        this.post = post
        look = PostLook(post)
        // As before, a picture without its size crashes
        photo = if (post.isImagePost) Photo(post.image, post.imageSize!!.run { IntSize(width, height) }, post.imageBase64, ++times) else null
    }

    override fun person() {
        if (post.privacy == 0) activity.addFragmentToContainer(TaptUserProfileFragment.newInstance(post.userName, post.userId))
    }

    override fun like() {
        post.isPostLiked = !post.isPostLiked
        if (post.isPostLiked) post.incrementLikes() else post.decrementLikes()
        look = PostLook(post)
        val me = activity.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, 0).getString("userID", "")
        TaptSocket.getInstance()?.emit(API_Methods.VERSION + ":posts:like", JSONObject().put("user", me).put("room", post.id))
    }

    override fun comments() {
        activity.addFragmentToContainer(FeedDetailPage.newInstance(post, true))
    }

    override fun options() = actions.clickedOptions(post, bindingAdapterPosition)

    override fun wholePhoto() {
        if (post.type == Post.POST_TYPE_STATUS) return
        SingleVideoPlaybackManager.getInstance().stopPlayback()
        val address = (if (post.type == Post.POST_TYPE_VIDEO) post.videoUrl else post.image).orEmpty().toUri()
        (activity as MainActivity).addFragmentOnTop(ViewFullScreenFragment.newInstance(address, post.type), ImageFeedHolder.FULL_VIEW)
        // The list doesn't move under the finger that is still down
        itemView.parent?.requestDisallowInterceptTouchEvent(true)
    }

    override fun share() {
        sharing = Sharing(0)
        actions.startShare(post) { progress -> itemView.post { showProgress(progress) } }
    }

    private fun showProgress(progress: Int) {
        sharing = when (progress) {
            FAILED -> Sharing(100, "X", R.color.red)
            100 -> Sharing(100, "✓", R.color.green_color)
            else -> Sharing(progress)
        }
        if (progress == FAILED) {
            CustomSnackbar.make(activity.findViewById(android.R.id.content), "Share Failed", CustomSnackbar.LENGTH_SHORT)
                .setBackgroundColor(R.color.white).show()
        }
        if (progress == FAILED || progress == 100) itemView.postDelayed({ sharing = null }, 1500)
    }

    private companion object {
        const val FAILED = -1
    }
}

internal class PollRowHolder(parent: ViewGroup, private val onVote: PollViewHolder.OnVote?) : RecyclerView.ViewHolder(row(parent)) {

    private val activity = parent.context as BaseTaptActivity
    private lateinit var poll: Poll

    private var look by mutableStateOf<PollLook?>(null)

    init {
        (itemView as ComposeView).setContent { look?.let { PollRow(it, ::vote, ::comments) } }
    }

    fun bind(poll: Poll) {
        this.poll = poll
        look = PollLook(poll)
    }

    private fun vote(choice: PollChoiceItem) {
        if (poll.votedFor != null) return
        val socket = TaptSocket.getInstance()
        if (socket?.socketConnected() != true) return Utils.showBadConnectionToast(activity)
        socket.emit(API_Methods.VERSION + ":polls:vote", JSONObject().put("poll", poll.id).put("vote", choice.id))
        poll.votedFor = choice.id
        poll.incrementTotalCount()
        choice.incrementVotes()
        look = PollLook(poll)
        onVote?.onVote()
    }

    private fun comments() {
        activity.addFragmentToContainer(FeedDetailPage.newInstance(poll))
    }
}
