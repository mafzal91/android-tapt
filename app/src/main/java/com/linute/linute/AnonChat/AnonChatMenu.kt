package com.linute.linute.AnonChat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linute.linute.R

/** What someone can do with a chat, in its menu or beside the masks. Each asks first. */
enum class AnonChatStep(val title: Int) {
    REVEAL(R.string.anon_reveal),
    SWAP(R.string.anon_swap),
    ACCEPT_SWAP(R.string.anon_swap),
    LEAVE(R.string.anon_leave),
    BLOCK(R.string.anon_block),
    UNBLOCK(R.string.anon_unblock),
    REPORT(R.string.anon_report),
    CLEAR(R.string.anon_clear),
}

/** The numbers are the server's. */
enum class AnonReportReason(val number: Int, val title: Int) {
    SPAM(0, R.string.anon_report_spam),
    INAPPROPRIATE(1, R.string.anon_report_inappropriate),
    HARASSMENT(2, R.string.anon_report_harassment),
}

/** Someone who waits for an answer can only leave. Whoever was asked says no instead of leaving. */
fun AnonChat.menu(isSure: Boolean): List<AnonChatStep> =
    when {
        isRequestToMe -> listOf(AnonChatStep.BLOCK, AnonChatStep.REPORT)
        status == AnonChatStatus.REQUESTED -> listOf(AnonChatStep.LEAVE)
        status == AnonChatStatus.OPEN -> listOfNotNull(
            // Otherwise it is a button in the chat. Not while my no to their offer is on its way.
            AnonChatStep.REVEAL.takeIf { isSure && revealing == AnonRevealing.ASKED },
            AnonChatStep.LEAVE, AnonChatStep.BLOCK, AnonChatStep.REPORT,
        )
        // The way to unblock is a button in the chat
        blocked -> listOf(AnonChatStep.REPORT, AnonChatStep.CLEAR)
        else -> listOf(AnonChatStep.REPORT, AnonChatStep.BLOCK, AnonChatStep.CLEAR)
    }

@Composable
internal fun AnonChatMenu(steps: List<AnonChatStep>, onAsk: (AnonChatStep) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    IconButton({ isOpen = true }) {
        Icon(
            painterResource(R.drawable.ic_action_navigation_more_vert),
            stringResource(androidx.appcompat.R.string.abc_action_menu_overflow_description),
        )
    }
    DropdownMenu(isOpen, { isOpen = false }) {
        for (step in steps) {
            DropdownMenuItem(
                { Text(stringResource(step.title)) },
                {
                    isOpen = false
                    onAsk(step)
                },
            )
        }
    }
}

/** The question before a [step], over the chat. */
@Composable
internal fun AnonChatQuestion(chat: AnonChat, step: AnonChatStep, page: AnonChatModel.Page, on: AnonChatActions) {
    if (step == AnonChatStep.REPORT) return ReportQuestion(page, on)
    val title = when (step) {
        AnonChatStep.REVEAL -> R.string.anon_reveal_question
        AnonChatStep.SWAP -> R.string.anon_swap_question
        else -> null
    }
    val (question, yes) = when (step) {
        AnonChatStep.REVEAL -> stringResource(R.string.anon_reveal_note) to R.string.anon_reveal_yes
        AnonChatStep.SWAP -> stringResource(R.string.anon_swap_note) to R.string.anon_swap_offer
        AnonChatStep.ACCEPT_SWAP -> stringResource(R.string.anon_swap_note) to R.string.anon_swap_yes
        AnonChatStep.LEAVE -> stringResource(R.string.anon_leave_question) to R.string.anon_leave_yes
        AnonChatStep.BLOCK -> stringResource(R.string.anon_block_question, chat.them.shownName) to step.title
        AnonChatStep.CLEAR ->
            stringResource(if (chat.blocked) R.string.anon_clear_blocked_question else R.string.anon_clear_question) to step.title
        else -> stringResource(R.string.anon_unblock_question) to step.title
    }
    AlertDialog(
        onDismissRequest = on.dismiss,
        title = title?.let { { Text(stringResource(it)) } },
        text = {
            Lines {
                Text(question)
                if (page.stepFailed) AnonNotice(stringResource(R.string.error_communicating_server))
                if (page.stepping) CircularProgressIndicator()
            }
        },
        confirmButton = { TextButton(on.confirm, enabled = !page.stepping) { Text(stringResource(yes)) } },
        dismissButton = {
            val no = when (step) {
                AnonChatStep.LEAVE -> R.string.anon_leave_no
                AnonChatStep.REVEAL -> R.string.anon_reveal_no
                else -> android.R.string.cancel
            }
            TextButton(on.dismiss, enabled = !page.stepping) { Text(stringResource(no)) }
        },
    )
}

@Composable
private fun ReportQuestion(page: AnonChatModel.Page, on: AnonChatActions) {
    AlertDialog(
        onDismissRequest = on.dismiss,
        title = { Text(stringResource(R.string.anon_report_question)) },
        text = {
            Lines {
                Text(stringResource(R.string.anon_report_note))
                for (reason in AnonReportReason.entries) {
                    TextButton({ on.report(reason) }, Modifier.fillMaxWidth(), enabled = !page.stepping) {
                        Text(stringResource(reason.title))
                    }
                }
                if (page.stepFailed) AnonNotice(stringResource(R.string.anon_report_failed))
                if (page.stepping) CircularProgressIndicator()
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(on.dismiss, enabled = !page.stepping) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun Lines(content: @Composable () -> Unit) =
    Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { content() }
