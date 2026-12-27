package com.linute.linute.AnonChat

import android.os.Bundle
import androidx.appcompat.widget.Toolbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.linute.linute.AnonChat.AnonChatSettingsModel.Closed
import com.linute.linute.AnonChat.AnonChatSettingsModel.Page
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.BaseSocketActivity
import com.linute.linute.UtilsAndHelpers.Utils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Who may start an anonymous chat with me. */
class AnonChatSettingsActivity : BaseSocketActivity() {

    private lateinit var model: AnonChatSettingsModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_anon_chat_settings)

        findViewById<Toolbar>(R.id.toolbar).apply {
            setTitle(R.string.anon_chat_title)
            setNavigationIcon(R.drawable.ic_action_navigation_arrow_back_inverted)
            setNavigationOnClickListener { finish() }
        }

        model = ViewModelProvider(this)[AnonChatSettingsModel::class.java]
        findViewById<ComposeView>(R.id.anon_chat_settings).setContent {
            val page by model.page.collectAsState()
            TaptTheme { AnonChatSettingsScreen(page, model::set, model::load) }
        }

        lifecycleScope.launch {
            val closed = model.page.first { it.closed != null }.closed
            if (closed == Closed.LOCKED) Utils.showServerErrorToast(this@AnonChatSettingsActivity)
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        model.load()
    }
}

@Composable
fun AnonChatSettingsScreen(
    page: Page,
    onSet: (AnonChatSettingsModel.Switch, Boolean) -> Unit,
    onTryAgain: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            page.saved != null -> Column(Modifier.verticalScroll(rememberScrollState())) {
                SwitchRow(
                    stringResource(R.string.anon_settings_direct),
                    stringResource(R.string.anon_settings_direct_note),
                    AnonChatSettingsModel.Switch.DIRECT, page, onSet,
                )
                HorizontalDivider()
                SwitchRow(
                    stringResource(R.string.anon_settings_random),
                    stringResource(R.string.anon_settings_random_note),
                    AnonChatSettingsModel.Switch.RANDOM, page, onSet,
                )
                HorizontalDivider()
                if (page.saveFailed) AnonNotice(stringResource(R.string.anon_settings_failed), Modifier.padding(16.dp))
            }

            page.loadFailed -> Centered {
                AnonNotice(stringResource(R.string.error_communicating_server))
                TextButton(onClick = onTryAgain) { Text(stringResource(R.string.try_again)) }
            }

            else -> Centered { CircularProgressIndicator() }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    note: String,
    switch: AnonChatSettingsModel.Switch,
    page: Page,
    onSet: (AnonChatSettingsModel.Switch, Boolean) -> Unit,
) {
    val on = page.isOn(switch)
    Row(
        Modifier
            .fillMaxWidth()
            // The whole row is the switch, so TalkBack reads its words with it
            .toggleable(on, enabled = switch !in page.saving, role = Role.Switch) { onSet(switch, it) }
            .padding(16.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = on, onCheckedChange = null)
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) { content() }
}
