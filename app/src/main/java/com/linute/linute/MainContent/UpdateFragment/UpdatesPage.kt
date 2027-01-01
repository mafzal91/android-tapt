package com.linute.linute.MainContent.UpdateFragment

import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.linute.linute.Compose.AnonymousPicture
import com.linute.linute.Compose.CenterOfAPage
import com.linute.linute.Compose.CenterOfAPlace
import com.linute.linute.Compose.CenterOfARow
import com.linute.linute.Compose.ProfilePicture
import com.linute.linute.Compose.SmallWheel
import com.linute.linute.Compose.TaptButton
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.Compose.TaptToolbar
import com.linute.linute.Compose.plainText
import com.linute.linute.MainContent.UpdateFragment.Update.UpdateType
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.Utils

/** @param messages that are new, or null for none */
@Composable
internal fun UpdatesBar(messages: Int?, onBack: () -> Unit, onBar: () -> Unit, onChats: () -> Unit) =
    TaptToolbar("Updates", onBack, onBar = onBar) { ChatIcon(messages, onChats) }

@Composable
private fun ChatIcon(messages: Int?, onClick: () -> Unit) {
    Box(
        Modifier
            .size(dimensionResource(androidx.appcompat.R.dimen.abc_action_bar_default_height_material))
            .clickable(interactionSource = null, indication = ripple(bounded = false, color = Color.White), onClick = onClick),
    ) {
        Image(painterResource(R.drawable.ic_action_chat), null, Modifier.align(CenterOfAPlace).size(28.dp))
        if (messages != null) {
            val side = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1.dp else 0.dp
            NewOnes(
                if (messages < 100) "$messages" else "+",
                Modifier.align(AbsoluteAlignment.TopRight).absolutePadding(top = 12.dp, right = 12.dp + side),
            )
        }
    }
}

/** A white ring, blue inside, with the number on it. */
@Composable
private fun NewOnes(number: String, modifier: Modifier) {
    val blue = MaterialTheme.colorScheme.secondary
    val ring = with(LocalDensity.current) { 2.dp.roundToPx().toDp() }
    Box(modifier.size(16.dp), CenterOfAPlace) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(blue, (size.width - ring.toPx()) / 2)
            drawCircle(Color.White, (size.width - ring.toPx()) / 2, style = Stroke(ring.toPx()))
        }
        // As large as the ring allows, whatever the font size of the phone
        val size = with(LocalDensity.current) { 10.dp.toSp() }
        Text(number, style = plainText(size).copy(color = Color.White, fontWeight = FontWeight.Bold))
    }
}

/**
 * @param onPerson for a tap on the name or the picture of the person
 * @param onPicture for a tap on the post, or on the button to follow back
 */
@Composable
internal fun Updates(
    list: UpdatesList,
    onEnd: () -> Unit,
    onMarkAll: () -> Unit,
    onOpen: (Update) -> Unit,
    onPerson: (Update) -> Unit,
    onPicture: (Update) -> Unit,
) {
    // All read here: what is read further down changes first, and the list moves by the height of the wheel
    val recent = list.recent
    val older = list.older
    val hasMore = list.hasMore
    // Without a new one in between nothing moves, as it has always been
    val isGrowing = list.isGrowing
    fun LazyListScope.part(heading: String, isFirst: Boolean, updates: List<Update>) {
        if (updates.isEmpty()) return
        item(if (isFirst) "first" else "second") {
            Heading(heading, onMarkAll.takeIf { isFirst && list.hasUnread }, Modifier.makesRoom(this, isGrowing))
        }
        items(updates, { it.key }) { UpdateRow(it, onOpen, onPerson, onPicture, Modifier.makesRoom(this, isGrowing)) }
    }
    LazyColumn(Modifier.fillMaxSize().nestedScroll(rememberNestedScrollInteropConnection()), list.scroll) {
        part("RECENT", isFirst = true, recent)
        part("OLDER", isFirst = recent.isEmpty(), older)
        if (hasMore && recent.size + older.size > 0) item("more") {
            LaunchedEffect(recent, older) { onEnd() }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = CenterOfAPage) {
                SmallWheel(Modifier.padding(dimensionResource(R.dimen.activity_horizontal_margin)))
            }
        }
    }
}

