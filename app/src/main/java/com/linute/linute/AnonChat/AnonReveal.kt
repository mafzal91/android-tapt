package com.linute.linute.AnonChat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.linute.linute.R

/** What I can do about the masks. It changes nothing by itself, except to end an offer. */
enum class AnonRevealing {
    NOTHING,

    /** They are seen and I'm not, so there is nothing to swap. */
    ONLY_ME,

    /** Both are hidden. */
    ME_OR_BOTH,

    /** I offered to swap, and they haven't answered. */
    WAITING,

    /** They offered to swap. */
    ASKED,
}

/**
 * It comes from the chat as it is now, and not from what I did last: when both offer at the same
 * moment, that is a yes from each, and the answer to my offer is a chat without masks.
 */
val AnonChat.revealing: AnonRevealing
    get() = when {
        status != AnonChatStatus.OPEN || me.revealed -> AnonRevealing.NOTHING
        them.revealed -> AnonRevealing.ONLY_ME
        else -> when (revealOffer) {
            AnonRevealOffer.NONE -> AnonRevealing.ME_OR_BOTH
            AnonRevealOffer.MINE -> AnonRevealing.WAITING
            AnonRevealOffer.THEIRS -> AnonRevealing.ASKED
        }
    }

/** Whether a question still makes sense, after the chat changed while it was on the screen. */
fun AnonChat.canStill(step: AnonChatStep): Boolean = when (step) {
    AnonChatStep.REVEAL -> revealing != AnonRevealing.NOTHING
    // Two questions, so that a yes to an offer they just took back doesn't become an offer of mine
    AnonChatStep.SWAP -> revealing == AnonRevealing.ME_OR_BOTH
    AnonChatStep.ACCEPT_SWAP -> revealing == AnonRevealing.ASKED
    else -> true
}

/** The masks, above the messages. */
@Composable
internal fun AnonRevealBar(chat: AnonChat, page: AnonChatModel.Page, on: AnonChatActions) {
    val revealing = chat.revealing
    if (revealing == AnonRevealing.NOTHING) return
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp, 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (revealing) {
            AnonRevealing.WAITING -> Text(stringResource(R.string.anon_swap_waiting), textAlign = TextAlign.Center)
            AnonRevealing.ASKED -> Text(
                stringResource(R.string.anon_swap_asked, chat.them.shownName),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            else -> Unit
        }
        // Under each other where the letters are large
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            when (revealing) {
                AnonRevealing.ASKED -> {
                    Button({ on.ask(AnonChatStep.ACCEPT_SWAP) }, enabled = !page.endingOffer) { Text(stringResource(R.string.anon_swap)) }
                    OutlinedButton(on.endOffer, enabled = !page.endingOffer) { Text(stringResource(R.string.anon_swap_no)) }
                }
                else -> {
                    TextButton({ on.ask(AnonChatStep.REVEAL) }) { Text(stringResource(R.string.anon_reveal)) }
                    if (revealing == AnonRevealing.ME_OR_BOTH) {
                        TextButton({ on.ask(AnonChatStep.SWAP) }) { Text(stringResource(R.string.anon_swap)) }
                    }
                    if (revealing == AnonRevealing.WAITING) {
                        TextButton(on.endOffer, enabled = !page.endingOffer) { Text(stringResource(R.string.anon_swap_take_back)) }
                    }
                }
            }
        }
        if (page.endOfferFailed) AnonNotice(stringResource(R.string.error_communicating_server))
    }
}
