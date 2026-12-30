package com.linute.linute.UtilsAndHelpers

import android.content.Context
import org.json.JSONException
import org.json.JSONObject

/**
 * A person with everything a profile shows. Every text can be missing: the server leaves out what
 * the reader may not see, and an empty user has almost nothing.
 *
 * An answer is read by the constructor or by [updateUserInformation]. The two differ in the
 * Facebook name, in how they read a friend, and in what they leave out. LinuteUserTest has the list.
 *
 * Created by QiFeng on 11/17/15.
 */
class LinuteUser {

    var userID: String? = null
    var userName: String? = null
    var registrationType: String? = null
    var firstName: String? = null
    var lastName: String? = null
    var email: String? = null
    var phone: String? = null
    var socialFacebook: String? = null
    var status: String? = null
    var sex: Int = 0

    @get:JvmName("getIsDeleted")
    @set:JvmName("setIsDeleted")
    var isDeleted: String? = null

    @get:JvmName("getIsBanned")
    @set:JvmName("setIsBanned")
    var isBanned: String? = null

    var profileImage: String? = null
    var registrationDate: String? = null
    var dob: String? = null
    var collegeName: String? = null
    var collegeId: String? = null
    var campus: String? = null
        private set
    var posts: Int = 0
    var followers: Int = 0
    var following: Int = 0

    /** The id of the friend, or empty. */
    var friend: String? = ""

    /** The id of the friendship, or empty. */
    var friendship: String? = ""

    var isSubscribed: Boolean = false
    var isBlocked: Boolean = false
    private var allowsAnonChat: Boolean = false
    var points: String? = null
    var userToken: String? = null
    var isInformationLoaded: Boolean = false

    @get:JvmName("getIsCompany")
    var isCompany: Boolean = false
        private set

    /** An admin or a moderator. The server only says so to the person themselves, at sign-in. */
    var isStaff: Boolean = false
        private set

    constructor() {
        firstName = ""
    }

    constructor(userInfo: JSONObject) {
        userID = getStringFromJson("id", userInfo)
        userName = getStringFromJson("userName", userInfo)
        registrationType = getStringFromJson("registrationType", userInfo)
        firstName = getStringFromJson("firstName", userInfo)
        lastName = getStringFromJson("lastName", userInfo)
        email = getStringFromJson("email", userInfo)
        phone = getStringFromJson("phone", userInfo)
        socialFacebook = getStringFromJson("socialFacebook", userInfo)
        status = getStringFromJson("status", userInfo)
        sex = getIntFromJson("sex", userInfo)
        isDeleted = getStringFromJson("isDeleted", userInfo)
        isBanned = getStringFromJson("isBanned", userInfo)
        profileImage = getStringFromJson("profileImage", userInfo)
        registrationDate = getStringFromJson("registrationDate", userInfo)
        dob = getStringFromJson("dob", userInfo)
        posts = getIntFromJson("numberOfEvents", userInfo)
        followers = getIntFromJson("numberOfFollowers", userInfo)
        following = getIntFromJson("numberOfFollowing", userInfo)
        isSubscribed = JsonHelpers.getBoolean(userInfo, "isSubscribed")
        readCollege(userInfo)
        isStaff = JsonHelpers.getBoolean(userInfo, "isAdmin") || JsonHelpers.getBoolean(userInfo, "isModerator")
        isInformationLoaded = true
        points = getStringFromJson("points", userInfo)
        userToken = getStringFromJson("token", userInfo)

        try {
            if (userInfo.getString("friend") != "" || userInfo.getJSONObject("friend").getString("status") != "removed") {
                friend = userInfo.getJSONObject("friend").getString("user")
                friendship = userInfo.getJSONObject("friend").getString("id")
            }
        } catch (e: JSONException) {
            e.printStackTrace()
        }

        campus = getStringFromJson("campus", userInfo)
        isCompany = JsonHelpers.getBoolean(userInfo, "isCompany")
    }

