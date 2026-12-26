package com.linute.linute.MainContent.Global.Articles

import org.json.JSONException
import org.json.JSONObject

/**
 * Created by mikhail on 11/29/16.
 */
class ArticleMediaElement @Throws(JSONException::class) internal constructor(json: JSONObject) : ArticleElement(json) {

    @JvmField
    val height: Int = json.getJSONObject("size").getInt("height")

    @JvmField
    val width: Int = json.getJSONObject("size").getInt("width")

    @JvmField
    val preload: String = json.getString("preloader")

    @JvmField
    val attribution: String = json.getString("attribution")
}
