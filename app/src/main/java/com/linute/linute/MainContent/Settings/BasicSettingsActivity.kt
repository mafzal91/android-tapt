package com.linute.linute.MainContent.Settings

import android.content.SharedPreferences
import android.os.Bundle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.linute.linute.API.API_Methods
import com.linute.linute.Compose.RowHeading
import com.linute.linute.Compose.RowLine
import com.linute.linute.Compose.SwitchRow
import com.linute.linute.Compose.TaptRows
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.Compose.TaptToolbar
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.BaseSocketActivity
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import com.linute.linute.UtilsAndHelpers.VideoClasses.SingleVideoPlaybackManager
import org.json.JSONObject

/** The notification settings or the content settings. */
class BasicSettingsActivity : BaseSocketActivity() {

    private lateinit var preferences: SharedPreferences

    /** What is on, by the name it is saved under. */
    private val settings = mutableStateMapOf<String, Boolean>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, MODE_PRIVATE)
        val isContent = intent.getIntExtra(ARG_TYPE, NOTIFICATIONS) == CONTENT
        for (name in if (isContent) listOf(AUTO_PLAY) else NOTIFICATION_NAMES) {
            settings[name] = preferences.getBoolean(name, name != CAMPUS_POSTS)
        }

        val onBack = { onBackPressedDispatcher.onBackPressed() }
        setContentView(ComposeView(this).apply {
            setContent {
                TaptTheme {
                    if (isContent) ContentScreen(settings, ::setAutoPlay, onBack)
                    else NotificationsScreen(settings, ::setNotification, onBack)
                }
            }
        })
    }

    /** The server gets all of them each time. Without a connection nothing is saved. */
    private fun setNotification(name: String, isOn: Boolean) {
        val socket = TaptSocket.getInstance()
        if (socket == null || !socket.socketConnected()) return Utils.showServerErrorToast(this)
        val all = JSONObject()
        for ((each, value) in settings + (name to isOn)) all.put(each.removePrefix("notif_"), value)
        socket.emit(API_Methods.VERSION + ":users:notification settings", all)
        save(name, isOn)
    }

    private fun setAutoPlay(name: String, isOn: Boolean) {
        SingleVideoPlaybackManager.setAutoPlay(isOn)
        save(name, isOn)
    }

    private fun save(name: String, isOn: Boolean) {
        preferences.edit { putBoolean(name, isOn) }
        settings[name] = isOn
    }

    companion object {
        const val ARG_TYPE = "activity_type"
        const val NOTIFICATIONS = 0
        const val CONTENT = 1
    }
}

private const val AUTO_PLAY = "autoPlay"
private const val CAMPUS_POSTS = "notif_campusPosts"

private val PEOPLE = listOf(
    "notif_like" to "Likes my post",
    "notif_comment" to "Comments on my post",
    "notif_alsoComment" to "Comments on a post after me",
    "notif_mention" to "Mentions me",
    "notif_follow" to "Follows me",
    "notif_message" to "Messages me",
)

private val NOTIFICATION_NAMES = PEOPLE.map { it.first } + CAMPUS_POSTS

@Composable
private fun NotificationsScreen(settings: Map<String, Boolean>, onSet: (String, Boolean) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TaptToolbar("Notifications", onBack, elevation = 4.dp)
        TaptRows {
            RowHeading("Notify me when someone...")
            for ((name, words) in PEOPLE) {
                SwitchRow(settings.getValue(name), { onSet(name, it) }, note = words)
                RowLine()
            }
            SwitchRow(settings.getValue(CAMPUS_POSTS), { onSet(CAMPUS_POSTS, it) }, title = stringResource(R.string.pref_title_campus_posts))
        }
    }
}

@Composable
private fun ContentScreen(settings: Map<String, Boolean>, onSet: (String, Boolean) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TaptToolbar("Content", onBack, elevation = 4.dp)
        TaptRows {
            RowHeading("Video Settings")
            SwitchRow(settings.getValue(AUTO_PLAY), { onSet(AUTO_PLAY, it) }, note = "Auto play videos when I am on wifi")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NotificationsPreview() {
    TaptTheme { NotificationsScreen(NOTIFICATION_NAMES.associateWith { it != CAMPUS_POSTS }, { _, _ -> }, onBack = {}) }
}

@Preview(showBackground = true)
@Composable
private fun ContentPreview() {
    TaptTheme { ContentScreen(mapOf(AUTO_PLAY to true), { _, _ -> }, onBack = {}) }
}
