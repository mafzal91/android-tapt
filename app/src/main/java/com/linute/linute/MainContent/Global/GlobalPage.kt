package com.linute.linute.MainContent.Global

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.linute.linute.Compose.BarIcon
import com.linute.linute.Compose.CenterOfAPage
import com.linute.linute.Compose.CenterOfAPlace
import com.linute.linute.Compose.CenterOfARow
import com.linute.linute.Compose.Menu
import com.linute.linute.Compose.MenuIcon
import com.linute.linute.Compose.TaptFonts
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.Compose.TaptToolbar
import com.linute.linute.Compose.plainText
import com.linute.linute.MainContent.Global.Articles.Article
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.RoundImageView
import com.linute.linute.UtilsAndHelpers.Utils

/**
 * @param messages that are new, or null for none
 * @param updates the same
 */
@Composable
internal fun GlobalBar(
    menu: Menu,
    messages: Int?,
    updates: Int?,
    onMenu: () -> Unit,
    onBar: () -> Unit,
    onChats: () -> Unit,
    onUpdates: () -> Unit,
) = TaptToolbar("Global", onMenu, onBar = onBar, icon = { MenuIcon(menu) }) {
    BarIcon(R.drawable.ic_action_chat, messages, onChats)
    BarIcon(R.drawable.ic_action_update, updates, onUpdates)
}

@Composable
internal fun Global(items: List<GlobalChoiceItem>, scroll: LazyListState, onOpen: (GlobalChoiceItem) -> Unit) {
    val (tiles, rest) = remember(items) { items.partition { it.isTile() } }
    val rows = rest.size + 1
    // A list that became much shorter starts at its top
    SideEffect { if (scroll.firstVisibleItemIndex >= rows) scroll.requestScrollToItem(0) }

    LazyColumn(Modifier.fillMaxSize().nestedScroll(rememberNestedScrollInteropConnection()), scroll) {
        item { Row { tiles.forEach { Tile(it, onOpen) } } }
        items(rest, contentType = { it.type }) {
            if (it.type == GlobalChoiceItem.TYPE_SECTION_TEXT) Heading(it.title) else Card(it, onOpen)
        }
    }
}

private fun GlobalChoiceItem.isTile() = type == GlobalChoiceItem.TYPE_HEADER_HOT || type == GlobalChoiceItem.TYPE_HEADER_FRIEND

/** Hottest or Friends. The two share a line. */
@Composable
private fun RowScope.Tile(tile: GlobalChoiceItem, onOpen: (GlobalChoiceItem) -> Unit) {
    val color = if (tile.type == GlobalChoiceItem.TYPE_HEADER_FRIEND) R.color.global_friend else R.color.global_hot
    Column(
        Modifier.weight(1f).raised(colorResource(color)).height(80.dp).clickable { onOpen(tile) },
        Arrangement.Center,
        CenterOfAPage,
    ) {
        Capitals(tile.title, titleStyle())
        tile.newPostsText()?.let { Text(it, Modifier.alpha(0.7f), style = plainText(16.sp).copy(color = Color.White, shadow = SHADOW)) }
    }
}

/** A little above the page, with a shadow. */
@Composable
private fun Modifier.raised(color: Color): Modifier {
    val shape = RoundedCornerShape(2.dp)
    return padding(4.dp).shadow(4.dp, shape, clip = false).background(color, shape)
}

@Composable
private fun Heading(title: String) {
    val side = dimensionResource(R.dimen.activity_horizontal_margin)
    Row(Modifier.padding(horizontal = side, vertical = dimensionResource(R.dimen.half_margin)), verticalAlignment = CenterOfARow) {
        val line = Modifier.weight(1f).height(1.dp).background(colorResource(R.color.seperator_color))
        Spacer(line)
        Capitals(title, plainText().copy(color = Color(0xFF00C2F9)), Modifier.padding(horizontal = side), maxLines = 1)
        Spacer(line)
    }
}

/**
 * A trend or an article. Its title is over a dark shade, so it doesn't run into text printed on the
 * picture. Under it is a trend's description or an article's source.
 */
