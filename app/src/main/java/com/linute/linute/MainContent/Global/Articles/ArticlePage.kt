package com.linute.linute.MainContent.Global.Articles

import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.view.View
import android.view.ViewGroup.LayoutParams
import android.webkit.WebView
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.bumptech.glide.Glide
import com.linute.linute.Compose.BottomOfAPage
import com.linute.linute.Compose.Capitals
import com.linute.linute.Compose.CenterOfARow
import com.linute.linute.Compose.TaptToolbar
import com.linute.linute.Compose.plainText
import com.linute.linute.MainContent.Global.Articles.ArticleElement.ElementTypes
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.Utils
import kotlinx.coroutines.launch

/** What can change while the article is open. */
internal data class ArticleNumbers(val likes: String, val isLiked: Boolean, val comments: Int, val views: Int) {
    constructor(article: Article) :
        this(article.numberOfLikes, article.isPostLiked, article.numberOfComments, article.numberOfViews)
}

/** @param article null while it loads. Then there are only the bar and the buttons. */
@Composable
internal fun ArticlePage(
    article: Article?,
    numbers: ArticleNumbers?,
    onBack: () -> Unit,
    onLike: () -> Unit,
    onComments: () -> Unit,
) {
    Column {
        TaptToolbar(article?.title.orEmpty(), onBack, elevation = 4.dp)
        Box(Modifier.fillMaxSize()) {
            val scroll = rememberLazyGridState()
            if (article != null && numbers != null) {
                LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), scroll, PaddingValues(bottom = 70.dp)) {
                    item(span = { GridItemSpan(2) }) { Top(article, numbers, onLike, onComments) }
                    items(
                        article.elements,
                        // An author and a date share a line
                        span = { GridItemSpan(if (it.type == ElementTypes.AUTHOR || it.type == ElementTypes.DATE) 1 else 2) },
                        contentType = { it.type },
                    ) { Element(it) }
                }
            }
            Buttons(scroll, onLike, onComments, Modifier.align(BottomOfAPage))
        }
    }
}

// Above the article

@Composable
private fun Top(article: Article, numbers: ArticleNumbers, onLike: () -> Unit, onComments: () -> Unit) {
    Column {
        Capitals(
            article.title,
            bold(32.sp, colorResource(R.color.pure_black)),
            Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 8.dp),
        )
        AuthorAndDate(article)
        Row(Modifier.padding(4.dp), verticalAlignment = CenterOfARow) {
            Icon(if (numbers.isLiked) R.drawable.ic_fire else R.drawable.ic_fire_off, Modifier.clickable(null, null, onClick = onLike))
            Number(numbers.likes)
            Icon(
                R.drawable.ic_comment,
                Modifier.offset(y = 2.dp).clickable(null, null, onClick = onComments),
                if (numbers.comments > 0) null else ColorFilter.tint(colorResource(R.color.inactive_grey), BlendMode.SrcAtop),
            )
            Number("${numbers.comments}")
            Icon(R.drawable.ic_book, Modifier.offset(y = 2.dp))
            Number("${numbers.views}")
        }
    }
}

/** On the left in every language. The line is as high as the author, and cuts off a date without room. */
@Composable
private fun AuthorAndDate(article: Article) {
    Layout(
        content = {
            Text(article.author, style = bold(18.sp, colorResource(R.color.user_name_blue)))
            Text(article.date, style = condensed(14.sp, GREY).copy(textAlign = TextAlign.Right))
        },
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp, end = 8.dp).clipToBounds(),
    ) { (authorText, dateText), constraints ->
        val space = 8.dp.roundToPx()
        val author = authorText.measure(constraints.copy(minWidth = 0))
        val date = dateText.measure(Constraints(maxWidth = (constraints.maxWidth - author.width - space).coerceAtLeast(0)))
        layout(constraints.maxWidth, author.height) {
            author.place(0, 0)
            date.place(author.width + space, ((author.height - date.height) / 2).coerceAtLeast(0))
        }
    }
}

