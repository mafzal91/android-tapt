package com.linute.linute.MainContent.Chat

import android.os.Parcel
import android.os.Parcelable
import com.linute.linute.UtilsAndHelpers.Utils

/**
 * A person in a chat. The picture is missing for the support chat, and the college in most lists.
 *
 * Created by Arman on 1/19/16.
 */
open class User @JvmOverloads constructor(
    @JvmField val userId: String,
    firstName: String,
    lastName: String,
    @JvmField var userImage: String?,
    @JvmField val collegeName: String? = null,
) : Parcelable {

    @JvmField
    val firstName: String = Utils.stripUnsupportedCharacters(firstName)

    @JvmField
    val lastName: String = Utils.stripUnsupportedCharacters(lastName)

    val fullName: String
        get() = "$firstName $lastName"

    override fun describeContents(): Int = 0

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(userId)
        parcel.writeString(firstName)
        parcel.writeString(lastName)
        parcel.writeString(userImage)
        parcel.writeString(collegeName)
    }

    override fun toString(): String = "$userId $fullName"

    /**
     * Java callers that compare two users get this one, by id. It is not the usual equals(Any?):
     * lists, and == in Kotlin, still compare the objects.
     */
    fun equals(o: User?): Boolean = o != null && userId == o.userId

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<User> = object : Parcelable.Creator<User> {
            override fun createFromParcel(parcel: Parcel): User = User(
                userId = parcel.readString().orEmpty(),
                firstName = parcel.readString().orEmpty(),
                lastName = parcel.readString().orEmpty(),
                userImage = parcel.readString(),
                collegeName = parcel.readString(),
            )

            override fun newArray(size: Int): Array<User?> = arrayOfNulls(size)
        }

        @JvmStatic
        fun findUser(users: List<User>?, searchUser: User): Int = findUser(users, searchUser.userId)

        /** The position of the user with this id, or -1. */
        @JvmStatic
        fun findUser(users: List<User>?, id: String?): Int = users?.indexOfFirst { it.userId == id } ?: -1
    }
}
