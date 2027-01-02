package com.linute.linute.MainContent.DiscoverFragment

import android.content.Context
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toDrawable
import com.bumptech.glide.RequestManager
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.linute.linute.Compose.CenterOfAPage
import com.linute.linute.Compose.CenterOfAPlace
import com.linute.linute.Compose.CenterOfARow
import com.linute.linute.Compose.Face
import com.linute.linute.Compose.plainText
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.RingProgressView
import com.linute.linute.UtilsAndHelpers.Utils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos

// The rows of the feed without a video. They look up their colors themselves and need no theme, since
// each row is a little screen of its own in the old list, and a theme for each makes scrolling slower.

/** What a row shows of a post, which itself doesn't tell when it changes. */
internal data class PostLook(
    val id: String,
    val name: String,
    val face: String,
    val time: String,
    val isPrivacyChanged: Boolean,
    val words: String,
    val likes: String,
    val isLiked: Boolean,
    val comments: Int,
) {
    constructor(post: Post) : this(
        post.id.orEmpty(), post.userName.orEmpty(), post.userImage.orEmpty(), post.postTime, post.isPrivacyChanged,
        post.title.orEmpty(), post.numLike, post.isPostLiked, post.numOfComments,
    )
}

/**
 * @param time of showing it. The next one asks for the picture again, when it didn't load
 * @param tiny a copy to show while the real one loads
 */
internal data class Photo(val address: String?, val size: IntSize, val tiny: String?, val time: Int) {
    fun heightFor(width: Int) = (width.toFloat() * size.height / size.width).toInt()
}

/** The ring in place of the icon to share. */
internal data class Sharing(val progress: Int, val text: String? = null, val color: Int = R.color.blue_color)

/** What a finger can do on a row. */
internal interface PostTaps {
    fun person()
    fun like()
    fun comments()
    fun share()
    fun options()
    fun wholePhoto()
}

/** @param photo null for a post with words */
@Composable
internal fun PostRow(post: PostLook, photo: Photo?, sharing: Sharing?, pictures: RequestManager, taps: PostTaps) {
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        Owner(post, taps::person)
        if (photo != null) {
            Line()
            PhotoOfAPost(post.id, photo, pictures, onDoubleTap = { if (!post.isLiked) taps.like() }, taps::wholePhoto)
        } else {
            Words(post.id, post.words, taps::like)
        }
        Buttons {
            Row(
                Modifier
                    .fillMaxHeight()
                    .toggleable(post.isLiked, null, null, role = Role.Checkbox) { taps.like() }
                    .widthIn(min = 48.dp)
                    .padding(start = dimensionResource(R.dimen.activity_horizontal_margin), end = dimensionResource(R.dimen.half_margin)),
                verticalAlignment = CenterOfARow,
            ) { IconAndNumber(if (post.isLiked) R.drawable.ic_fire else R.drawable.ic_fire_off, post.likes) }
            CommentsButton(
                post.comments, taps::comments,
                inside = Modifier.padding(start = dimensionResource(R.dimen.half_margin), end = dimensionResource(R.dimen.activity_horizontal_margin)),
            )
            ShareButton(sharing, taps::share)
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = AbsoluteAlignment.CenterRight) { Dots(taps::options) }
        }
    }
}

@Composable
private fun Owner(post: PostLook, onPerson: () -> Unit) {
    val margin = dimensionResource(R.dimen.activity_horizontal_margin)
    val side = dimensionResource(R.dimen.profile_image_radius)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = CenterOfARow) {
        Box {
            Face(post.face, Modifier.padding(start = margin).size(side).tap(onPerson))
            if (post.isPrivacyChanged) {
                Image(painterResource(R.drawable.ic_revealed_icon), null, Modifier.align(AbsoluteAlignment.BottomRight).size(16.dp))
            }
        }
        Text(
            post.name,
            Modifier.absolutePadding(left = 10.dp).weight(1f).tap(onPerson),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = plainText(16.sp).copy(color = colorResource(R.color.user_name_blue), fontWeight = FontWeight.Bold),
        )
        Text(post.time, Modifier.padding(end = margin), maxLines = 1, style = numbers())
    }
}

/** Two quick taps, also beside the words, change the like. As before, a third one changes it back. */
@Composable
private fun Words(post: String, words: String, onDoubleTap: () -> Unit) {
    var last by remember(post) { mutableLongStateOf(-DOUBLE_TAP) }
    Box(
        Modifier.fillMaxWidth().tap {
            val now = SystemClock.uptimeMillis()
            if (now - last < DOUBLE_TAP) onDoubleTap()
            last = now
        },
    ) {
        Text(
            words,
            Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = dimensionResource(R.dimen.activity_vertical_margin)),
            style = plainText().copy(color = colorResource(R.color.fifty_black), textAlign = TextAlign.Center),
        )
    }
}

