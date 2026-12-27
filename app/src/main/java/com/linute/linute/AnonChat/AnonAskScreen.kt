package com.linute.linute.AnonChat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.linute.linute.R

/** @param note who will see what. It has to be there before anything is sent. */
@Composable
fun AnonAskScreen(
    note: String,
    page: AnonAskModel.Page,
    draft: String,
    onType: (String) -> Unit,
    onSend: () -> Unit,
    onJoin: () -> Unit,
    onBack: () -> Unit,
) {
    val tooLong = AnonChatText.clean(draft).length > AnonChatText.REQUEST_LIMIT
    val problem = if (tooLong) R.string.anon_too_long else page.problem

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            AnonTopBar({ Text(stringResource(R.string.anon_ask_title)) }, onBack)
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                Arrangement.spacedBy(16.dp),
            ) {
                Text(note)
                OutlinedTextField(
                    draft,
                    onType,
                    Modifier.fillMaxWidth(),
                    enabled = !page.sending,
                    placeholder = { Text(stringResource(R.string.anon_ask_type)) },
                    isError = tooLong,
                    minLines = 3,
                )
                if (page.notInPool) NotInPool(page, onJoin)
                if (problem != null) AnonNotice(stringResource(problem))
                Button(
                    onSend,
                    Modifier.align(Alignment.End),
                    enabled = !page.sending && AnonChatText.fits(draft, AnonChatText.REQUEST_LIMIT),
                ) { Text(stringResource(R.string.anon_ask_send)) }
                if (page.sending) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
private fun NotInPool(page: AnonAskModel.Page, onJoin: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.anon_random_not_in),
                // It takes the place of an answer, so TalkBack says it
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stringResource(R.string.anon_random_not_in_note))
            Button(onJoin, enabled = !page.joining) { Text(stringResource(R.string.anon_random_join)) }
        }
    }
}
