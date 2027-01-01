package com.linute.linute.MainContent.FindFriends

import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.linute.linute.Compose.BackArrow
import com.linute.linute.Compose.CenterOfAPage
import com.linute.linute.Compose.CenterOfAPlace
import com.linute.linute.Compose.CenterOfARow
import com.linute.linute.Compose.LargeWheel
import com.linute.linute.Compose.ProfilePicture
import com.linute.linute.Compose.SmallWheel
import com.linute.linute.Compose.TaptBar
import com.linute.linute.Compose.TaptPages
import com.linute.linute.Compose.TaptTabs
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.Compose.TopOfAPage
import com.linute.linute.Compose.plainText
import com.linute.linute.MainContent.FindFriends.FindFriendsFragment.FriendSearchUser
import com.linute.linute.R
import kotlinx.coroutines.flow.drop

/** The icon of the menu, with a dot when there is something new. */
internal enum class Menu(@DrawableRes val icon: Int) {
    PLAIN(R.drawable.ic_action_navigation_menu),
    WITH_NEWS(R.drawable.nav_icon),
}

/** @param menu instead of the back arrow */
@Composable
internal fun FindFriendsPage(
    name: TextFieldState,
    searches: List<FriendSearch>,
    pager: PagerState,
    menu: Menu?,
    onIcon: () -> Unit,
    onHideKeyboard: () -> Unit,
    onOpen: (FriendSearchUser) -> Unit,
    onButton: (FriendSearchUser) -> Unit,
) {
    fun search(name: CharSequence) = searches[pager.currentPage].search(name.toString())

    LaunchedEffect(Unit) {
        // A tab whose first list isn't there yet waits for the next letter, as it has always been
        snapshotFlow { pager.currentPage }.drop(1).collect { if (searches[it].hasAnswer) search(name.text) }
    }

    Column {
        Column(Modifier.zIndex(1f).shadow(4.dp, clip = false)) {
            val end = maxOf(
                dimensionResource(R.dimen.activity_horizontal_margin),
                dimensionResource(androidx.appcompat.R.dimen.abc_action_bar_content_inset_material),
            )
            TaptBar(MaterialTheme.colorScheme.secondary, onIcon, icon = { if (menu == null) BackArrow() else MenuIcon(menu) }) {
                SearchField(
                    name,
                    Modifier.weight(1f).fillMaxHeight().padding(end = end),
                    onEdit = ::search,
                    onSearch = {
                        search(name.text)
                        onHideKeyboard()
                    },
                )
            }
            TaptTabs(listOf("Name", "Campus"), pager, accent = MaterialTheme.colorScheme.secondary, keepsRoom = true)
        }
        TaptPages(pager) { People(searches[it], onHideKeyboard, onOpen, onButton) }
    }
}

/** Android's own view, since Compose can't draw the one with the dot. */
@Composable
private fun MenuIcon(menu: Menu) = AndroidView(::ImageView) { it.setImageResource(menu.icon) }

@Composable
private fun SearchField(name: TextFieldState, modifier: Modifier, onEdit: (CharSequence) -> Unit, onSearch: () -> Unit) {
    val style = plainText(18.sp).copy(color = Color.White)
    BasicTextField(
        name,
        modifier,
        // Also runs when only the cursor moves
        inputTransformation = InputTransformation { if (!originalText.contentEquals(asCharSequence())) onEdit(asCharSequence()) },
        textStyle = style,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        onKeyboardAction = { onSearch() },
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(Color.White),
        decorator = { field ->
            Box(contentAlignment = CenterOfAPlace) {
                // Always there, so TalkBack has a name for the field, but only seen while it is empty
                Text(
                    "Search",
                    Modifier.fillMaxWidth().drawWithContent { if (name.text.isEmpty()) drawContent() },
                    maxLines = 1,
                    style = style.copy(color = Color(0x80FFFFFF)),
                )
                Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) { field() }
            }
        },
    )
}

@Composable
private fun People(
    search: FriendSearch,
    onHideKeyboard: () -> Unit,
    onOpen: (FriendSearchUser) -> Unit,
    onButton: (FriendSearchUser) -> Unit,
) {
    LaunchedEffect(search) {
        search.scroll.interactionSource.interactions.collect { if (it is DragInteraction.Start) onHideKeyboard() }
    }
    Box(Modifier.fillMaxSize()) {
        if (search.isEmpty) Couple(stringResource(R.string.empty_find_friends), 18.sp, top = 64.dp, gap = 0.dp)
        if (search.isLoading) LargeWheel(Modifier.align(CenterOfAPlace))
        LazyColumn(Modifier.fillMaxSize(), search.scroll) {
            items(search.people) { PersonRow(it, { onOpen(it) }, { onButton(it) }) }
            if (search.hasMore && search.people.isNotEmpty()) item {
                LaunchedEffect(search.people) { search.loadMore() }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = CenterOfAPage) {
                    SmallWheel(Modifier.padding(dimensionResource(R.dimen.activity_horizontal_margin)))
                }
            }
        }
        if (search.hasFailed) {
            val margin = dimensionResource(R.dimen.activity_horizontal_margin)
            Couple(stringResource(R.string.need_contant_permission), 14.sp, top = 64.dp + margin, gap = 16.dp)
        }
    }
}

/** A small picture with words below it. */
@Composable
private fun BoxScope.Couple(words: String, size: TextUnit, top: Dp, gap: Dp) {
    Column(
        Modifier.align(TopOfAPage).padding(start = 64.dp, top = top, end = 64.dp),
        horizontalAlignment = CenterOfAPage,
    ) {
        Image(painterResource(R.drawable.ic_couple), null, Modifier.padding(bottom = gap))
        Text(words, style = plainText(size).copy(textAlign = if (gap > 0.dp) TextAlign.Center else TextAlign.Start))
    }
}

@Composable
private fun PersonRow(user: FriendSearchUser, onOpen: () -> Unit, onButton: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(interactionSource = null, indication = ripple(color = Color.Black), onClick = onOpen),
        verticalAlignment = CenterOfARow,
    ) {
        // Its place gets wider with a large font, as it has always been
        val width = with(LocalDensity.current) { 48.sp.toDp() }
        ProfilePicture(
            user.profileImage,
            Modifier.padding(dimensionResource(R.dimen.activity_horizontal_margin)).width(width).height(48.dp),
        )
        Column(Modifier.weight(1f)) {
            Line(user.fullName, 16.sp, MaterialTheme.colorScheme.secondary)
            Line(user.collegeName, 14.sp)
        }
        Box(
            Modifier.size(64.dp).clickable(interactionSource = null, indication = null, onClick = onButton).padding(16.dp),
        ) {
            val icon = if (user.isFollowing) R.drawable.message_friend else R.drawable.add_friend
            Image(painterResource(icon), null, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun Line(text: String, size: TextUnit, color: Color? = null) {
    val style = plainText(size)
    Text(
        text,
        Modifier.fillMaxWidth(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = if (color != null) style.copy(color = color) else style,
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 300)
@Composable
private fun FindFriendsPreview() {
    TaptTheme {
        Box(Modifier.fillMaxSize()) { Couple("No results", 18.sp, top = 64.dp, gap = 0.dp) }
    }
}
