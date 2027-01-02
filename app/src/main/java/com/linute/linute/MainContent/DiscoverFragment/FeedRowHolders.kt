package com.linute.linute.MainContent.DiscoverFragment

import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.Remeasurement
import androidx.compose.ui.layout.RemeasurementModifier
import androidx.compose.ui.layout.SubcomposeLayout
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

/**
 * Compose shows a change one frame later. Here the list would draw the post before for a moment, when it uses
 * a row again. So this composes while it is measured, and what is drawn first is already the new one.
 */
private class RowView(parent: ViewGroup) : RemeasurementModifier {
    private var content by mutableStateOf<@Composable () -> Unit>({})
    private var layout: Remeasurement? = null

    val view = ComposeView(parent.context).apply {
        layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setContent {
            SubcomposeLayout(this@RowView) { space ->
                val row = subcompose(Unit, content).map { it.measure(space) }
                layout(space.maxWidth, row.maxOfOrNull { it.height } ?: 0) { row.forEach { it.place(0, 0) } }
            }
        }
    }

    override fun onRemeasurementAvailable(remeasurement: Remeasurement) {
        layout = remeasurement
    }

    fun show(row: @Composable () -> Unit) {
        content = row
        // One that comes back into the window is measured anyway
        if (view.isAttachedToWindow) layout?.forceRemeasure()
        view.getChildAt(0)?.requestLayout()
    }
}

/** A post with words or a picture. */
internal class PostRowHolder private constructor(
    private val row: RowView,
    private val pictures: RequestManager,
    private val actions: BaseFeedAdapter.PostAction,
) : RecyclerView.ViewHolder(row.view) {

    constructor(parent: ViewGroup, pictures: RequestManager, actions: BaseFeedAdapter.PostAction) : this(RowView(parent), pictures, actions)

    private val activity = itemView.context as BaseTaptActivity
    private var shown: Shown? = null
    private var times = 0
    private var sharing: Sharing? = null

    fun bind(post: Post) {
        // As before, a picture without its size crashes
        val photo = if (post.isImagePost) Photo(post.image, post.imageSize!!.run { IntSize(width, height) }, post.imageBase64, ++times) else null
        Shown(post, photo).also { shown = it }.draw()
    }

    /** What is drawn and what a tap is for come from here together. */
    private inner class Shown(private val post: Post, private val photo: Photo?) : PostTaps {

        fun draw() {
            if (shown !== this) return
            val look = PostLook(post)
            val sharing = sharing
            row.show { PostRow(look, photo, sharing, pictures, this) }
        }

        override fun person() {
            if (post.privacy == 0) activity.addFragmentToContainer(TaptUserProfileFragment.newInstance(post.userName, post.userId))
        }

        override fun like() {
            post.isPostLiked = !post.isPostLiked
            if (post.isPostLiked) post.incrementLikes() else post.decrementLikes()
            draw()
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
            showRing(Sharing(0))
            actions.startShare(post) { progress -> itemView.post { showProgress(progress) } }
        }
    }

    /** As before, the ring belongs to the row, also when it shows another post by now. */
    private fun showRing(ring: Sharing?) {
        sharing = ring
        shown?.draw()
    }

    private fun showProgress(progress: Int) {
        showRing(
            when (progress) {
                FAILED -> Sharing(100, "X", R.color.red)
                100 -> Sharing(100, "✓", R.color.green_color)
                else -> Sharing(progress)
            },
        )
        if (progress == FAILED) {
            CustomSnackbar.make(activity.findViewById(android.R.id.content), "Share Failed", CustomSnackbar.LENGTH_SHORT)
                .setBackgroundColor(R.color.white).show()
        }
        if (progress == FAILED || progress == 100) itemView.postDelayed({ showRing(null) }, 1500)
    }

    private companion object {
        const val FAILED = -1
    }
}

internal class PollRowHolder private constructor(
    private val row: RowView,
    private val onVote: PollViewHolder.OnVote?,
) : RecyclerView.ViewHolder(row.view) {

    constructor(parent: ViewGroup, onVote: PollViewHolder.OnVote?) : this(RowView(parent), onVote)

    private val activity = itemView.context as BaseTaptActivity
    private var shown: Poll? = null

    fun bind(poll: Poll) {
        shown = poll
        val look = PollLook(poll)
        row.show { PollRow(look, onVote = { vote(poll, it) }, onComments = { comments(poll) }) }
    }

    private fun vote(poll: Poll, choice: PollChoiceItem) {
        if (poll.votedFor != null) return
        val socket = TaptSocket.getInstance()
        if (socket?.socketConnected() != true) return Utils.showBadConnectionToast(activity)
        socket.emit(API_Methods.VERSION + ":polls:vote", JSONObject().put("poll", poll.id).put("vote", choice.id))
        poll.votedFor = choice.id
        poll.incrementTotalCount()
        choice.incrementVotes()
        if (shown === poll) bind(poll)
        onVote?.onVote()
    }

    private fun comments(poll: Poll) {
        activity.addFragmentToContainer(FeedDetailPage.newInstance(poll))
    }
}
