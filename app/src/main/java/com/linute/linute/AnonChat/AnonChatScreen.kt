package com.linute.linute.AnonChat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.linute.linute.R

/** What someone can do on the screen. */
class AnonChatActions(
    val back: () -> Unit = {},
    val load: () -> Unit = {},
    val loadOlder: () -> Unit = {},
    /** The newest message in view. */
    val shows: (String?) -> Unit = {},
    val accept: () -> Unit = {},
    val decline: () -> Unit = {},
    val type: (String) -> Unit = {},
    /** With what the screen says about me: whether they can see me. */
    val send: (Boolean) -> Unit = {},
    val ask: (AnonChatStep) -> Unit = {},
    /** With their offer that the screen shows. */
    val askToAccept: (String?) -> Unit = {},
    val dismiss: () -> Unit = {},
    val confirm: () -> Unit = {},
    val report: (AnonReportReason) -> Unit = {},
    val endOffer: () -> Unit = {},
)

@Composable
fun AnonChatScreen(
    chat: AnonChat?,
    history: AnonHistory?,
    isGone: Boolean,
    /** Whether [chat] is known to be as it is now. Until then nobody is told that they wear a mask. */
    isSure: Boolean,
    page: AnonChatModel.Page,
    draft: String,
    on: AnonChatActions,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            TopBar(chat, isSure, on)
            when {
                isGone -> Centered { Text(stringResource(R.string.anon_chat_gone), textAlign = TextAlign.Center) }
                chat != null && history != null -> {
                    if (isSure) AnonRevealBar(chat, page, on)
                    if (page.loadFailed) LoadFailed(on.load)
                    Messages(chat, history, page, on, Modifier.weight(1f))
                    HorizontalDivider()
                    Bottom(chat, isSure, page, draft, on)
                }
                page.loadFailed -> Centered { LoadFailed(on.load) }
                else -> Centered { CircularProgressIndicator() }
            }
        }
        if (chat != null && page.asking != null) {
            // The other person may have changed the chat while the question was on the screen
            if (page.stepping || chat.canStill(page.asking, page.offer)) AnonChatQuestion(chat, page.asking, page, on)
            else LaunchedEffect(page.asking) { on.dismiss() }
        }
    }
}

