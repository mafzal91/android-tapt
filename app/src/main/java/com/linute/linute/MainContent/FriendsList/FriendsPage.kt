package com.linute.linute.MainContent.FriendsList

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linute.linute.Compose.CenterOfAPage
import com.linute.linute.Compose.LargeWheel
import com.linute.linute.Compose.ProfilePicture
import com.linute.linute.Compose.SmallWheel
import com.linute.linute.Compose.TaptButton
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.Compose.TopOfAPage
import com.linute.linute.Compose.plainText
import com.linute.linute.R

/** What to do about an empty list. */
internal class Advice(val problem: String, val words: String, val follow: () -> Unit)

/** @param advice only in my own lists */
@Composable
internal fun FriendsPage(list: FriendsList, advice: Advice?, onOpen: (name: String, id: String) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), list.scroll) {
            items(list.people) { friend ->
                val name = if (list.isFollowing) friend.ownerName else friend.userName
                val id = if (list.isFollowing) friend.ownerId else friend.userId
                FriendRow(name.orEmpty(), if (list.isFollowing) friend.ownerProfile else friend.userProfile) {
                    if (name != null && id != null) onOpen(name, id)
                }
            }
            if (list.hasMore) item {
                LaunchedEffect(list.people) { list.reachEnd() }
                End(list.waitsForTap, list::tapReload)
            }
        }
        if (list.isLoading) LargeWheel(Modifier.align(TopOfAPage).padding(top = 150.dp))
        if (list.isEmpty) Nobody(advice, Modifier.align(TopOfAPage))
        // An empty place, where a tap tries again
        if (list.hasFailed) {
            Box(
                Modifier
                    .align(TopOfAPage)
                    .padding(top = 64.dp)
                    .clickable(interactionSource = null, indication = null, onClick = list::load)
                    .size(100.dp),
            )
        }
    }
}

@Composable
private fun FriendRow(name: String, picture: String?, onOpen: () -> Unit) {
    val margin = dimensionResource(R.dimen.activity_horizontal_margin)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(interactionSource = null, indication = ripple(color = Color.Black), onClick = onOpen),
    ) {
        ProfilePicture(picture, Modifier.padding(start = margin, top = 10.dp, bottom = 10.dp).size(40.dp))
        Text(
            name,
            Modifier.weight(1f).padding(margin),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = plainText(16.sp).copy(color = colorResource(R.color.user_name_blue), fontWeight = FontWeight.Bold),
        )
    }
}

/** More is on its way, or didn't come. */
@Composable
private fun End(waitsForTap: Boolean, onReload: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = CenterOfAPage) {
        if (waitsForTap) TaptButton("Reload", onReload, Modifier.padding(dimensionResource(R.dimen.half_margin)))
        else SmallWheel(Modifier.padding(dimensionResource(R.dimen.activity_horizontal_margin)))
    }
}

@Composable
private fun Nobody(advice: Advice?, modifier: Modifier) {
    Column(modifier.padding(top = 64.dp).padding(50.dp), horizontalAlignment = CenterOfAPage) {
        Text(advice?.problem ?: stringResource(R.string.no_results), style = plainText())
        if (advice != null) {
            Text(
                advice.words,
                Modifier.clickable(interactionSource = null, indication = null, onClick = advice.follow),
                style = plainText().copy(color = colorResource(R.color.blue_color)),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 300)
@Composable
private fun FriendsPreview() {
    TaptTheme {
        Column {
            FriendRow("Jo Doe", null) {}
            FriendRow("Someone with a very long name that doesn't fit", null) {}
            End(waitsForTap = true) {}
            Nobody(Advice("You don't have any followers", "Try making a post") {}, Modifier)
        }
    }
}
