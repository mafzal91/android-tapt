package com.linute.linute.MainContent.UpdateFragment

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.linute.linute.MainContent.DiscoverFragment.Post
import com.linute.linute.UtilsAndHelpers.Utils
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/**
 * A row in the list of updates: somebody liked your post, or follows you.
 *
 * The "user" is the person who did it. "Max liked your photo" -> Max.
 *
 * Created by QiFeng on 1/6/16.
 */
class Update @Throws(JSONException::class) constructor(json: JSONObject) {

    // Java code uses these names, so "AlSO" stays.
    enum class UpdateType {
        UNDEFINED,
        LIKED_STATUS,
        LIKED_PHOTO,
        LIKED_VIDEO,
        COMMENTED_STATUS,
        COMMENTED_PHOTO,
        COMMENTED_VIDEO,
        FOLLOWER,
        MENTIONED,
        FRIEND_JOINED,
        FRIEND_POSTED_STATUS,
        FRIEND_POSTED_PHOTO,
        FRIEND_POSTED_VIDEO,
        AlSO_COMMENTED_STATUS,
        ALSO_COMMENTED_IMAGE,
        ALSO_COMMENTED_VIDEO,
        LIKED_COMMENT,
    }

    /** Tells it from the others in a list. The server could send the same one twice. */
    internal val key = keys.getAndIncrement()

    val updateType: UpdateType = getUpdateTypeFromString(getStringFromJson(json, "action"))

    /** Whether the viewer has opened this update, or marked all as read. The server counts the others. */
    var isRead: Boolean by mutableStateOf(getBooleanFromJson(json, "isRead"))
        private set

    /** Whether the viewer has opened this update before. */
    var isViewed: Boolean = getBooleanFromJson(json, "isViewed")
        private set

    val actionTime: Long = Utils.getTimeFromString(getStringFromJson(json, "date"))
    val actionID: String = getStringFromJson(json, "id")
    val isAnon: Boolean = getIntFromJson(json, "privacy") == 1
    val anonImage: String = getStringFromJson(json, "anonymousImage")

    val userId: String
    val userFullName: String
    val userProfileImageName: String

    /** Only for an update about a friendship, otherwise null. */
    var friendshipID: String? = null
        private set
    var followedBack: Boolean by mutableStateOf(false)

    /** Only for an update about a post, otherwise null. */
    val post: Post?

    /** What the person did, for example " liked your status". */
    val description: String = Utils.stripUnsupportedCharacters(" " + getStringFromJson(json, "text"))

    init {
        // no user info, try getting owner info
        val user = getJsonObjectFromJson(json, "user") ?: json.getJSONObject("owner")
        userFullName = getStringFromJson(user, "fullName")
        userId = user.getString("id")
        userProfileImageName = getStringFromJson(user, "profileImage")

        if (hasFriendShipInformation()) setFriendshipIdAndFollowedBack(json)

        post = if (hasEventInformation()) Post(json.getJSONObject("event")) else null
    }

    private fun setFriendshipIdAndFollowedBack(json: JSONObject) {
        try {
            followedBack = json.getJSONObject("friend").getBoolean("followedBack")
            friendshipID = json.getString("id")
        } catch (e: JSONException) {
            followedBack = true // so buttons will be hidden and no crash will occur
            friendshipID = ""
        }
    }

    fun hasEventInformation(): Boolean =
        updateType != UpdateType.UNDEFINED && !hasFriendShipInformation()

    fun hasFriendShipInformation(): Boolean =
        updateType == UpdateType.FOLLOWER || updateType == UpdateType.FRIEND_JOINED

    fun markViewed() {
        isViewed = true
    }

    fun markRead() {
        isRead = true
    }

    /** The server marks the updates about a post as read when it is opened. */
    fun isReadWithPost(postId: String): Boolean = post?.id == postId

    // These crash for an update that is not about a post, as before. Ask hasEventInformation() first.

    val eventID: String
        get() = post!!.id

    val eventUserId: String?
        get() = post!!.userId

    val eventImageName: String?
        get() = post!!.image

    val isPicturePost: Boolean
        get() = post!!.isImagePost

    companion object {
        private val keys = AtomicInteger()

        private fun getUpdateTypeFromString(action: String): UpdateType = when (action) {
            "liked status" -> UpdateType.LIKED_STATUS
            "liked photo" -> UpdateType.LIKED_PHOTO
            "liked video" -> UpdateType.LIKED_VIDEO
            "commented status" -> UpdateType.COMMENTED_STATUS
            "commented photo" -> UpdateType.COMMENTED_PHOTO
            "commented video" -> UpdateType.COMMENTED_VIDEO
            "follower" -> UpdateType.FOLLOWER
            "mentioned" -> UpdateType.MENTIONED
            "friend joined" -> UpdateType.FRIEND_JOINED
            "friend posted status" -> UpdateType.FRIEND_POSTED_STATUS
            "friend posted photo" -> UpdateType.FRIEND_POSTED_PHOTO
            "friend posted video" -> UpdateType.FRIEND_POSTED_VIDEO
            "also commented status" -> UpdateType.AlSO_COMMENTED_STATUS
            "also commented photo" -> UpdateType.ALSO_COMMENTED_IMAGE
            "also commented video" -> UpdateType.ALSO_COMMENTED_VIDEO
            "liked comment" -> UpdateType.LIKED_COMMENT
            else -> UpdateType.UNDEFINED
        }

        @JvmStatic
        fun getStringFromJson(json: JSONObject, key: String): String = try {
            json.getString(key)
        } catch (e: JSONException) {
            e.printStackTrace()
            ""
        }

        @JvmStatic
        fun getJsonObjectFromJson(json: JSONObject, key: String): JSONObject? = try {
            json.getJSONObject(key)
        } catch (e: JSONException) {
            e.printStackTrace()
            null
        }

        @JvmStatic
        fun getBooleanFromJson(json: JSONObject, key: String): Boolean = try {
            json.getBoolean(key)
        } catch (e: JSONException) {
            e.printStackTrace()
            false
        }

        @JvmStatic
        fun getJsonArrayFromJson(json: JSONObject, key: String): JSONArray? = try {
            json.getJSONArray(key)
        } catch (e: JSONException) {
            null
        }

        @JvmStatic
        fun getIntFromJson(json: JSONObject, key: String): Int = try {
            json.getInt(key)
        } catch (e: JSONException) {
            e.printStackTrace()
            0
        }
    }
}
