package com.linute.linute.MainContent.Settings

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.FrameLayout
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.linute.linute.API.API_Methods
import com.linute.linute.API.DeviceInfoSingleton
import com.linute.linute.API.PushDevices
import com.linute.linute.AnonChat.AnonChatSettingsActivity
import com.linute.linute.AnonChat.AnonChats
import com.linute.linute.BuildConfig
import com.linute.linute.Compose.RowGap
import com.linute.linute.Compose.RowHeading
import com.linute.linute.Compose.RowLine
import com.linute.linute.Compose.TaptRow
import com.linute.linute.Compose.TaptRows
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.Compose.TaptToolbar
import com.linute.linute.LoginAndSignup.CollegePickerActivity
import com.linute.linute.LoginAndSignup.PreLoginActivity
import com.linute.linute.MainContent.Chat.ChatFragment
import com.linute.linute.MainContent.Chat.User
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.BaseSocketActivity
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import com.linute.linute.UtilsAndHelpers.WebViewActivity
import kotlinx.coroutines.launch
import java.util.Date

/** The list of settings, and the chat with TaptHQ over it. */
class SettingActivity : BaseSocketActivity() {

    /** Whether the profile was changed, so the screen before can load it again. */
    private var isUpdateNeeded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isStaff = Utils.isStaff(this)
        val version = version()
        setContentView(FrameLayout(this).apply {
            id = R.id.window // the chat goes in here too
            addView(ComposeView(context).apply {
                setContent {
                    val anonChats by AnonChats.store.state.collectAsState()
                    TaptTheme { SettingsScreen(anonChats.isOn, isStaff, version, ::open) }
                }
            })
        })

        // Each time the screen comes to the front
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { AnonChats(this@SettingActivity).loadSettings() }
        }
    }

    @Suppress("DEPRECATION") // toLocaleString, the way it was always written here
    private fun version(): String {
        val built = if (API_Methods.IS_DEV_BUILD) " @" + Date(BuildConfig.TIMESTAMP).toLocaleString() else ""
        return "v" + DeviceInfoSingleton.getInstance(this).versionCode + "api" + API_Methods.VERSION + built
    }

    private fun open(row: Row): Unit = when (row) {
        Row.BACK -> onBackPressedDispatcher.onBackPressed()
        Row.EDIT_PROFILE -> editProfile()
        Row.CHANGE_EMAIL -> open(ChangeEmailActivity::class.java)
        Row.CHANGE_PHONE -> open(ChangePhoneActivity::class.java)
        Row.CHANGE_PASSWORD -> open(ChangePasswordActivity::class.java)
        Row.MANAGE_ACCOUNT -> open(ManageAccountActivity::class.java)
        Row.NOTIFICATIONS -> open(BasicSettingsActivity::class.java) {
            putExtra(BasicSettingsActivity.ARG_TYPE, BasicSettingsActivity.NOTIFICATIONS)
        }
        Row.CONTENT -> open(BasicSettingsActivity::class.java) {
            putExtra(BasicSettingsActivity.ARG_TYPE, BasicSettingsActivity.CONTENT)
        }
        Row.TALK_TO_US -> talkToUs()
        Row.FEEDBACK -> open(FeedbackActivity::class.java)
        Row.ATTRIBUTIONS -> open(AttributionsActivity::class.java)
        Row.ANON_CHAT -> open(AnonChatSettingsActivity::class.java)
        Row.PRIVACY_POLICY -> open(WebViewActivity::class.java) {
            putExtra(WebViewActivity.LOAD_URL, "https://www.tapt.mafz.al/privacy-policy")
        }
        Row.TERMS -> open(WebViewActivity::class.java) {
            putExtra(WebViewActivity.LOAD_URL, "https://www.tapt.mafz.al/terms-of-service")
        }
        Row.LOG_OUT -> logOut(this)
        Row.ABOUT -> {} // just the version
        Row.CHANGE_COLLEGE -> open(CollegePickerActivity::class.java)
    }

    private fun open(screen: Class<out Activity>, extras: Intent.() -> Unit = {}) =
        startActivity(Intent(this, screen).apply(extras))

    private fun talkToUs() {
        val us = User("56be0e665e504abb121290b0", "TaptHQ", "", null)
        addFragmentOnTop(ChatFragment.newInstance(null, arrayListOf(us)), "Chat")
    }

    // Whether the profile was changed

    @Suppress("DEPRECATION")
    private fun editProfile() = startActivityForResult(Intent(this, EditProfileInfoActivity::class.java), EDIT_PROFILE)

    @SuppressLint("MissingSuperCall") // as before, so an answer for the chat gets lost
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == EDIT_PROFILE && resultCode == RESULT_OK) setUpdateNeeded(true)
    }

    // Tells MainActivity right away, not when leaving, so every way back reports it
    private fun setUpdateNeeded(isNeeded: Boolean) {
        isUpdateNeeded = isNeeded
        setResult(if (isNeeded) RESULT_OK else RESULT_CANCELED)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("NeedUpdate", isUpdateNeeded)
        super.onSaveInstanceState(outState)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        setUpdateNeeded(savedInstanceState.getBoolean("NeedUpdate"))
    }

    // For the chat

    override fun addFragmentToContainer(fragment: Fragment) = addFragmentToContainer(fragment, null)

    override fun addFragmentToContainer(fragment: Fragment, tag: String?) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.window, fragment, tag)
            .addToBackStack(null)
            .commit()
    }

    override fun addFragmentOnTop(fragment: Fragment, tag: String?) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.frag_fade_in, R.anim.hold, R.anim.hold, R.anim.frag_fade_out)
            .add(R.id.window, fragment, tag)
            .addToBackStack(null)
            .commit()
    }

    override fun replaceContainerWithFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.frag_fade_in, R.anim.hold)
            .replace(R.id.window, fragment)
            .addToBackStack(null)
            .commit()
    }

    companion object {
        private const val EDIT_PROFILE = 1

        /** Also for the college picker, where the socket was never opened. */
        @JvmStatic
        fun logOut(activity: Activity) {
            // while the login token still works
            PushDevices.unregister(activity)
            //clear saved information
            Utils.resetUserInformation(activity.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, MODE_PRIVATE))
            Utils.deleteTempSharedPreference(activity.getSharedPreferences(LinuteConstants.SHARED_TEMP_NAME, MODE_PRIVATE))

            TaptSocket.getInstance()?.forceDisconnect()
            TaptSocket.clear()

            val intent = Intent(activity, PreLoginActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK) //don't let them come back
            activity.startActivity(intent)
            activity.finish()
        }
    }
}

