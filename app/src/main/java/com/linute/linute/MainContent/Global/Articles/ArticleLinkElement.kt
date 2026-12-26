package com.linute.linute.MainContent.Global.Articles

import org.json.JSONException
import org.json.JSONObject

/**
 * Created by mikhail on 12/1/16.
 */
class ArticleLinkElement @Throws(JSONException::class) constructor(json: JSONObject) : ArticleElement(json) {

    @JvmField
    val link: String = json.getString("attribution")
}
