package com.linute.linute.AnonChat

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.LinuteConstants

/**
 * The notifications of anonymous chats, one for each chat. The server wrote the text, and it never
 * names someone who is hidden. Nothing is added to it: no picture, no person, and the tap carries
 * the chat's id only.
 */
object AnonChatNotifications {

    /** The push's action. */
    const val ACTION = "anon chat"

    /** Where the tap has the chat's id. */
    const val EXTRA_CHAT = "chat"

    // The chat's id is the tag. No other notification of the app has one.
    private const val ID = 1

    private var app: Context? = null

    /** Signing out has no context of its own. */
    @JvmStatic
    fun init(context: Context) {
        app = context.applicationContext
    }

    /** Shows a push, if it is one of these. The [channel] must exist. */
    @SuppressLint("MissingPermission") // without it, Android shows nothing
    @JvmStatic
    fun show(context: Context, channel: String, push: Map<String, String>) {
        val chat = push["chat"].orEmpty()
        val text = push["message"].orEmpty()
        val account = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
        if (chat.isEmpty() || text.isEmpty() || !account.getBoolean("isLoggedIn", false)) return
        // The server says whose it is. An older one doesn't.
        if ("to" in push && push["to"] != account.getString("userID", null)) return
        // Sent just before the app came back
        if (AnonChats.onScreen == chat) return
        // Sent before the app heard that the chat is over, or the whole feature
        if (!AnonChats.store.state.value.canHaveNews(chat)) return

        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_untitled_4_01)
            .setColor(Color.BLACK)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            // Whether a locked phone shows the text is up to the phone's own setting
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            .setContentIntent(tap(context, chat))
            .build()
        NotificationManagerCompat.from(context).notify(chat, ID, notification)
    }

    private fun tap(context: Context, chat: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            // Android tells two of these apart by the action, not by what they carry
            .setAction("$ACTION $chat")
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("NOTIFICATION", LinuteConstants.ANON_CHAT)
            .putExtra(EXTRA_CHAT, chat)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /**
     * Call it when the main screen is made. Android hands an old tap over again when it makes the
     * screen again, or when someone opens the app from the recent ones. That may not open the chat,
     * because opening it marks it as read.
     */
    @JvmStatic
    fun forgetOldTap(intent: Intent, isMadeAgain: Boolean) {
        if (isMadeAgain || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) intent.removeExtra(EXTRA_CHAT)
    }

    /** The chat is on the screen now. */
    fun remove(context: Context, chat: String) = NotificationManagerCompat.from(context).cancel(chat, ID)

    /** When the account signs out or is banned, or the feature goes away. */
    fun removeAll() {
        val manager = app?.getSystemService(NotificationManager::class.java) ?: return
        manager.activeNotifications.filter { it.tag != null && it.id == ID }.forEach { manager.cancel(it.tag, ID) }
    }
}