    fun updateUserInformation(userInfo: JSONObject) {
        userID = getStringFromJson("id", userInfo)
        userName = getStringFromJson("userName", userInfo)
        registrationType = getStringFromJson("registrationType", userInfo)
        firstName = getStringFromJson("firstName", userInfo)
        lastName = getStringFromJson("lastName", userInfo)
        email = getStringFromJson("email", userInfo)
        phone = getStringFromJson("phone", userInfo)
        socialFacebook = getStringFromJson("socialFaceBook", userInfo)
        status = getStringFromJson("status", userInfo)
        sex = getIntFromJson("sex", userInfo)
        isDeleted = getStringFromJson("isDeleted", userInfo)
        isBanned = getStringFromJson("isBanned", userInfo)
        profileImage = getStringFromJson("profileImage", userInfo)
        registrationDate = getStringFromJson("registrationDate", userInfo)
        dob = getStringFromJson("dob", userInfo)
        posts = getIntFromJson("numberOfEvents", userInfo)
        followers = getIntFromJson("numberOfFollowers", userInfo)
        following = getIntFromJson("numberOfFollowing", userInfo)
        isBlocked = JsonHelpers.getBoolean(userInfo, "isBlocked")
        // Servers without anonymous chat don't send it
        allowsAnonChat = userInfo.optBoolean("allowsAnonChat")
        isInformationLoaded = true
        points = getStringFromJson("points", userInfo)
        userToken = getStringFromJson("token", userInfo)
        isSubscribed = JsonHelpers.getBoolean(userInfo, "isSubscribed")

        friend = ""
        friendship = ""
        try {
            if (!userInfo.isNull("friend") && userInfo.getJSONObject("friend").getString("status") != "removed") {
                friend = userInfo.getJSONObject("friend").getString("user")
                friendship = userInfo.getJSONObject("friend").getString("id")
            }
        } catch (e: JSONException) {
            e.printStackTrace()
        }

        readCollege(userInfo)
        campus = getStringFromJson("campus", userInfo)
        isCompany = JsonHelpers.getBoolean(userInfo, "isCompany")
    }

    // Without a college in the answer the old one stays
    private fun readCollege(userInfo: JSONObject) {
        val college = getJsonObjectFromJson("college", userInfo) ?: return
        collegeName = getStringFromJson("name", college)
        collegeId = getStringFromJson("id", college)
    }

    fun allowsAnonChat(): Boolean = allowsAnonChat

    class CollegeNameAndID(val collegeName: String, val collegeId: String)

    companion object {
        /** The signed-in user, as far as it is saved on the phone. */
        @JvmStatic
        fun getDefaultUser(context: Context): LinuteUser {
            val saved = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            return LinuteUser().apply {
                profileImage = saved.getString("profileImage", "")
                firstName = saved.getString("firstName", "")
                lastName = saved.getString("lastName", "")
                status = saved.getString("status", "")
                posts = saved.getInt("posts", 0)
                followers = saved.getInt("followers", 0)
                following = saved.getInt("following", 0)
                collegeName = saved.getString("collegeName", "")
                collegeId = saved.getString("collegeId", "")
                userID = saved.getString("userID", "")
                userToken = saved.getString("userToken", "")
                points = saved.getString("points", "0")
                isInformationLoaded = true
            }
        }

        /** Null when the answer has no college, or only a part of one. */
        @JvmStatic
        fun getCollegeFromJson(userInfo: JSONObject): CollegeNameAndID? {
            val college = getJsonObjectFromJson("college", userInfo) ?: return null
            val name = getStringFromJson("name", college) ?: return null
            val id = getStringFromJson("id", college) ?: return null
            return CollegeNameAndID(name, id)
        }

        private fun getJsonObjectFromJson(key: String, json: JSONObject): JSONObject? = try {
            json.getJSONObject(key)
        } catch (e: JSONException) {
            e.printStackTrace()
            null
        }

        private fun getStringFromJson(key: String, json: JSONObject): String? = try {
            json.getString(key)
        } catch (e: JSONException) {
            null
        }

        private fun getIntFromJson(key: String, json: JSONObject): Int = try {
            json.getInt(key)
        } catch (e: JSONException) {
            0
        }
    }
}
