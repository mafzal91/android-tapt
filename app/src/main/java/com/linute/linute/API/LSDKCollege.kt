package com.linute.linute.API

import android.content.Context
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.Call
import okhttp3.Callback

/**
 * Created by QiFeng on 1/12/16.
 */
class LSDKCollege(context: Context) {

    private val mToken: String =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", "")!!

    fun getColleges(params: Map<String, Any?>, callback: Callback): Call =
        API_Methods.get(arrayOf("colleges"), API_Methods.getMainHeader(mToken), params, callback)
}
