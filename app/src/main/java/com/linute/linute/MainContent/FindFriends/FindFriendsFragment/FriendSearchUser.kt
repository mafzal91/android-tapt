package com.linute.linute.MainContent.FindFriends.FindFriendsFragment

import android.os.Parcel
import android.os.Parcelable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import org.json.JSONException
import org.json.JSONObject

/**
 * Created by QiFeng on 1/16/16.
 */
class FriendSearchUser private constructor(
    @JvmField val profileImage: String,
    @JvmField val userId: String,
    @JvmField val firstName: String,
    @JvmField val lastName: String,
    @JvmField val collegeName: String,
) : Parcelable {

    @JvmField
    val fullName: String = "$firstName $lastName"

    var isFollowing: Boolean by mutableStateOf(false)

    /** A user with the friendship inside, under "friend". */
    @Throws(JSONException::class)
    constructor(user: JSONObject) : this(user, user.optJSONObject("friend"))

    @Throws(JSONException::class)
    constructor(owner: JSONObject, friend: JSONObject?) : this(
        profileImage = getStringFromJson("profileImage", owner),
        userId = owner.getString("id"),
        firstName = getStringFromJson("firstName", owner),
        lastName = getStringFromJson("lastName", owner),
        collegeName = owner.optJSONObject("college")?.let { getStringFromJson("name", it) }.orEmpty(),
    ) {
        if (friend != null) {
            try {
                setFollowing(friend)
            } catch (e: JSONException) {
                isFollowing = false
            }
        }
    }

    @Throws(JSONException::class)
    fun setFollowing(friendship: JSONObject) {
        isFollowing = friendship.getString("user") == userId || getBooleanFromJson("followedBack", friendship)
    }

    fun nameContains(pre: String): Boolean =
        fullName.lowercase(Locale.getDefault()).contains(pre.lowercase(Locale.getDefault()))

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(profileImage)
        dest.writeString(userId)
        dest.writeString(firstName)
        dest.writeString(lastName)
        dest.writeString(collegeName)
        dest.writeByte(if (isFollowing) 1 else 0)
    }

    companion object {
        @JvmStatic
        fun getStringFromJson(key: String, json: JSONObject): String =
            try {
                json.getString(key)
            } catch (e: JSONException) {
                ""
            }

        @JvmStatic
        fun getBooleanFromJson(key: String, json: JSONObject): Boolean =
            try {
                json.getBoolean(key)
            } catch (e: JSONException) {
                e.printStackTrace()
                false
            }

        @JvmField
        val CREATOR: Parcelable.Creator<FriendSearchUser> = object : Parcelable.Creator<FriendSearchUser> {
            // The order must match writeToParcel.
            override fun createFromParcel(parcel: Parcel): FriendSearchUser = FriendSearchUser(
                profileImage = parcel.readString().orEmpty(),
                userId = parcel.readString().orEmpty(),
                firstName = parcel.readString().orEmpty(),
                lastName = parcel.readString().orEmpty(),
                collegeName = parcel.readString().orEmpty(),
            ).apply { isFollowing = parcel.readByte() != 0.toByte() }

            override fun newArray(size: Int): Array<FriendSearchUser?> = arrayOfNulls(size)
        }
    }
}