/** As wide as the row. Two quick taps send a red wave over it. */
@Composable
private fun PhotoOfAPost(post: String, photo: Photo, pictures: RequestManager, onDoubleTap: () -> Unit, onLongPress: () -> Unit) {
    val scope = rememberCoroutineScope()
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val longPress by rememberUpdatedState(onLongPress)
    val wave = remember { Wave() }

    CompositionLocalProvider(LocalViewConfiguration provides PatientFinger(LocalViewConfiguration.current)) {
        Box(
            Modifier
                .background(colorResource(R.color.seperator_color))
                .layout { content, space ->
                    val placed = content.measure(Constraints.fixed(space.maxWidth, photo.heightFor(space.maxWidth)))
                    layout(placed.width, placed.height) { placed.place(0, 0) }
                }
                .pointerInput(post) { // not half on one post and half on the next
                    detectTapGestures(
                        onDoubleTap = {
                            scope.launch { wave.roll(it) }
                            doubleTap()
                        },
                        onLongPress = { longPress() },
                    )
                }
                .drawWithContent {
                    drawContent()
                    with(wave) { draw() }
                },
        ) {
            AndroidView(
                factory = ::PhotoView,
                modifier = Modifier.fillMaxSize(),
                onReset = {}, // the list uses it again for another post
                onRelease = { pictures.clear(it.picture) },
                update = { it.show(photo, pictures) },
            )
        }
    }
}

/**
 * The picture, and a wheel until it is there. A view of its own, because Glide tells the first listener
 * again when the same picture is asked for a second time. So the listener belongs to the view, not to a post.
 */
