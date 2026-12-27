package com.linute.linute.API

import android.content.Context
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.Call
import okhttp3.Callback

/**
 * Created by Arman on 1/8/16.
 */
class LSDKPeople(context: Context) {

    private val mToken: String =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", "")!!

    fun postFollow(param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.post("friends", API_Methods.getMainHeader(mToken), param, callback)

    fun putUnfollow(param: Map<String, Any?>, friendshipID: String?, callback: Callback): Call =
        API_Methods.put("friends/$friendshipID", API_Methods.getMainHeader(mToken), param, callback)

    fun getPeople(param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.get(arrayOf("people"), API_Methods.getMainHeader(mToken), param, callback)
}