/** The others make room first, then a new one appears. */
private fun Modifier.makesRoom(row: LazyItemScope, isGrowing: Boolean) = with(row) {
    animateItem(
        fadeInSpec = if (isGrowing) tween(120, delayMillis = 250) else null,
        placementSpec = if (isGrowing) tween(250) else null,
        fadeOutSpec = null,
    )
}

/**
 * Everything is in the middle, and then lower by the difference between the space above and below it,
 * as in a LinearLayout.
 *
 * @param onMarkAll null when nothing is unread
 */
@Composable
private fun Heading(text: String, onMarkAll: (() -> Unit)?, modifier: Modifier = Modifier) {
    val margin = dimensionResource(R.dimen.activity_horizontal_margin)
    Layout(
        content = {
            Text(
                text,
                Modifier.padding(horizontal = margin).fillMaxWidth(),
                style = plainText().copy(color = colorResource(R.color.fifty_black)),
            )
            if (onMarkAll != null) {
                Box(
                    Modifier
                        .clickable(interactionSource = null, indication = ripple(color = Color.Black), onClick = onMarkAll)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = margin),
                    CenterOfAPlace,
                ) {
                    Text(
                        stringResource(R.string.updates_mark_all_read),
                        style = plainText().copy(color = colorResource(R.color.user_name_blue)),
                    )
                }
            }
        },
        modifier = modifier,
    ) { parts, constraints ->
        val button = parts.getOrNull(1)?.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val title = parts[0].measure(Constraints.fixedWidth(constraints.maxWidth - (button?.width ?: 0)))
        val (above, below) = 4.dp.roundToPx() to 2.dp.roundToPx()
        val height = maxOf(title.height + above + below, (button?.height ?: 0) + below)
        layout(constraints.maxWidth, height) {
            title.placeRelative(0, (height - title.height) / 2 + above - below)
            button?.placeRelative(title.width, (height - button.height) / 2 + below)
        }
    }
}

@Composable
private fun UpdateRow(
    update: Update,
    onOpen: (Update) -> Unit,
    onPerson: (Update) -> Unit,
    onPicture: (Update) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .background(if (update.isRead) Color.Transparent else UNREAD)
            .clickable(interactionSource = null, indication = null) { onOpen(update) },
    ) {
        // In the margin of the picture, so that nothing moves when it goes
        if (!update.isRead) {
            val unread = stringResource(R.string.updates_unread)
            Box(
                Modifier
                    .align(MiddleOfTheStart)
                    .padding(start = 4.dp)
                    .size(8.dp)
                    .background(colorResource(R.color.user_name_blue), CircleShape)
                    .semantics { contentDescription = unread },
            )
        }
        Row {
            Box(Modifier.padding(12.dp)) {
                val face = Modifier.padding(4.dp).clickable(interactionSource = null, indication = null) { onPerson(update) }.size(40.dp)
                if (update.isAnon) AnonymousPicture(update.anonImage, face) else ProfilePicture(update.userProfileImageName, face)
                Image(painterResource(icon(update.updateType)), null, Modifier.align(Alignment.BottomEnd).size(16.dp))
            }
            Column(Modifier.weight(1f).padding(vertical = 16.dp)) {
                NameAndTime(if (update.isAnon) "Anonymous" else update.userFullName, Utils.getTimeAgoString(update.actionTime)) { onPerson(update) }
                val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
                Text(
                    update.description,
                    Modifier.fillMaxWidth(),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    // By the phone's language, and not by the words as elsewhere
                    style = plainText(12.sp).copy(colorResource(R.color.fifty_black), textAlign = if (isLtr) TextAlign.Left else TextAlign.Right),
                )
            }
            Box(Modifier.padding(16.dp).size(40.dp)) { Picture(update) { onPicture(update) } }
        }
    }
}