@Composable
private fun TopBar(chat: AnonChat?, isSure: Boolean, on: AnonChatActions) {
    AnonTopBar(
        title = {
            if (chat != null) {
                val spoken = chat.them.spokenName(LocalResources.current)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AnonAvatar(chat.them, 32.dp)
                    Text(
                        chat.them.shownName,
                        Modifier.semantics { contentDescription = spoken },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        onBack = on.back,
        actions = { if (chat != null) AnonChatMenu(chat.menu(isSure), on.ask) },
    )
    if (chat != null && isSure) {
        Text(
            stringResource(if (chat.me.revealed) R.string.anon_me_seen else R.string.anon_me_hidden),
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp, 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Messages(
    chat: AnonChat,
    history: AnonHistory,
    page: AnonChatModel.Page,
    on: AnonChatActions,
    modifier: Modifier,
) {
    val messages = history.messages.asReversed()
    // Only my newest one shows it, and only in an open chat: a request never says that it was read
    val seen = messages.find { it.mine }?.takeIf { it.read && chat.status == AnonChatStatus.OPEN }?.id

    val list = rememberLazyListState()
    // A list stays at the message it is at, and a new one would come in below the screen. This runs
    // before the new one has its place. Whoever is reading older ones stays there, until they write.
    val newest = messages.firstOrNull()
    DisposableEffect(newest?.id, page.outgoing) {
        if (page.outgoing != null || newest?.mine == true || !list.canScrollBackward) list.requestScrollToItem(0)
        onDispose {}
    }
    LaunchedEffect(list) {
        // Only what is on its way has no id
        snapshotFlow { list.layoutInfo.visibleItemsInfo.firstNotNullOfOrNull { it.key as? String } }.collect { on.shows(it) }
    }

    // From the bottom up, so the newest message is where the list starts
    LazyColumn(modifier.fillMaxWidth(), list, reverseLayout = true) {
        // Its event can come before the answer
        if (page.outgoing != null && !history.has(page.outgoing)) {
            item { Bubble(page.outgoing.text, mine = true, Modifier.alpha(0.5f)) }
        }
        items(messages, key = { it.id }) { message ->
            val resources = LocalResources.current
            val words = message.words(chat, resources)
            when {
                message.kind != AnonMessageKind.TEXT -> Note(words)
                message.mine -> Column {
                    Bubble(words, mine = true)
                    if (message.id == seen) {
                        Text(
                            stringResource(R.string.anon_seen),
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.End,
                        )
                    }
                }
                else -> {
                    val spoken = "${chat.them.spokenName(resources)}: $words"
                    Bubble(words, mine = false, Modifier.semantics { contentDescription = spoken })
                }
            }
        }
        if (page.olderFailed) {
            item { LoadFailed(on.loadOlder) }
        } else if (history.hasMore) {
            item {
                LaunchedEffect(messages.size) { on.loadOlder() }
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

/** Plain text, on purpose: a chat has no links to tap. */
@Composable
private fun Bubble(text: String, mine: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(16.dp, 4.dp),
        if (mine) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier.widthIn(max = 280.dp),
            shape = RoundedCornerShape(16.dp),
            color = if (mine) colors.primary else colors.surfaceVariant,
        ) {
            SelectionContainer { Text(text, Modifier.padding(12.dp, 8.dp)) }
        }
    }
}

/** A line about the chat, in the middle. */
@Composable
private fun Note(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier.fillMaxWidth().padding(16.dp, 8.dp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodyMedium,
    textAlign = TextAlign.Center,
)

@Composable
private fun Bottom(chat: AnonChat, isSure: Boolean, page: AnonChatModel.Page, draft: String, on: AnonChatActions) {
    when {
        chat.isRequestToMe -> Request(chat, page, on)
        chat.status == AnonChatStatus.REQUESTED -> Note(stringResource(R.string.anon_request_sent))
        chat.status == AnonChatStatus.OPEN -> TextBox(chat, isSure, page, draft, on)
        else -> Column {
            Note(stringResource(R.string.anon_ended))
            if (chat.blocked) {
                TextButton({ on.ask(AnonChatStep.UNBLOCK) }, Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(AnonChatStep.UNBLOCK.title))
                }
            }
            // What was being typed when it ended, to copy it
            if (draft.isNotBlank()) SelectionContainer { Text(draft, Modifier.padding(16.dp, 8.dp), maxLines = 8) }
        }
    }
}

@Composable
private fun Request(chat: AnonChat, page: AnonChatModel.Page, on: AnonChatActions) {
    Column(
        Modifier.fillMaxWidth().padding(16.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.anon_request, chat.them.shownName),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Button(on.accept, enabled = !page.answering) { Text(stringResource(R.string.anon_accept)) }
        OutlinedButton(on.decline, enabled = !page.answering) { Text(stringResource(R.string.anon_decline)) }
        if (page.answerFailed) AnonNotice(stringResource(R.string.error_communicating_server))
        Note(stringResource(R.string.anon_request_note))
    }
}

@Composable
private fun TextBox(chat: AnonChat, isSure: Boolean, page: AnonChatModel.Page, draft: String, on: AnonChatActions) {
    val length = AnonChatText.clean(draft).length
    val tooLong = length > AnonChatText.MESSAGE_LIMIT
    Column {
        if (tooLong) {
            AnonNotice(stringResource(R.string.anon_too_long), Modifier.padding(16.dp, 8.dp))
        } else if (page.notSent) {
            AnonNotice(stringResource(R.string.anon_not_sent), Modifier.padding(16.dp, 8.dp))
        }
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                draft,
                on.type,
                Modifier.weight(1f),
                enabled = isSure,
                placeholder = { Text(stringResource(R.string.anon_type)) },
                isError = tooLong,
                maxLines = 5,
            )
            IconButton({ on.send(chat.me.revealed) }, enabled = isSure && length > 0 && !tooLong && page.outgoing == null) {
                Icon(painterResource(R.drawable.ic_send), stringResource(R.string.action_send))
            }
        }
    }
}

@Composable
private fun LoadFailed(onTryAgain: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnonNotice(stringResource(R.string.error_communicating_server))
        TextButton(onTryAgain) { Text(stringResource(R.string.try_again)) }
    }
}

@Composable
private fun Centered(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().padding(32.dp),
    Arrangement.Center,
    Alignment.CenterHorizontally,
    content,
)