@Composable
private fun Card(item: GlobalChoiceItem, onOpen: (GlobalChoiceItem) -> Unit) {
    Box(Modifier.raised(colorResource(R.color.seperator_color)).fillMaxWidth().height(128.dp).clickable { onOpen(item) }) {
        Picture(item, Modifier.fillMaxSize())
        Words(item, Modifier.align(Alignment.BottomStart))
        if (item is Article) {
            Views(item.numberOfViews, Modifier.align(Alignment.TopStart))
            PlayArrow(Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun Picture(item: GlobalChoiceItem, modifier: Modifier) {
    val context = LocalContext.current
    val pictures = remember(context) { Glide.with(context) }
    val corner = with(LocalDensity.current) { 8.dp.roundToPx() }
    AndroidView(
        factory = { RoundImageView(it).apply { setCornerRadius(corner) } },
        modifier = modifier,
        onReset = {}, // the list uses the view again for another one
        onRelease = { pictures.clear(it) },
        update = {
            // Articles send a full URL, trends a file name, and a trend without an image null.
            // A trend with no image is a dark card, as on iOS.
            val image = item.imageUrl
            pictures.load(if (image == null || image.startsWith("http")) image else Utils.getTrendsImageURL(image))
                .dontAnimate()
                .centerCrop()
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                .placeholder(if (item is Article) R.color.seperator_color else R.color.darkPrimary)
                .into(it)
        },
    )
}

@Composable
private fun Words(item: GlobalChoiceItem, modifier: Modifier) {
    val side = dimensionResource(R.dimen.activity_horizontal_margin)
    // At the start of the card, also for English on a phone in Arabic
    val start = if (LocalLayoutDirection.current == LayoutDirection.Ltr) TextAlign.Left else TextAlign.Right
    Layout(
        content = {
            Capitals(item.title, titleStyle().copy(textAlign = start), maxLines = 2)
            item.cardSubtitle()?.let {
                Text(
                    it,
                    // A source fits on one line; a description gets two
                    maxLines = if (item is Article) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    style = plainText().copy(color = Color.White, textAlign = start),
                )
            }
        },
        modifier = modifier
            .background(SHADE, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
            .padding(start = side, end = side, bottom = 10.dp)
            .clipToBounds(),
    ) { texts, constraints ->
        val lines = texts.map { it.measure(constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)) }
        val height = lines.sumOf { it.height }
        // The shade begins above the text. Two lines over two lines are taller than the card
        // has room for; then this space is what shrinks, so no line is cut off
        val above = (constraints.maxHeight - height).coerceIn(0, 32.dp.roundToPx())
        layout(constraints.maxWidth, minOf(above + height, constraints.maxHeight)) {
            var y = above
            lines.forEach {
                it.place(0, y)
                y += it.height
            }
        }
    }
}

@Composable
private fun Views(number: Int, modifier: Modifier) {
    Row(
        modifier
            .padding(dimensionResource(R.dimen.half_margin))
            .background(Color(0x80000000), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = CenterOfARow,
    ) {
        Image(painterResource(R.drawable.ic_book), null, Modifier.padding(end = 6.dp).size(16.dp))
        Text("$number", style = plainText().copy(color = Color.White))
    }
}

/** In the middle of a line without words, which is higher than the arrow with a large font. */
@Composable
private fun PlayArrow(modifier: Modifier) {
    Box(modifier.padding(end = dimensionResource(R.dimen.half_margin)), CenterOfAPlace) {
        Text("", Modifier.clearAndSetSemantics {}, style = plainText())
        Image(painterResource(R.drawable.ic_action_av_play_arrow), null)
    }
}

/** Seen in capitals, and read aloud as it was written. */
@Composable
private fun Capitals(words: String, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    Text(
        words.uppercase(LocalConfiguration.current.locales[0]),
        modifier.clearAndSetSemantics { text = AnnotatedString(words) },
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = style,
    )
}

@Composable
private fun titleStyle() = plainText(26.sp).copy(
    color = Color.White,
    fontFamily = TaptFonts.abadi(),
    fontWeight = FontWeight.ExtraBold, // also for letters that the font doesn't have
    shadow = SHADOW,
)

@Composable
internal fun NothingIsTrending() = Box(Modifier.fillMaxSize(), CenterOfAPlace) {
    Text("Nothing is trending right now", Modifier.fillMaxWidth(), style = plainText(16.sp).copy(textAlign = TextAlign.Center))
}

private val SHADOW = Shadow(Color(0x59000000), Offset(0f, 2f), blurRadius = 1f)

/** Dark at the bottom, still dark at the first line of the title, clear at the top. */
private val SHADE = Brush.verticalGradient(0f to Color.Transparent, 0.4f to Color(0x99000000), 1f to Color(0xB3000000))

@Preview(showBackground = true, widthDp = 360, heightDp = 400)
@Composable
private fun GlobalPreview() {
    TaptTheme {
        Column {
            GlobalBar(Menu.WITH_NEWS, 7, 120, {}, {}, {}, {})
            val trend = GlobalChoiceItem("Back to school", "Show us how you spend your first week", null, "id")
            Global(GlobalSections.build(listOf(trend), emptyList()), rememberLazyListState()) {}
        }
    }
}