/** A long name pushes the time out of the row, as it has always been. */
@Composable
private fun NameAndTime(name: String, time: String, onName: () -> Unit) {
    Layout(
        content = {
            Text(
                name,
                Modifier.clickable(interactionSource = null, indication = null, onClick = onName),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = plainText(16.sp).copy(color = colorResource(R.color.user_name_blue)),
            )
            Text(time, style = plainText(12.sp).copy(color = colorResource(R.color.twentyfive_black)))
        },
        modifier = Modifier.fillMaxWidth().clipToBounds(),
    ) { (nameText, timeText), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val first = nameText.measure(loose)
        val second = timeText.measure(loose)
        val top = first[FirstBaseline] - second[FirstBaseline]
        layout(constraints.maxWidth, maxOf(first.height + 5.dp.roundToPx(), top + second.height)) {
            first.placeRelative(0, 0)
            second.placeRelative(maxOf(constraints.maxWidth - second.width, first.width), top)
        }
    }
}

/** What was posted, or the button to follow back. */
@Composable
private fun Picture(update: Update, onClick: () -> Unit) {
    val modifier = Modifier.fillMaxSize().background(colorResource(R.color.seperator_color))
    val image = update.post?.image
    when {
        update.updateType == UpdateType.UNDEFINED -> Box(modifier)
        update.hasFriendShipInformation() ->
            if (!update.followedBack) Filled(R.drawable.follow_back, modifier.clickable(onClick = onClick, indication = null, interactionSource = null))
        else -> Filled(
            if (image.isNullOrEmpty()) R.drawable.quotation2 else image,
            modifier.clickable(onClick = onClick, indication = null, interactionSource = null),
        )
    }
}

/**
 * Fills its place, apart from a thin line around it, and is gray until it is there.
 *
 * @param picture an address, or a picture of the app
 */
@Composable
private fun Filled(picture: Any, modifier: Modifier) {
    val context = LocalContext.current
    val pictures = remember(context) { Glide.with(context) }
    AndroidView(
        factory = {
            ImageView(it).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setPadding(1, 1, 1, 1)
            }
        },
        modifier = modifier,
        onReset = {}, // a list uses the view again for another one
        onRelease = { pictures.clear(it) },
        update = {
            if (picture is Int) {
                pictures.clear(it)
                it.setImageResource(picture)
            } else {
                pictures.load(picture)
                    .dontAnimate()
                    .placeholder(R.drawable.image_loading_background)
                    .diskCacheStrategy(DiskCacheStrategy.RESOURCE) // only the small one
                    .into(it)
            }
        },
    )
}

@DrawableRes
private fun icon(type: UpdateType) = when (type) {
    UpdateType.LIKED_STATUS, UpdateType.LIKED_PHOTO, UpdateType.LIKED_VIDEO, UpdateType.LIKED_COMMENT -> R.drawable.fire_icon_updates
    UpdateType.FOLLOWER, UpdateType.FRIEND_JOINED, UpdateType.UNDEFINED -> R.drawable.icon_user
    else -> R.drawable.icon_comment
}

@Composable
internal fun NoUpdates(onFindFriends: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(top = 150.dp), Arrangement.Top) {
        Column(Modifier.padding(horizontal = 48.dp), horizontalAlignment = CenterOfAPage) {
            Image(painterResource(R.drawable.ic_couple), null)
            Text(stringResource(R.string.updates_no_updates), style = plainText().copy(textAlign = TextAlign.Center))
        }
        TaptButton(
            "Find friends",
            onFindFriends,
            Modifier.align(CenterOfAPage).padding(top = dimensionResource(R.dimen.activity_horizontal_margin)),
        )
    }
}

private val MiddleOfTheStart = Alignment { size, space, direction ->
    IntOffset(if (direction == LayoutDirection.Ltr) 0 else space.width - size.width, (space.height - size.height) / 2)
}

private val UNREAD = Color(0x2284CFDF)

@Preview(showBackground = true, widthDp = 360, heightDp = 400)
@Composable
private fun UpdatesPreview() {
    TaptTheme {
        Column {
            UpdatesBar(7, {}, {}, {})
            Heading("RECENT", {})
            NameAndTime("Jo Doe", "4w") {}
            Heading("OLDER", null)
        }
    }
}
