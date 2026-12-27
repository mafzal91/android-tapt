package com.linute.linute.API

import android.content.Context
import com.linute.linute.MainContent.Uploading.CountingRequestBody
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import java.io.IOException
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response

/**
 * Created by QiFeng on 12/12/15.
 */
class LSDKEvents(context: Context) {

    private val mToken: String =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", "")!!

    fun getEvents(ending: String, param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.get(arrayOf("events", ending), API_Methods.getMainHeader(mToken), param, callback)

    fun getEventWithId(id: String?, callback: Callback): Call =
        API_Methods.get(arrayOf("events", id), API_Methods.getMainHeader(mToken), null, callback)

    fun getPollWithId(id: String?, callback: Callback): Call =
        API_Methods.get(arrayOf("polls", id), API_Methods.getMainHeader(mToken), null, callback)

    fun getComments(param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.get(arrayOf("comments"), API_Methods.getMainHeader(mToken), param, callback)

    /** Waits for the answer, so don't call it on the main thread. */
    @Throws(IOException::class)
    fun postEvent(token: String, param: Map<String, Any?>, listener: CountingRequestBody.Listener): Response =
        API_Methods.postWithProgress("events", API_Methods.getMainHeader(token), param, listener)

    fun reportEvent(reason: Int, postID: String?, callback: Callback): Call {
        val params = mapOf("event" to postID, "reason" to reason)
        return API_Methods.post("reports", API_Methods.getMainHeader(mToken), params, callback)
    }

    fun deleteEvent(postID: String?, callback: Callback): Call {
        val params = mapOf("id" to postID, "isDeleted" to 1)
        return API_Methods.put("events/$postID", API_Methods.getMainHeader(mToken), params, callback)
    }

    fun revealEvent(postID: String?, makeAnon: Boolean, wasPrivacyChanged: Boolean, callback: Callback): Call =
        API_Methods.put(
            "events/$postID", API_Methods.getMainHeader(mToken), privacy(makeAnon, wasPrivacyChanged), callback,
        )

    // No reason: the app doesn't ask for one, and the server stores none (backend PR 85)
    fun reportComment(commentId: String?, userId: String?, callback: Callback): Call {
        val params = mapOf("owner" to userId, "comment" to commentId)
        return API_Methods.post("reports", API_Methods.getMainHeader(mToken), params, callback)
    }

    fun revealComment(commentId: String?, makeAnon: Boolean, wasPrivacyChanged: Boolean, callback: Callback): Call =
        API_Methods.put(
            "comments/$commentId", API_Methods.getMainHeader(mToken), privacy(makeAnon, wasPrivacyChanged), callback,
        )

    fun deleteComment(commentId: String?, callback: Callback): Call =
        API_Methods.put(
            "comments/$commentId", API_Methods.getMainHeader(mToken), mapOf("isDeleted" to 1), callback,
        )

    fun getPolls(trend: String?, callback: Callback): Call {
        val params = if (trend != null) mapOf("trend" to trend) else emptyMap()
        return API_Methods.get(arrayOf("polls"), API_Methods.getMainHeader(mToken), params, callback)
    }

    private fun privacy(makeAnon: Boolean, wasPrivacyChanged: Boolean): Map<String, Any?> =
        mapOf("privacy" to if (makeAnon) 1 else 0, "isPrivacyChanged" to !wasPrivacyChanged)
}
