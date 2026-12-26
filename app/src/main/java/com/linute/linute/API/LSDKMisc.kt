package com.linute.linute.API

import android.content.Context
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.Call
import okhttp3.Callback

/**
 * Created by mikhail on 11/18/16.
 */
class LSDKMisc(context: Context) {

    private val mToken: String =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", "")!!

    fun getStickers(callback: Callback): Call =
        API_Methods.get(arrayOf("memes"), API_Methods.getMainHeader(mToken), emptyMap(), callback)

    fun getFilters(callback: Callback): Call =
        API_Methods.get(arrayOf("filters"), API_Methods.getMainHeader(mToken), emptyMap(), callback)
}
