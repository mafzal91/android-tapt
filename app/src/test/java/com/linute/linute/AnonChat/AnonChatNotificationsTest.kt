package com.linute.linute.AnonChat

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.core.os.bundleOf
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.messaging.RemoteMessage
import com.linute.linute.API.MyFirebaseMessagingService
import com.linute.linute.LaunchActivity
import com.linute.linute.MainContent.CreateContent.Share.ShareActivity
import com.linute.linute.MainContent.CreateContent.Share.ShareRules
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import java.io.File
import kotlinx.coroutines.runBlocking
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
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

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

    /** All the way from Firebase, to an app that knows nothing yet but what the phone keeps. */
    private fun arrives(to: String?) {
        AnonChats.store.clear()
        manager.cancelAll()
        val push = bundleOf("action" to "anon chat", "chat" to CHAT, "message" to words)
        if (to != null) push.putString("to", to)
        Robolectric.setupService(MyFirebaseMessagingService::class.java).onMessageReceived(RemoteMessage(push))
    }

    @Test
    fun onlyTheAccountItIsForSeesIt() {
        server.preferences.edit().putString("userID", "me").commit()
        arrives(to = "someone else")
        assertTrue(shown.isEmpty())
        arrives(to = "me")
        assertEquals(setOf(CHAT), shown.keys)
        arrives(to = null) // from a server that doesn't say it
        assertEquals(setOf(CHAT), shown.keys)
    }

    @Test
    fun itIsForNobodyWhenNobodyIsSignedIn() {
        server.preferences.edit().putString("userID", "me").commit()
        Utils.resetUserInformation(server.preferences)
        arrives(to = "me")
        assertTrue(shown.isEmpty())
        // The account isn't known, though the phone says that there is one
        server.preferences.edit().putBoolean("isLoggedIn", true).commit()
        push(more = mapOf("to" to "me"))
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

    @Test
    fun anOldTapOpensNothing() {
        fun tap(flags: Int = 0) = Intent().putExtra("NOTIFICATION", LinuteConstants.ANON_CHAT).putExtra("chat", CHAT).addFlags(flags)
        fun chatAfter(intent: Intent, isMadeAgain: Boolean): String? {
            AnonChatNotifications.forgetOldTap(intent, isMadeAgain)
            return intent.getStringExtra(AnonChatNotifications.EXTRA_CHAT)
        }
        assertEquals(CHAT, chatAfter(tap(), isMadeAgain = false))
        assertNull("Android made the screen again", chatAfter(tap(), isMadeAgain = true))
        assertNull("from the recent apps", chatAfter(tap(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY), isMadeAgain = false))
    }

    // Opening a chat marks it as read, so only the app itself may open one

    @Test
    fun otherAppsAndLinksReachTwoScreensOnly() {
        val all = server.context.packageManager.getPackageInfo(server.context.packageName, PackageManager.GET_ACTIVITIES).activities!!
        val open = all.filter { it.exported && it.name.startsWith("com.linute.") }.map { it.name.substringAfterLast('.') }
        // The preview is in debug builds only
        assertEquals(setOf("LaunchActivity", "ShareActivity"), open.toSet() - "ThemePreviewActivity")
    }

    @Test
    fun andTheseTwoHandNothingOn() {
        server.preferences.edit().putString("collegeName", "x").putString("collegeId", "x").commit()
        val outside = Intent(Intent.ACTION_VIEW, Uri.parse("linute://anon-chat/view/$CHAT"))
            .setAction("anon chat $CHAT").putExtra("NOTIFICATION", LinuteConstants.ANON_CHAT).putExtra("chat", CHAT)

        val launch = Robolectric.buildActivity(LaunchActivity::class.java, outside).get()
        ReflectionHelpers.callInstanceMethod<Any?>(launch, "goToNextActivity")
        val share = Robolectric.buildActivity(ShareActivity::class.java, outside).get()
        ReflectionHelpers.callInstanceMethod<Any?>(
            share, "openComposer",
            ClassParameter.from(Context::class.java, server.context),
            ClassParameter.from(File::class.java, File("none")),
            ClassParameter.from(ShareRules.Kind::class.java, ShareRules.Kind.entries.first()),
        )
        repeat(2) {
            val next = shadowOf(launch).nextStartedActivity // one queue for both
            assertEquals(MainActivity::class.java.name, next.component!!.className)
            assertNull(next.data)
            assertNull(next.extras)
        }
        assertNull("and nothing else", shadowOf(share).nextStartedActivity)
    }

    private fun answered(status: Int, body: String) {
        server.reply(status, body)
        runBlocking { AnonChats(server.context).loadSettings() }
    }

    @Test
    fun theyGoWithTheFeatureAndAfterABan() {
        for (answer in listOf(FakeAnonServer.OFF, FakeAnonServer.Reply(403, "{}"), FakeAnonServer.Reply(410, "{}"))) {
            AnonChats.store.clear()
            push()
            assertEquals(1, shown.size)
            answered(answer.status, answer.body)
            assertTrue("${answer.status}", shown.isEmpty())
            push()
            assertTrue("a late one after ${answer.status}", shown.isEmpty())
        }
    }

    @Test
    fun theOthersStayWhenTheFeatureGoes() {
        val other = Notification.Builder(server.context).setSmallIcon(R.drawable.ic_stat_untitled_4_01).build()
        push()
        manager.notify(1, other) // the same number as these
        manager.notify("FCM-Notification:1", 0, other) // what Firebase shows by itself
        answered(FakeAnonServer.OFF.status, FakeAnonServer.OFF.body)
        assertEquals(setOf(null, "FCM-Notification:1"), shown.keys)
    }

    @Test
    fun aLateOneForAChatThatIsOverIsLeftOut() {
        fun knowing(change: AnonChatState.() -> AnonChatState) {
            AnonChats.store.clear()
            AnonChats.store.change(AnonChats.store.state.value.session) { withFeatureOn().withChat(chat()).change() }
            push()
        }
        knowing { withChat(chat(status = "ended")) }
        assertTrue(shown.isEmpty())
        knowing { withoutChat(CHAT) }
        assertTrue(shown.isEmpty())
        knowing { this }
        assertEquals(1, shown.size)
    }
}
