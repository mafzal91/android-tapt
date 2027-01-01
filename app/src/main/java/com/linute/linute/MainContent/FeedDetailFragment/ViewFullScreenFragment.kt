package com.linute.linute.MainContent.FeedDetailFragment

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.Fragment
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.MainContent.DiscoverFragment.Post
import com.linute.linute.UtilsAndHelpers.VideoClasses.SingleVideoPlaybackManager
import com.linute.linute.UtilsAndHelpers.VideoClasses.TextureVideoView

/**
 * A picture or video on the whole screen. Back closes it.
 *
 * Created by QiFeng on 6/13/16.
 */
class ViewFullScreenFragment : Fragment() {

    private var isLoading by mutableStateOf(true)
    private var isPaused by mutableStateOf(false)

    private var video: TextureVideoView? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        isLoading = true
        isPaused = false
        @Suppress("DEPRECATION") // the typed read needs Android 13
        val link = requireArguments().getParcelable<Uri>(LINK)
        // Not only pictures: an article's post shows its cover in the feed and has its own type
        val isVideo = requireArguments().getInt(TYPE) == Post.POST_TYPE_VIDEO
        val video = if (isVideo) play(link) else null
        this.video = video
        // Its background is also behind the bars of the phone. Taps end here, not on the page below
        return FrameLayout(requireContext()).apply {
            setBackgroundColor(Color.BLACK)
            fitsSystemWindows = true
            isClickable = true
            addView(ComposeView(context).apply {
                setContent {
                    TaptTheme {
                        FullScreen(isLoading, isPaused) {
                            if (video != null) FullScreenVideo(video) else FullScreenPicture(link) { isLoading = false }
                        }
                    }
                }
            })
        }
    }

    private fun play(link: Uri?) = TextureVideoView(requireContext()).apply {
        setOnPreparedListener {
            isLoading = false
            it.start()
        }
        setOnCompletionListener { if (!isPaused) it.start() }
        SingleVideoPlaybackManager.getInstance().playNewVideo(this, link)
    }

    override fun onResume() {
        super.onResume()
        requireActivity().window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
    }

    override fun onPause() {
        super.onPause()
        video?.run {
            pause()
            isPaused = true
            isLoading = false
        }
    }

    override fun onStop() {
        super.onStop()
        SingleVideoPlaybackManager.getInstance().stopPlayback()
        requireActivity().window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        video = null
    }

    companion object {
        private const val LINK = "uri_key"
        private const val TYPE = "type_key"

        /** @param type of the post */
        @JvmStatic
        fun newInstance(link: Uri?, type: Int) = ViewFullScreenFragment().apply {
            arguments = Bundle().apply {
                putParcelable(LINK, link)
                putInt(TYPE, type)
            }
        }
    }
}