@Composable
private fun Icon(@DrawableRes picture: Int, modifier: Modifier, color: ColorFilter? = null) =
    Image(painterResource(picture), null, Modifier.absolutePadding(left = 8.dp).then(modifier).size(24.dp), colorFilter = color)

@Composable
private fun Number(number: String) = Text(number, Modifier.padding(8.dp), style = plainText())

// The article

@Composable
private fun Element(element: ArticleElement) {
    val words = element.content
    when (element.type) {
        ElementTypes.TITLE -> Box { Capitals(words, bold(36.sp, colorResource(R.color.pure_black)), Modifier.padding(8.dp)) }
        ElementTypes.HEADER -> Words(words, plainText(22.sp).copy(color = Color(0xDE000000)), Modifier.padding(4.dp))
        ElementTypes.PARAGRAPH -> Words(words, condensed(14.sp, Color(0xFF4A4A4A)), Modifier.padding(8.dp))
        ElementTypes.QUOTE, ElementTypes.CAPTION, ElementTypes.ATTRIBUTION -> Words(words, plainText())
        ElementTypes.AUTHOR -> Words(words, bold(16.sp, colorResource(R.color.user_name_blue)).copy(textAlign = TextAlign.Left))
        ElementTypes.DATE -> Words(words, condensed(8.sp, GREY).copy(textAlign = TextAlign.Right))
        ElementTypes.LINK -> Link(words, (element as? ArticleLinkElement)?.link)
        ElementTypes.IMAGE -> Picture(element as ArticleMediaElement)
        ElementTypes.GIF -> Gif(Utils.getArticleImageUrl(words))
        ElementTypes.VIDEO -> Video(element as ArticleMediaElement)
        else -> Box { Text("ERROR [${element.type}] is not a valid element \n content: $words", style = plainText()) }
    }
}

@Composable
private fun Words(words: String, style: TextStyle, modifier: Modifier = Modifier) =
    Text(words, Modifier.fillMaxWidth().then(modifier), style = style)

/** Shows its address and opens it outside of the app. Any other address is only words. */
@Composable
private fun Link(words: String, link: String?) {
    val context = LocalContext.current
    val style = condensed(14.sp, colorResource(R.color.blue_color))
    if (link == null || !link.matches(WEB_ADDRESS)) return Words(words, style, Modifier.padding(8.dp))
    Words(
        link,
        style.copy(textDecoration = TextDecoration.Underline),
        Modifier
            .clickable(null, null) { context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri())) }
            .padding(8.dp),
    )
}

