package com.linute.linute.API

import android.content.Context
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import java.io.File
import java.io.IOException
import okhttp3.Call
import okhttp3.Callback
import org.json.JSONArray

/**
 * Created by Arman on 1/16/16.
 */
class LSDKChat(context: Context) {

    private val mToken: String =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", "")!!

    fun getRoom(id: String?, param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.get(arrayOf("rooms", id), API_Methods.getMainHeader(mToken), param, callback)

    fun getRooms(param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.get(arrayOf("rooms"), API_Methods.getMainHeader(mToken), param, callback)

    fun getUsers(param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.get(arrayOf("friends"), API_Methods.getMainHeader(mToken), param, callback)

    fun getUsersAndRooms(param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.post("rooms/search", API_Methods.getMainHeader(mToken), param, callback)

    fun getChat(param: Map<String, Any?>, callback: Callback): Call =
        API_Methods.get(arrayOf("messages"), API_Methods.getMainHeader(mToken), param, callback)

    fun getPastMessages(users: JSONArray, callback: Callback): Call =
        API_Methods.post("rooms", API_Methods.getMainHeader(mToken), mapOf("users" to users), callback)

    /** Only sends the name or the photo that isn't null. */
    fun setGroupNameAndPhoto(roomId: String?, name: String?, imagePath: String?, callback: Callback): Call {
        val params = HashMap<String, Any?>()
        if (name != null) params["name"] = name
        if (imagePath != null) {
            try {
                params["image"] = Utils.encodeFileBase64(File(imagePath))
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }
        return API_Methods.put("/rooms/$roomId", API_Methods.getMainHeader(mToken), params, callback)
    }
}
