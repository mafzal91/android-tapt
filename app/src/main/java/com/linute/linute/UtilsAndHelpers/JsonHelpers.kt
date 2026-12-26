package com.linute.linute.UtilsAndHelpers

import org.json.JSONException
import org.json.JSONObject

/**
 * Created by QiFeng on 9/17/16.
 */
object JsonHelpers {

    @JvmStatic
    fun getBoolean(o: JSONObject, key: String): Boolean =
        try {
            o.getBoolean(key)
        } catch (e: JSONException) {
            false
        }
}
