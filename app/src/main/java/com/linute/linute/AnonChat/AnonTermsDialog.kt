package com.linute.linute.AnonChat

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.linute.linute.R

/** The terms, over the screen that needs them. That screen keeps its text underneath. */
@Composable
fun AnonTermsDialog(gate: AnonTermsGate) {
    val state by gate.state.collectAsState()
    val context = LocalContext.current
    state?.let {
        AnonTermsDialog(
            state = it,
            onRead = { url -> openTerms(context, url) },
            onAgree = gate::agree,
            onTryAgain = gate::tryAgain,
            onNotNow = gate::notNow,
        )
    }
}

@Composable
fun AnonTermsDialog(
    state: AnonTermsGate.State,
    onRead: (url: String) -> Unit,
    onAgree: () -> Unit,
    onTryAgain: () -> Unit,
    onNotNow: () -> Unit,
) {
    val shown = state as? AnonTermsGate.State.Shown
    val failed = state == AnonTermsGate.State.LoadFailed || shown?.sendFailed == true

    AlertDialog(
        // Back is "Not now". A tap beside the dialog does nothing, since it's easy to do by mistake.
        onDismissRequest = onNotNow,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.anon_terms_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                if (shown?.changed == true) AnonNotice(stringResource(R.string.anon_terms_changed))
                Text(stringResource(R.string.anon_terms_body))
                if (shown != null) {
                    TextButton(onClick = { onRead(shown.terms.url) }) { Text(stringResource(R.string.anon_terms_link)) }
                }
                if (failed) AnonNotice(stringResource(R.string.error_communicating_server))
                if (state == AnonTermsGate.State.Loading || shown?.sending == true) CircularProgressIndicator()
            }
        },
        confirmButton = {
            if (state == AnonTermsGate.State.LoadFailed) {
                TextButton(onClick = onTryAgain) { Text(stringResource(R.string.try_again)) }
            } else {
                TextButton(onClick = onAgree, enabled = shown != null && !shown.sending) {
                    Text(stringResource(R.string.anon_terms_agree))
                }
            }
        },
        dismissButton = { TextButton(onClick = onNotNow) { Text(stringResource(R.string.anon_terms_not_now)) } },
    )
}

/** Opens the page in the browser. Anything but a web address is ignored. */
internal fun openTerms(context: Context, url: String) {
    val uri = Uri.parse(url)
    if (uri.scheme != "https" && uri.scheme != "http") return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (e: ActivityNotFoundException) {
        // A phone without a browser
    }
}