/** What can be tapped. */
private enum class Row {
    BACK, EDIT_PROFILE, CHANGE_EMAIL, CHANGE_PHONE, CHANGE_PASSWORD, MANAGE_ACCOUNT,
    NOTIFICATIONS, CONTENT, TALK_TO_US, FEEDBACK, ATTRIBUTIONS,
    ANON_CHAT, PRIVACY_POLICY, TERMS, LOG_OUT, ABOUT, CHANGE_COLLEGE,
}

/**
 * The anonymous chat is there only while the server has the feature, and the college only for staff,
 * because the server takes it from nobody else.
 */
@Composable
private fun SettingsScreen(hasAnonChat: Boolean, isStaff: Boolean, version: String, onOpen: (Row) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TaptToolbar("Settings", { onOpen(Row.BACK) }, elevation = 4.dp)
        TaptRows {
            RowHeading("ACCOUNT")
            TaptRow("Edit Profile", { onOpen(Row.EDIT_PROFILE) })
            RowLine()
            TaptRow("Change email", { onOpen(Row.CHANGE_EMAIL) })
            RowLine()
            TaptRow("Change Phone Number", { onOpen(Row.CHANGE_PHONE) })
            RowLine()
            TaptRow("Change Password", { onOpen(Row.CHANGE_PASSWORD) })
            RowLine()
            TaptRow("Manage Account", { onOpen(Row.MANAGE_ACCOUNT) })
            RowGap()

            RowHeading("SUPPORT")
            TaptRow("Notification Settings", { onOpen(Row.NOTIFICATIONS) })
            RowLine()
            TaptRow("Content Settings", { onOpen(Row.CONTENT) })
            RowLine()
            TaptRow("Talk to Us", { onOpen(Row.TALK_TO_US) })
            RowLine()
            TaptRow("Give Feedback", { onOpen(Row.FEEDBACK) })
            RowLine()
            TaptRow("Attributions", { onOpen(Row.ATTRIBUTIONS) })
            RowGap()

            RowHeading("Privacy")
            if (hasAnonChat) {
                TaptRow(stringResource(R.string.anon_chat_title), { onOpen(Row.ANON_CHAT) })
                RowLine()
            }
            TaptRow("Privacy Policy", { onOpen(Row.PRIVACY_POLICY) })
            RowLine()
            TaptRow("Terms of Service", { onOpen(Row.TERMS) })
            RowGap()

            RowHeading("") // as much space as with words
            LogOutRow { onOpen(Row.LOG_OUT) }
            RowLine()
            TaptRow("About", { onOpen(Row.ABOUT) }, note = version)
            if (isStaff) {
                RowLine()
                TaptRow("Change College", { onOpen(Row.CHANGE_COLLEGE) })
            }
        }
    }
}

/** Still the old row. It moves on its own. */
@Composable
private fun LogOutRow(onClick: () -> Unit) {
    Box(Modifier.clickable(interactionSource = null, indication = ripple(color = Color.Black), onClick = onClick)) {
        AndroidView(
            { context -> ColoredPreference(context).apply { title = "Log Out" }.getView(null, FrameLayout(context)) },
            Modifier.fillMaxWidth(),
        )
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun SettingsPreview() {
    TaptTheme { SettingsScreen(hasAnonChat = true, isStaff = true, version = "v1", onOpen = {}) }
}