/** As wide as the page. Until it is there, its small preview is. */
@Composable
private fun Picture(element: ArticleMediaElement) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val pictures = remember(context) { Glide.with(context) }
    @Suppress("UseKtx") // toDrawable() makes none without a preview, and that shows an empty square
    val preview = remember(element) { BitmapDrawable(resources, Utils.decodeImageBase64(element.preload)) }
    AndroidView(
        factory = {
            ImageView(it).apply {
                adjustViewBounds = true
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        onReset = {}, // the list uses the view again for another one
        onRelease = { pictures.clear(it) },
        update = { pictures.load(Utils.getArticleImageUrl(element.content)).placeholder(preview).into(it) },
    )
}

/** The browser inside the app plays it. */
@Composable
private fun Gif(address: String) {
    // Scrolled away and back, it keeps its room while it loads again
    var height by rememberSaveable(LocalResources.current.displayMetrics.widthPixels) { mutableIntStateOf(0) }
    AndroidView(
        factory = {
            View.inflate(it, R.layout.article_element_gif, null).apply {
                findViewById<WebView>(R.id.gif).loadData(
                    "<html><body><img style='display:block; width:100%' src=\"$address\"></body></html>",
                    "text/html",
                    null,
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { height = it.height }
            .heightIn(min = with(LocalDensity.current) { height.toDp() }),
        onRelease = { it.findViewById<WebView>(R.id.gif).destroy() },
    )
}

/** Plays after a tap. Stops when it is scrolled away, or the page is left or in the background. */
@OptIn(UnstableApi::class)
@Composable
private fun Video(element: ArticleMediaElement) {
    val context = LocalContext.current
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var position by rememberSaveable { mutableLongStateOf(0) }

    DisposableEffect(element) {
        val made = articlePlayer(context, element).apply { seekTo(position) }
        player = made
        onDispose {
            position = made.currentPosition
            made.release()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        player?.let {
            position = it.currentPosition
            it.pause()
        }
    }

    val height = element.height.toFloat() / element.width * LocalResources.current.displayMetrics.widthPixels
    AndroidView(
        factory = { (View.inflate(it, R.layout.article_element_video, null) as PlayerView).apply { controllerShowTimeoutMs = 2000 } },
        modifier = Modifier.fillMaxWidth().height(with(LocalDensity.current) { height.toInt().toDp() }),
        onRelease = { it.player = null },
        update = { it.player = player },
    )
}

/** Loads the video and waits. Release it after use. */
fun articlePlayer(context: Context, video: ArticleElement): ExoPlayer {
    val name = video.content
    return ExoPlayer.Builder(context).build().apply {
        setMediaItem(MediaItem.fromUri(if ("http" in name) name else Utils.getArticleVideoUrl(name)))
        prepare()
    }
}

// The buttons at the bottom

@Composable
private fun Buttons(scroll: LazyGridState, onLike: () -> Unit, onComments: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier.padding(16.dp).height(52.dp).shadow(elevation(scroll), shape, clip = false).background(Color.White, shape),
    ) {
        Button(R.drawable.ic_fire, "Fire", onLike)
        Line()
        Button(R.drawable.ic_comment, "Comment", onComments)
        Line()
        Button(R.drawable.ic_share_gray, "Share") {} // it never did anything
    }
}

@Composable
private fun Button(@DrawableRes picture: Int, name: String, onClick: () -> Unit) {
    val fading = rememberCoroutineScope()
    val alpha = remember { Animatable(1f) }
    Row(
        Modifier
            .graphicsLayer { this.alpha = alpha.value }
            .clickable(null, null) {
                fading.launch {
                    alpha.snapTo(0.5f)
                    alpha.animateTo(1f, tween(300))
                }
                onClick()
            }
            .fillMaxHeight()
            .padding(4.dp),
        verticalAlignment = CenterOfARow,
    ) {
        Image(painterResource(picture), null, Modifier.size(36.dp).padding(8.dp))
        Text(name, Modifier.padding(4.dp), style = plainText(12.sp).copy(color = Color(0xFF1F2F42), textAlign = TextAlign.Center))
    }
}

@Composable
private fun Line() = Spacer(Modifier.padding(vertical = 8.dp).width(2.dp).fillMaxHeight().background(Color(0xFFE1E3E5)))

/** None once the end of the article is above the buttons. A much shorter article has more than usual. */
@Composable
private fun elevation(scroll: LazyGridState): Dp {
    val screen = LocalResources.current.displayMetrics.heightPixels
    val room = with(LocalDensity.current) { 140.dp.roundToPx() }
    val elevation by remember(scroll, screen, room) {
        derivedStateOf {
            val last = scroll.layoutInfo.run { visibleItemsInfo.lastOrNull()?.takeIf { it.index == totalItemsCount - 1 } }
            val free = if (last == null) 0 else (screen - last.offset.y - last.size.height).coerceAtLeast(0)
            val times = (room - free) / room
            4.dp * (times * times)
        }
    }
    return elevation
}

// The fonts

@Composable
private fun condensed(size: TextUnit, color: Color) = plainText(size).copy(color = color, fontFamily = CONDENSED)

@Composable
private fun bold(size: TextUnit, color: Color) = condensed(size, color).copy(fontWeight = FontWeight.Bold)

private val CONDENSED = DeviceFontFamilyName("sans-serif-condensed").let { FontFamily(Font(it), Font(it, FontWeight.Bold)) }

private val GREY = Color(0xFFA5A5A5)

private val WEB_ADDRESS = Regex("http://www\\..+")
