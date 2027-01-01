package com.linute.linute.MainContent.FeedDetailFragment

import android.graphics.Bitmap
import android.net.Uri
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.linute.linute.Compose.CenterOfAPlace
import com.linute.linute.Compose.plainText
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.VideoClasses.TextureVideoView

/** @param content the picture or video, below the word and the icon */
@Composable
internal fun FullScreen(isLoading: Boolean, isPaused: Boolean, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), CenterOfAPlace) {
        content()
        if (isPaused) Image(painterResource(R.drawable.ic_cinema), null, Modifier.size(40.dp))
        if (isLoading) Text("loading...", style = plainText(20.sp).copy(color = Color.White))
    }
}

/** Two fingers zoom, one moves it. */
@Composable
internal fun FullScreenPicture(link: Uri?, onLoaded: () -> Unit) {
    val context = LocalContext.current
    val pictures = remember(context) { Glide.with(context) }
    AndroidView(
        factory = { ZoomImageView(it).also { view -> pictures.asBitmap().load(link).listener(Loaded(onLoaded)).into(view) } },
        modifier = Modifier.fillMaxSize(),
        onRelease = { pictures.clear(it) },
    )
}

private class Loaded(private val then: () -> Unit) : RequestListener<Bitmap> {

    override fun onResourceReady(picture: Bitmap, model: Any, target: Target<Bitmap>?, source: DataSource, isFirst: Boolean): Boolean {
        then()
        return false
    }

    override fun onLoadFailed(e: GlideException?, model: Any?, target: Target<Bitmap>, isFirst: Boolean) = false
}

/** As large as fits, in the middle. */
@Composable
internal fun FullScreenVideo(video: TextureVideoView) = AndroidView(
    factory = { FrameLayout(it).apply { addView(video, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER)) } },
    modifier = Modifier.fillMaxSize(),
)
