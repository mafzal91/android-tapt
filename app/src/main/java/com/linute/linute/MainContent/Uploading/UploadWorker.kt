package com.linute.linute.MainContent.Uploading

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.linute.linute.API.LSDKEvents
import com.linute.linute.LoginAndSignup.PreLoginActivity
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.ExecutionException

/** WorkManager saves the name of this class on the phone, so it must not change. */
class UploadWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    private val mNotificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val mBuilder: NotificationCompat.Builder

    private var mLastPercent = -1

    init {
        // Required since Android 8. Low importance: progress updates shouldn't make a sound.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            mNotificationManager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Uploads", NotificationManager.IMPORTANCE_LOW),
            )
        }
        mBuilder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
    }

    // Android 11 and older run expedited work as a foreground service, and ask for this first
    override fun getForegroundInfo(): ForegroundInfo = foregroundInfo(preparingNotification())

    override fun doWork(): Result {
        val saved = File(inputData.getString(KEY_POST)!!)
        val post = try {
            PendingUploadPost.fromJson(saved.readText())
        } catch (e: IOException) {
            return forget(saved, e)
        } catch (e: JSONException) {
            return forget(saved, e)
        }

        val posted = try {
            send(post)
        } catch (e: IOException) {
            Log.w(TAG, "doWork: upload failed", e)
            false
        } catch (e: OutOfMemoryError) {
            // The whole video is held in memory as text, which a large one doesn't fit. WorkManager
            // would swallow the error, so nothing would tell the user it was lost.
            Log.w(TAG, "doWork: upload failed", e)
            false
        }

        // Lost the network or ran out of time. WorkManager runs this again later, so don't tell
        // the user it failed.
        if (!posted && isStopped) return Result.retry()

        // Retrying from the notification saves the post again
        saved.delete()

        mNotificationManager.cancel(PROGRESS_ID)
        if (posted) {
            // Kept after a failure, which offers a retry
            deleteUploadCopy(applicationContext.filesDir, File(Uri.parse(post.imagePath).path!!))
            sayPosted(post)
        } else {
            sayFailed(post)
        }

        // Also for a failed post, which the notification reports. Result.failure() would fail every
        // upload queued behind this one.
        return Result.success()
    }

    /** Nothing left to upload, or to offer a retry for. */
    private fun forget(saved: File, e: Exception): Result {
        Log.w(TAG, "doWork: can't read the saved post", e)
        saved.delete()
        return Result.success()
    }

    /** Whether the server took it. */
    @Throws(IOException::class)
    private fun send(post: PendingUploadPost): Boolean {
        val imageUri = Uri.parse(post.imagePath)
        if (!File(imageUri.path!!).exists()) {
            Log.i(TAG, "send: no image")
            return false
        }

        @Suppress("DEPRECATION") // the new way needs Android 9
        val image = MediaStore.Images.Media.getBitmap(applicationContext.contentResolver, imageUri)

        mBuilder.setLargeIcon(Bitmap.createScaledBitmap(image, 100, (100f * image.height / image.width).toInt(), false))
        startForeground(preparingNotification())

        val params = hashMapOf<String, Any?>(
            "id" to post.id,
            "college" to post.collegeId,
            "privacy" to post.privacy,
            "isAnonymousCommentsDisabled" to post.isAnonymousCommentsDisabled,
            "title" to post.title,
            "memes" to JSONArray(post.stickers),
            "filters" to JSONArray(post.filters),
            "trends" to JSONArray(post.trends),
            "users" to JSONArray(post.people),
            "geo" to JSONObject().put("coordinates", JSONArray().put(post.latitude).put(post.longitude)),
            "type" to post.type,
            "owner" to post.owner,
            "images" to JSONArray().put(
                if (post.type == 0) Utils.encodeImageBase64HighRes(image) else Utils.encodeImageBase64(image),
            ),
        )
        if (post.trendId != null) params["trend"] = post.trendId
        if (post.videoPath != null) {
            val video = File(post.videoPath)
            if (!video.exists()) {
                Log.d(TAG, "send: no video")
                return false
            }
            params["videos"] = JSONArray().put(Utils.encodeFileBase64(video))
        }

        val pending = countPendingUploads()
        try {
            return LSDKEvents(applicationContext)
                .postEvent(post.userToken!!, params) { sent, all -> sayProgress((100 * sent / all).toInt(), pending) }
                .use { it.isSuccessful }
        } finally {
            image.recycle()
        }
    }

    private fun countPendingUploads(): Int = try {
        WorkManager.getInstance(applicationContext).getWorkInfosForUniqueWork(UNIQUE_WORK).get()
            .count { !it.state.isFinished }
    } catch (e: ExecutionException) {
        1
    } catch (e: InterruptedException) {
        1
    }

    private fun preparingNotification(): Notification = mBuilder
        .setContentTitle("Preparing for upload")
        .setContentText("")
        .setProgress(0, 0, true)
        .setContentIntent(null)
        .setAutoCancel(false)
        .build()

    private fun foregroundInfo(notification: Notification) =
        ForegroundInfo(PROGRESS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

    /**
     * Keeps a long upload from being stopped. Android 12 and newer refuse this if the app has gone
     * to the background by now. The upload goes ahead anyway, and only a very long one gets
     * stopped and started over.
     */
    private fun startForeground(notification: Notification) {
        val refused = try {
            setForegroundAsync(foregroundInfo(notification)).get()
            return
        } catch (e: ExecutionException) {
            e
        } catch (e: InterruptedException) {
            e
        } catch (e: IllegalStateException) {
            e
        }
        Log.w(TAG, "startForeground: not allowed", refused)
        mNotificationManager.notify(PROGRESS_ID, notification)
    }

    private fun sayProgress(percent: Int, pending: Int) {
        // This is called for every 2KB, far more often than Android shows updates
        if (percent == mLastPercent) return
        mLastPercent = percent

        mBuilder.setContentTitle("Uploading content")
            .setContentText("$pending ${if (pending > 1) "files" else "file"} remaining")
            .setProgress(100, percent, false)
        mNotificationManager.notify(PROGRESS_ID, mBuilder.build())
    }

    private fun sayPosted(post: PendingUploadPost) {
        val what = when (post.type) {
            0 -> "Status"
            1 -> "Image"
            2 -> "Video"
            else -> "Post"
        }
        mBuilder.setContentTitle("Upload complete")
            .setContentText("$what has been posted")
            .setSmallIcon(R.drawable.ic_stat_untitled_4_01)
            .setProgress(0, 0, false)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(applicationContext, 0, intentFor(post.id), INTENT_FLAGS))
        mNotificationManager.notify(DONE_ID, mBuilder.build())
    }

    private fun intentFor(postId: String?): Intent {
        val context = applicationContext
        val isLoggedIn = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean("isLoggedIn", false)
        val intent = if (isLoggedIn) {
            Intent(context, MainActivity::class.java)
                .putExtra("NOTIFICATION", LinuteConstants.FEED_DETAIL)
                .putExtra("show_update", false)
                .putExtra("event", postId)
        } else {
            Intent(context, PreLoginActivity::class.java)
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    private fun sayFailed(post: PendingUploadPost) {
        val notificationId = post.id!!.hashCode()
        val retry = Intent(applicationContext, UploadRetryReceiver::class.java)
            .putExtra(PendingUploadPost.PENDING_POST_KEY, post)
        mBuilder.setProgress(0, 0, false)
            .setSmallIcon(R.drawable.ic_stat_untitled_4_01)
            .setContentTitle("File failed to upload")
            .setContentText("Tap to retry")
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getBroadcast(applicationContext, notificationId, retry, INTENT_FLAGS))
        mNotificationManager.notify(notificationId, mBuilder.build())
    }

    companion object {

        private const val TAG = "UploadWorker"

        const val UNIQUE_WORK = "uploads"

        // the file the post waits in
        private const val KEY_POST = "post"

        private const val CHANNEL_ID = "uploads"

        // A foreground notification can't use 0, and goes away when the work ends. The result needs
        // an id of its own to stay on screen.
        private const val PROGRESS_ID = 1
        private const val DONE_ID = 2

        private const val INTENT_FLAGS =
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        /** Where posts wait, with their private pictures. */
        @JvmStatic
        fun uploadDir(filesDir: File): File = File(filesDir, "uploads")

        /** Deletes a posted picture if it was a private copy. Pictures/Tapt and other files stay. */
        @JvmStatic
        fun deleteUploadCopy(filesDir: File, image: File) {
            if (uploadDir(filesDir) == image.parentFile) image.delete()
        }

        /**
         * Uploads run one at a time, oldest first, once there is a network. Each one holds a whole file
         * in memory, so running them together could run out.
         */
        @JvmStatic
        fun enqueue(context: Context, post: PendingUploadPost) {
            val saved = try {
                save(context, post)
            } catch (e: IOException) {
                // Only when storage is full or failing
                Log.w(TAG, "enqueue: can't save the post", e)
                return
            } catch (e: JSONException) {
                Log.w(TAG, "enqueue: can't save the post", e)
                return
            }

            val request = OneTimeWorkRequest.Builder(UploadWorker::class.java)
                .setInputData(Data.Builder().putString(KEY_POST, saved.path).build())
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }

        /** Kept in files, not the cache, which Android can clear while the upload waits for a network. */
        @Throws(IOException::class, JSONException::class)
        private fun save(context: Context, post: PendingUploadPost): File {
            val dir = uploadDir(context.filesDir)
            if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Can't create $dir")

            val file = File.createTempFile("post", ".json", dir)
            file.writeText(post.toJson())
            return file
        }
    }
}
