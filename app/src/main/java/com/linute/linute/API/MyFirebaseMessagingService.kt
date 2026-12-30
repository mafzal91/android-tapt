package com.linute.linute.API

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.bumptech.glide.Glide
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.linute.linute.AnonChat.AnonChatNotifications
import com.linute.linute.LaunchActivity
import com.linute.linute.LoginAndSignup.PreLoginActivity
import com.linute.linute.MainContent.Chat.ChatRoom
import com.linute.linute.MainContent.Chat.User
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.math.BigInteger
import java.util.concurrent.ExecutionException

/**
 * Shows the pushes. Android starts the app for one when it isn't running, so nothing here may
 * count on a screen that has been open. The manifest has the name of this class.
 */
class MyFirebaseMessagingService : FirebaseMessagingService() {

    /**
     * Called when the push token is first issued or rotated, usually with the
     * app in the background and no socket. Register it over REST, and give it
     * to the socket for its next handshake.
     */
    override fun onNewToken(token: String) {
        Log.d(TAG, "onNewToken")
        PushDevices.saveToken(this, token)
        PushDevices.register(this)
    }

    /**
     * Called when message is received. The server sends data-only messages whose
     * payload is a flat string map (see handlers/notification-android.ts).
     */
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val push = remoteMessage.data
        if (!isForThisAccount(push)) return

