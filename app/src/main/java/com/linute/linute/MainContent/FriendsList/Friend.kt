package com.linute.linute.MainContent.FriendsList

import org.json.JSONException
import org.json.JSONObject

/**
 * Two people, where one follows the other. In the list of people someone follows, the owner is the
 * one being followed; in the list of followers, the user is the follower.
 *
 * Any value the server leaves out is null.
 *
 * Created by QiFeng on 2/6/16.
 */
class Friend(json: JSONObject) {

    val userProfile: String?
    val userName: String?
    val userId: String?

    val ownerProfile: String?
    val ownerName: String?
    val ownerId: String?

    init {
        val user = getJsonObject(json, "user")
        val owner = getJsonObject(json, "owner")

        userProfile = user?.let { getString(it, "profileImage") }
        userName = user?.let { getString(it, "fullName") }
        userId = user?.let { getString(it, "id") }

        ownerProfile = owner?.let { getString(it, "profileImage") }
        ownerName = owner?.let { getString(it, "fullName") }
        ownerId = owner?.let { getString(it, "id") }
    }

    companion object {
        @JvmStatic
        fun getJsonObject(json: JSONObject, key: String): JSONObject? =
            try {
                json.getJSONObject(key)
            } catch (e: JSONException) {
                e.printStackTrace()
                null
            }

        @JvmStatic
        fun getString(json: JSONObject, key: String): String? =
            try {
                json.getString(key)
            } catch (e: JSONException) {
                e.printStackTrace()
                null
            }
    }
}
