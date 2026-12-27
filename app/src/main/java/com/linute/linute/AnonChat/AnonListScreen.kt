package com.linute.linute.AnonChat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.Utils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnonListScreen(
    chats: List<AnonChat>,
    page: AnonListModel.Page,
    onLoad: () -> Unit,
    onLoadMore: () -> Unit,
    onOpen: (AnonChat) -> Unit,
    onMeetSomeone: () -> Unit,
) {
    val (requests, others) = chats.partition { it.isRequestToMe }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        PullToRefreshBox(isRefreshing = page.loading, onRefresh = onLoad) {
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    OutlinedButton(onMeetSomeone, Modifier.fillMaxWidth().padding(16.dp, 8.dp)) {
                        Text(stringResource(R.string.anon_random))
                    }
                }
                if (page.failed) item { Failed(onLoad) }
                if (chats.isEmpty() && page.loaded && !page.failed) item { Empty() }
                group(R.string.anon_list_requests, requests, onOpen)
                group(R.string.anon_list_chats, others, onOpen)
                if (page.moreFailed) {
                    item { Failed(onLoadMore) }
                } else if (page.hasMore && !page.loading) {
                    item {
                        // Composed only once it is scrolled to. A new page starts it again.
                        LaunchedEffect(chats.size) { onLoadMore() }
                        Centered { CircularProgressIndicator() }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.group(title: Int, chats: List<AnonChat>, onOpen: (AnonChat) -> Unit) {
    if (chats.isEmpty()) return
    item {
        Text(
            stringResource(title),
            Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp).semantics { heading() },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall,
        )
    }
    items(chats, key = { it.id }) { ChatRow(it) { onOpen(it) } }
}

@Composable
private fun ChatRow(chat: AnonChat, onOpen: () -> Unit) {
    val resources = LocalResources.current
    val spoken = chat.them.spokenName(resources)
    val weight = if (chat.unread > 0) FontWeight.Bold else FontWeight.Normal

    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(16.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        AnonAvatar(chat.them, 40.dp)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    chat.them.shownName,
                    Modifier.weight(1f).semantics { contentDescription = spoken },
                    fontWeight = weight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    Utils.getRoomDateFormat(chat.lastActive),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    chat.summary(resources),
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = weight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (chat.unread > 0) Badge { Text("${chat.unread}") }
            }
        }
    }
}

@Composable
private fun Empty() = Centered {
    Text(stringResource(R.string.anon_list_empty_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.anon_list_empty), textAlign = TextAlign.Center)
}

@Composable
private fun Failed(onTryAgain: () -> Unit) = Centered {
    AnonNotice(stringResource(R.string.anon_list_failed))
    TextButton(onTryAgain) { Text(stringResource(R.string.try_again)) }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterHorizontally,
    ) { content() }
}