        val action = push["action"]
        if (action == AnonChatNotifications.ACTION) {
            createNotificationChannel()
            AnonChatNotifications.show(this, CHANNEL_ID, push)
            return
        }
        if (action == GLOBAL) sayThatItCame(push["nid"])
        show(push, action)
    }

    private fun sayThatItCame(id: String?) {
        LSDKAnalytics(this).postRecievedNotification(id, object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "failed to post global notification received")
            }

            override fun onResponse(call: Call, response: Response) {}
        })
    }

    /** Whether to show this push to whoever is signed in now. */
    private fun isForThisAccount(push: Map<String, String>): Boolean {
        // doesn't show notifications if user is logged out
        val account = getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, MODE_PRIVATE)
        val me = account.getString("userID", null) ?: return false
        // The server says whose it is. An older one doesn't.
        return "to" !in push || (me == push["to"] && account.getBoolean("isLoggedIn", false))
    }

    @SuppressLint("MissingPermission") // without it, Android shows nothing
    private fun show(push: Map<String, String>, action: String?) {
        val intent = buildIntent(push, action)
        val tap = PendingIntent.getActivity(
            this, System.currentTimeMillis().toInt(), intent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE,
        )

        // The server always sends an action
        val pictureUrl = if (action!! == MESSAGE) pictureOfChat(push) else pictureOfPerson(push)
        @Suppress("DEPRECATION") // the new way needs Android 13
        val room = intent.getParcelableExtra<ChatRoom>("chatRoom")
        val message = push["message"]

        createNotificationChannel()
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_untitled_4_01)
            .setColor(Color.BLACK)
            .setContentTitle(room?.getRoomName() ?: "Tapt")
            .setContentText(message)
            .setAutoCancel(true)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            .setContentIntent(tap)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        if (pictureUrl != null) load(pictureUrl)?.let { builder.setLargeIcon(round(it)) }

        // The end of the id, so that a newer push takes the place of an older one
        val id = BigInteger(push["event"] ?: push["room"] ?: "0", 16).toInt()
        val notification = builder.build()
        // Loading the picture can take a while, and the account may have changed since
        if (!isForThisAccount(push)) return
        NotificationManagerCompat.from(this).notify(id, notification)
    }

    private fun pictureOfChat(push: Map<String, String>): String? = try {
        push["roomProfileImage"]?.let { JSONObject(it).getString("original") }
    } catch (e: JSONException) {
        null
    }

    private fun pictureOfPerson(push: Map<String, String>): String {
        val picture = push["ownerProfileImage"].toString()
        return if (push["privacy"] == "1") Utils.getAnonImageUrl(picture) else Utils.getImageUrlOfUser(picture)
    }

    /** Waits for the picture. Null when it can't be loaded. */
    @Suppress("DEPRECATION")
    private fun load(url: String): File? = try {
        Glide.with(this).load(url).downloadOnly(256, 256).get()
    } catch (e: InterruptedException) {
        e.printStackTrace()
        null
    } catch (e: ExecutionException) {
        e.printStackTrace()
        null
    }

    // Required since Android 8; without a channel notifications are dropped.
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.app_name), NotificationManager.IMPORTANCE_HIGH)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun round(file: File): Bitmap {
        val options = BitmapFactory.Options()
        options.inJustDecodeBounds = true
        BitmapFactory.decodeFile(file.absolutePath, options)
        options.inSampleSize = maxOf(options.outWidth / 192, options.outHeight / 192)
        options.inJustDecodeBounds = false
        val picture = BitmapFactory.decodeFile(file.absolutePath, options)

        val round = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(round)
        val all = Rect(0, 0, picture.width, picture.height)
        val paint = Paint()
        paint.isAntiAlias = true
        canvas.drawOval(RectF(all), paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(picture, all, all, paint)
        picture.recycle()
        return round
    }

    /** What a tap opens. The screens read these extras by name. */
    private fun buildIntent(push: Map<String, String>, action: String?): Intent {
        val isLoggedIn = getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, MODE_PRIVATE).getBoolean("isLoggedIn", false)
        val intent = when {
            !isLoggedIn -> Intent(this, PreLoginActivity::class.java)
            action == null -> Intent(this, MainActivity::class.java)
            else -> when (val type = getNotificationType(action)) {
                LinuteConstants.MISC -> Intent(this, LaunchActivity::class.java)
                LinuteConstants.GLOBAL -> Intent(this, LaunchActivity::class.java)
                    .putExtra(LaunchActivity.EXTRA_REPORT_NOTIF_OPENED, true)
                    .putExtra(LaunchActivity.EXTRA_NOTIF_ID, push["nid"])
                else -> mainScreen(type, push)
            }
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    private fun mainScreen(type: Int, push: Map<String, String>): Intent {
        val intent = Intent(this, MainActivity::class.java).putExtra("NOTIFICATION", type)
        when (type) {
            LinuteConstants.MESSAGE -> try {
                intent.putExtra("chatRoom", chatRoom(push))
            } catch (e: JSONException) {
                e.printStackTrace()
            }
            LinuteConstants.FEED_DETAIL -> intent.putExtra("event", push["event"])
            else -> intent.putExtra("user", push["user"])
        }
        return intent
    }

    @Throws(JSONException::class)
    private fun chatRoom(push: Map<String, String>): ChatRoom {
        val image = JSONObject(push["roomProfileImage"] ?: "{original:'', thumbnail:''}")
        val everyone = JSONArray(push["roomUsers"] ?: "[]")
        val me = Utils.getMyId(applicationContext)

        val users = ArrayList<User>(everyone.length())
        for (i in 0 until everyone.length()) {
            val user = everyone.getJSONObject(i)
            val id = user.getString("id")
            if (id != me) users.add(User(id, user.getString("firstName"), "", ""))
        }

        return ChatRoom(
            roomId = push["room"] ?: "",
            roomType = push["roomType"]?.toInt() ?: ChatRoom.ROOM_TYPE_GROUP,
            roomName = push["roomNameOfGroup"],
            roomImage = image.getString("thumbnail"),
            users = users,
            lastMessage = "",
            hasUnread = true,
            time = 0,
            isMuted = false,
            mutedUntil = 0,
        )
    }

    companion object {

        private const val TAG = "MyFirebaseMsgService"

        // Android keeps what a person has set for this channel
        private const val CHANNEL_ID = "tapt"

        // What the server calls them
        private const val MESSAGE = "messager"
        private const val GLOBAL = "notification global"

        @JvmStatic
        @VisibleForTesting
        fun getNotificationType(action: String): Int = when (action) {
            "commented status", "commented photo", "commented video",
            "also commented status", "also commented photo", "also commented video",
            "liked status", "liked photo", "liked video", "liked comment", "mentioned",
            "friend posted status", "friend posted photo", "friend posted video",
            -> LinuteConstants.FEED_DETAIL
            "friend joined", "follower", "matched" -> LinuteConstants.PROFILE
            MESSAGE -> LinuteConstants.MESSAGE
            GLOBAL -> LinuteConstants.GLOBAL
            else -> LinuteConstants.MISC
        }
    }
}
