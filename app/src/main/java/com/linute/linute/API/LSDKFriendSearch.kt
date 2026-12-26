package com.linute.linute.API

import android.content.Context
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.Call
import okhttp3.Callback

/**
 * Created by QiFeng on 1/16/16.
 */
class LSDKFriendSearch(context: Context) {

    private val mToken: String =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", "")!!

    fun searchFriendByName(name: String?, callback: Callback): Call =
        searchFriendByName(mapOf("filters" to mapOf("fullName" to name)), callback)

    fun searchFriendByName(params: Map<String, Any?>, callback: Callback): Call =
        API_Methods.post("friends/search", API_Methods.getMainHeader(mToken), params, callback)

    fun searchFriendByFacebook(param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.post("friends/facebook", API_Methods.getMainHeader(mToken), param, callback)
}
