package com.linute.linute.API

import android.content.Context
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.Call
import okhttp3.Callback

/**
 * Created by QiFeng on 2/6/16.
 */
class LSDKFriends(context: Context) {

    private val mToken: String =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", "")!!

    fun getFriends(userId: String?, following: Boolean, skip: String, callback: Callback): Call {
        val param = mapOf(
            "action[0]" to if (following) "following" else "follower",
            "owner" to userId,
            "limit" to "25",
            "skip" to skip,
        )
        return API_Methods.get(arrayOf("activities"), API_Methods.getMainHeader(mToken), param, callback)
    }

    fun getFriendsForMention(
        userId: String?,
        fullname: String,
        postId: String?,
        skip: String,
        callback: Callback,
    ): Call {
        val param = mapOf(
            "owner" to userId,
            "limit" to "25",
            "skip" to skip,
            "event" to postId,
            "fullName" to fullname,
        )
        return API_Methods.post("friends/mentions", API_Methods.getMainHeader(mToken), param, callback)
    }

    fun getSendToList(param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.post("friends/shared", API_Methods.getMainHeader(mToken), param, callback)
}
