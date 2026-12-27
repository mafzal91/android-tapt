package com.linute.linute.API

import android.content.Context
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.Call
import okhttp3.Callback

/**
 * Created by QiFeng on 5/14/16.
 */
class LSDKGlobal(context: Context) {

    private val mToken: String =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", "")!!

    fun getTrending(callback: Callback): Call =
        API_Methods.get(arrayOf("trends"), API_Methods.getMainHeader(mToken), emptyMap(), callback)

    fun getPosts(param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.get(arrayOf("events", "trend"), API_Methods.getMainHeader(mToken), param, callback)

    fun getArticles(callback: Callback): Call =
        API_Methods.get(arrayOf("articles"), API_Methods.getMainHeader(mToken), emptyMap(), callback)

    fun getArticle(articleId: String?, callback: Callback): Call =
        API_Methods.get(arrayOf("articles", articleId), API_Methods.getMainHeader(mToken), emptyMap(), callback)
}
