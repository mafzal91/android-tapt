package com.linute.linute.AnonChat

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.core.os.bundleOf
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.messaging.RemoteMessage
import com.linute.linute.API.MyFirebaseMessagingService
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class AnonChatNotificationsTest {

    @get:Rule
    val server = FakeAnonServer()

    private val words = "🕵️ $SECRET_ALIAS: $SECRET_TEXT"
    private val manager get() = server.context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val shown get() = manager.activeNotifications.associate { it.tag to it.notification }

    @Before
    fun start() = AnonChatNotifications.init(server.context)

    private fun push(chat: String = CHAT, text: String = words, more: Map<String, String> = emptyMap()) =
        AnonChatNotifications.show(
            server.context, "tapt",
            mapOf("action" to "anon chat", "chat" to chat, "message" to text, "path" to "linute://anon-chat/view/$chat") + more,
        )

    private fun Notification.text(key: String) = extras.getCharSequence(key).toString()

    @Test
    fun itSaysWhatTheServerWroteAndNothingElse() {
        // The server never sends these. If it did, they must go nowhere.
        push(more = mapOf("ownerFullName" to SECRET_NAME, "ownerID" to SECRET_PERSON, "ownerProfileImage" to "face"))
        val notification = shown.getValue(CHAT)
        assertEquals("Tapt", notification.text(Notification.EXTRA_TITLE))
        assertEquals(words, notification.text(Notification.EXTRA_TEXT))
        assertEquals(words, notification.text(Notification.EXTRA_BIG_TEXT))
        assertNull("no picture", notification.getLargeIcon())
        assertEquals(R.drawable.ic_stat_untitled_4_01, notification.smallIcon.resId)
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        assertTrue("no call to load one", server.requests.isEmpty())
        val all = notification.extras.keySet().joinToString { "${notification.extras[it]}" }
        assertFalse(SECRET_NAME in all || SECRET_PERSON in all)
    }

    @Test
    fun aTapCarriesTheIdOfTheChatOnly() {
        push()
        val intent = shadowOf(shown.getValue(CHAT).contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, intent.component!!.className)
        val extras: Bundle = intent.extras!!
        assertEquals(setOf("NOTIFICATION", "chat"), extras.keySet())
        assertEquals(LinuteConstants.ANON_CHAT, extras.getInt("NOTIFICATION"))
        assertEquals(CHAT, extras.getString("chat"))
        assertNull(intent.data)
    }

    @Test
    fun eachChatHasOneAndTheNextTakesItsPlace() {
        push()
        push("bbbbbbbbbbbbbbbbbbbbbbbb", "other")
        push(text = "newer")
        assertEquals(2, shown.size)
        assertEquals("newer", shown.getValue(CHAT).text(Notification.EXTRA_TEXT))
        val taps = shown.values.map { it.contentIntent }
        assertNotEquals("each opens its own chat", taps[0], taps[1])
    }

    @Test
    fun aChatOnTheScreenNeedsNone() {
        AnonChats.onScreen = CHAT
        push()
        assertTrue(shown.isEmpty())
    }

    @Test
    fun signedOutThereIsNone() {
        server.preferences.edit().putBoolean("isLoggedIn", false).commit()
        push()
        assertTrue(shown.isEmpty())
    }

    @Test
    fun aPushWithoutAChatOrATextIsLeftOut() {
        push(chat = "")
        push(text = "")
        assertTrue(shown.isEmpty())
    }

    @Test
    fun signingOutTakesAwayTheseAndLeavesTheOthers() {
        push()
        push("bbbbbbbbbbbbbbbbbbbbbbbb")
        manager.notify(1, Notification.Builder(server.context).setSmallIcon(R.drawable.ic_stat_untitled_4_01).build())
        Utils.resetUserInformation(server.preferences)
        assertEquals(setOf(null), shown.keys)
    }

    @Test
    fun nothingIsLogged() {
        server.preferences.edit().putString("userID", "me").commit()
        ShadowLog.clear()
        // All the way from Firebase
        Robolectric.setupService(MyFirebaseMessagingService::class.java).onMessageReceived(
            RemoteMessage(bundleOf("action" to "anon chat", "chat" to CHAT, "message" to words, "ownerProfileImage" to "face")),
        )
        assertEquals(words, shown.getValue(CHAT).text(Notification.EXTRA_TEXT))
        assertNull(shown.getValue(CHAT).getLargeIcon())
        Log.w("Canary", "seen")
        val log = ShadowLog.getLogs().joinToString { "${it.tag} ${it.msg}" }
        assertTrue("Canary seen" in log)
        for (secret in listOf(CHAT, SECRET_ALIAS, SECRET_TEXT)) assertFalse(secret in log)
    }
}
