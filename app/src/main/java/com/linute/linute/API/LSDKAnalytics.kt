package com.linute.linute.API

import android.content.Context
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.Call
import okhttp3.Callback

/**
 * Created by mikhail on 11/5/16.
 */
class LSDKAnalytics(context: Context) {

    private val mToken: String
    private val mUserId: String

    init {
        val preferences = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
        mToken = preferences.getString("userToken", "")!!
        mUserId = preferences.getString("userID", "")!!
    }

    fun postOpenedNotification(notificationId: String?, cb: Callback): Call =
        postNotification(notificationId, "opened", cb)

    fun postRecievedNotification(notificationId: String?, cb: Callback): Call =
        postNotification(notificationId, "delivered", cb)

    private fun postNotification(notificationId: String?, action: String, cb: Callback): Call {
        val params = mapOf("notification" to notificationId, "action" to action, "user" to mUserId)
        return API_Methods.post("analytics/notification-global", API_Methods.getMainHeader(mToken), params, cb)
    }
}
