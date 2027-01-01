package com.linute.linute.API

import android.content.Context
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.Call
import okhttp3.Callback

/**
 * Created by QiFeng on 1/8/16.
 */
class LSDKActivity(context: Context) {

    private val mToken: String
    private val mUserId: String

    init {
        val preferences = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
        mToken = preferences.getString("userToken", "")!!
        mUserId = preferences.getString("userID", "")!!
    }

    /** Use a negative skip to send none. */
    fun getActivities(skip: Int, limit: Int, callback: Callback): Call {
        val params = HashMap<String, Any?>()
        if (skip >= 0) params["skip"] = skip.toString()
        params["limit"] = limit.toString()
        ACTIONS.forEachIndexed { i, action -> params["action[$i]"] = action }
        params["owner"] = mUserId

        return API_Methods.get(arrayOf("activities"), API_Methods.getMainHeader(mToken), params, callback)
    }

    fun markActivityRead(id: String, callback: Callback): Call =
        API_Methods.post("activities/$id/read", API_Methods.getMainHeader(mToken), emptyMap(), callback)

    /** Also the ones that aren't loaded yet. */
    fun markAllActivitiesRead(callback: Callback): Call =
        API_Methods.post("activities/read", API_Methods.getMainHeader(mToken), emptyMap(), callback)

    private companion object {
        val ACTIONS = listOf(
            "commented photo", "commented status", "commented video",
            "liked status", "liked photo", "liked video",
            "also commented status", "also commented photo", "also commented video",
            "mentioned", "follower", "friend joined",
            "friend posted status", "friend posted photo", "friend posted video",
            "liked comment",
        )
    }
}
