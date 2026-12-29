package com.linute.linute.UtilsAndHelpers

import android.app.AlertDialog
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.linute.linute.API.API_Methods
import com.linute.linute.MainContent.DiscoverFragment.Post
import com.linute.linute.MainContent.FeedDetailFragment.Comment
import com.linute.linute.Socket.TaptSocket
import io.socket.client.AckWithTimeout
import org.json.JSONException
import org.json.JSONObject

/**
 * Created by mikhail on 11/19/16.
 */
object BlockHelper {

    private const val ANSWER_TIMEOUT_MS = 10_000L

    @JvmStatic
    fun blockUserFromCommentDialog(context: Context, comment: Comment): AlertDialog =
        dialog(context, if (comment.isAnon) "this Anon" else comment.commentUserName) {
            if (comment.isAnon) block(context, "author", "comment", comment.commentPostId)
            else block(context, "real", "user", comment.commentUserId)
        }

    @JvmStatic
    fun blockUserFromPostDialog(context: Context, post: Post): AlertDialog =
        dialog(context, if (post.privacy == 1) "this Anon" else post.userName) {
            if (post.privacy == 1) block(context, "author", "event", post.id)
            else block(context, "real", "user", post.userId)
        }

    private fun dialog(context: Context, name: String?, block: () -> Unit): AlertDialog =
        AlertDialog.Builder(context)
            .setTitle("Block $name?")
            .setMessage("You will not see any posts or comments from this user")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Block") { _, _ -> block() }
            .create()

    /**
     * Sends users:block:real (a person, by "user" id) or users:block:author (whoever wrote an
     * "event" or a "comment"), and says so when the server didn't store the block.
     */
    private fun block(context: Context, kind: String, idName: String, id: String?) {
        // the answer can arrive after the screen is closed
        val appContext = context.applicationContext

        val body = JSONObject()
        try {
            body.put("block", true)
            body.put(idName, id)
        } catch (e: JSONException) {
            e.printStackTrace()
        }

        TaptSocket.getInstance()!!.emit(
            API_Methods.VERSION + ":users:block:" + kind, body,
            object : AckWithTimeout(ANSWER_TIMEOUT_MS) {
                override fun onSuccess(vararg args: Any?) {
                    val answer = args.firstOrNull()
                    if (answer is JSONObject && answer.optBoolean("blocked")) return
                    onMainThread { Utils.showServerErrorToast(appContext, answer.toString()) }
                }

                override fun onTimeout() {
                    // A lost connection calls this without stopping the timer, which would call it again
                    cancelTimer()
                    onMainThread { Utils.showBadConnectionToast(appContext) }
                }
            },
        )
    }

    private fun onMainThread(run: Runnable) {
        Handler(Looper.getMainLooper()).post(run)
    }
}