private class PhotoView(context: Context) : FrameLayout(context), RequestListener<Drawable> {
    val picture = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_XY }
    private val wheel = ProgressBar(context)

    init {
        addView(picture, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(wheel, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    fun show(photo: Photo, pictures: RequestManager) {
        wheel.visibility = VISIBLE
        val width = resources.displayMetrics.widthPixels
        pictures.load(photo.address)
            .diskCacheStrategy(DiskCacheStrategy.DATA)
            .dontAnimate()
            .override(width, photo.heightFor(width).coerceAtLeast(1)) // the view still has the size of the post before
            .placeholder(photo.tiny?.let { Utils.decodeImageBase64(it)?.toDrawable(resources) })
            .listener(this)
            .into(picture)
    }

    /** As before, the wheel turns on. */
    override fun onLoadFailed(e: GlideException?, model: Any?, target: Target<Drawable>, isFirstResource: Boolean) = false

    override fun onResourceReady(drawable: Drawable, model: Any, target: Target<Drawable>?, source: DataSource, isFirstResource: Boolean): Boolean {
        wheel.visibility = GONE
        return false
    }
}

/** Opens from the finger to the farthest corner, and fades away. */
private class Wave {
    private var start by mutableStateOf(Offset.Zero)
    private val size = Animatable(0f)
    private val strength = Animatable(0f)

    suspend fun roll(at: Offset) {
        start = at
        size.snapTo(0f)
        strength.snapTo(0.33f)
        size.animateTo(1f, tween(300, easing = SlowAtBothEnds))
        strength.animateTo(0f, tween(300, easing = SlowAtBothEnds))
    }

    fun DrawScope.draw() {
        if (strength.value == 0f) return
        val farthest = Offset(maxOf(start.x, this.size.width - start.x), maxOf(start.y, this.size.height - start.y)).getDistance()
        clipRect { drawCircle(Color(0xFFEA294C), farthest * this@Wave.size.value, start, strength.value) }
    }
}

/** As the animations of Android's views. */
private val SlowAtBothEnds = Easing { cos((it + 1) * PI).toFloat() / 2 + 0.5f }

/** Newer phones see a long press after 400 already. */
private class PatientFinger(other: ViewConfiguration) : ViewConfiguration by other {
    override val longPressTimeoutMillis get() = 500L
}

/** What a row shows of a poll. */
internal class PollLook(poll: Poll) {
    val title = poll.title
    val votes = poll.totalCount
    val comments = poll.numberOfComments
    val choices = poll.pollChoiceItems.map { ChoiceLook(it, poll) }
}

/** @param filled in hundredths */
internal class ChoiceLook(val item: PollChoiceItem, poll: Poll) {
    val isVoted = poll.votedFor != null
    val isMine = poll.votedFor == item.id
    val text = if (isVoted) "${item.mOptionText} (${item.votes})" else item.mOptionText
    val filled = if (isVoted) (item.votes.toFloat() / poll.totalCount * 100).toInt().coerceIn(0, 100) else 0 // none of none is 0
}

@Composable
internal fun PollRow(poll: PollLook, onVote: (PollChoiceItem) -> Unit, onComments: () -> Unit) {
    val margin = dimensionResource(R.dimen.activity_horizontal_margin)
    Column(Modifier.fillMaxWidth().background(Color.White), horizontalAlignment = CenterOfAPage) {
        Text(
            poll.title,
            Modifier.padding(margin),
            style = plainText().copy(color = colorResource(R.color.user_name_blue), fontWeight = FontWeight.Bold),
        )
        poll.choices.forEach { Choice(it) { onVote(it.item) } }
        Buttons {
            Row(
                Modifier.absolutePadding(left = margin).fillMaxHeight().widthIn(min = 48.dp),
                verticalAlignment = CenterOfARow,
            ) { IconAndNumber(R.drawable.ic_team, "${poll.votes}") }
            CommentsButton(poll.comments, onComments, Modifier.padding(start = margin))
        }
    }
}

/** More words than fit go over its edge. */
@Composable
private fun Choice(choice: ChoiceLook, onClick: () -> Unit) {
    val gray = colorResource(R.color.inactive_grey)
    Box(Modifier.fillMaxWidth().tap(onClick).padding(4.dp).heightIn(min = 32.dp), CenterOfAPlace) {
        // Without a color of its own it stays gray, and never fills up
        val color = if (choice.isVoted && choice.item.mColor != 0) Color(choice.item.mColor) else gray
        val isEmpty = choice.item.mColor == 0
        Box(
            Modifier.fillMaxWidth().height(32.dp).semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(choice.filled.toFloat(), 0f..100f)
            }.drawBehind {
                val corner = CornerRadius(4.dp.roundToPx().toFloat())
                val edge = 2.dp.roundToPx().toFloat()
                drawRoundRect(color, Offset(edge / 2, edge / 2), Size(size.width - edge, size.height - edge), corner, Stroke(edge))
                if (choice.filled == 0 || isEmpty) return@drawBehind
                val end = size.width - size.width.toInt() * (100 - choice.filled) / 100
                val isMirrored = layoutDirection == LayoutDirection.Rtl
                clipRect(left = if (isMirrored) size.width - end else 0f, right = if (isMirrored) size.width else end) {
                    drawRoundRect(color, cornerRadius = corner)
                }
            },
        )
        Text(
            choice.text,
            style = plainText().copy(
                color = if (choice.isVoted) colorResource(R.color.eighty_black) else gray,
                fontWeight = if (choice.isMine && choice.isVoted) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

// Under both kinds of rows

/** From left to right, in Arabic too. */
@Composable
private fun Buttons(buttons: @Composable RowScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().height(dimensionResource(R.dimen.feed_item_bar_height))) {
        Line()
        Row(Modifier.fillMaxSize(), Arrangement.Absolute.Left, CenterOfARow, content = buttons)
    }
}

@Composable
private fun Line() = Box(Modifier.fillMaxWidth().height(1.dp).background(colorResource(R.color.seperator_color)))

@Composable
private fun IconAndNumber(@DrawableRes icon: Int, number: String, tint: ColorFilter? = null) {
    Image(
        painterResource(icon), null,
        Modifier.absolutePadding(right = 4.dp).size(dimensionResource(R.dimen.feed_detail_action_size)),
        contentScale = ContentScale.FillBounds, colorFilter = tint,
    )
    Text(number, maxLines = 1, style = numbers())
}

/** Paler for a moment after a tap. */
@Composable
private fun CommentsButton(comments: Int, onClick: () -> Unit, modifier: Modifier = Modifier, inside: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var isTapped by remember { mutableStateOf(false) }
    val gray = colorResource(R.color.inactive_grey)
    Row(
        modifier
            .fillMaxHeight()
            .alpha(if (isTapped) 0.5f else 1f)
            .tap {
                scope.launch {
                    isTapped = true
                    delay(500)
                    isTapped = false
                }
                onClick()
            }
            .widthIn(min = 48.dp)
            .then(inside),
        verticalAlignment = CenterOfARow,
    ) {
        IconAndNumber(R.drawable.ic_comment, "$comments", if (comments > 0) null else ColorFilter.tint(gray, BlendMode.SrcAtop))
    }
}

/** As before, the number of shares is left out. */
@Composable
private fun ShareButton(sharing: Sharing?, onClick: () -> Unit) {
    Row(
        Modifier.padding(start = dimensionResource(R.dimen.activity_horizontal_margin)).fillMaxHeight().tap(onClick).widthIn(min = 48.dp),
        verticalAlignment = CenterOfARow,
    ) {
        val aside = Modifier.absolutePadding(right = 4.dp)
        if (sharing == null) {
            Image(painterResource(R.drawable.ic_share_gray), null, aside.size(dimensionResource(R.dimen.feed_detail_action_size)))
        } else {
            val color = colorResource(sharing.color)
            AndroidView({ RingProgressView(it, null) }, aside.size(24.dp)) {
                it.setColor(color.toArgb())
                it.setProgress(sharing.progress)
                it.setText(sharing.text)
            }
        }
    }
}

@Composable
private fun Dots(onClick: () -> Unit) {
    Image(
        painterResource(R.drawable.ic_hardware_keyboard_control), null,
        Modifier
            .padding(end = dimensionResource(R.dimen.activity_horizontal_margin))
            .tap(onClick)
            .size(34.dp)
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
    )
}

@Composable
private fun numbers() = plainText(12.sp).copy(color = colorResource(R.color.twentyfive_black))

/** Nothing shows that it is pressed, as before. */
private fun Modifier.tap(onClick: () -> Unit) = clickable(interactionSource = null, indication = null, onClick = onClick)

private const val DOUBLE_TAP = 300L
