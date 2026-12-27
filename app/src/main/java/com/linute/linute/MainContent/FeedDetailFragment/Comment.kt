package com.linute.linute.MainContent.FeedDetailFragment

import android.os.Parcel
import android.os.Parcelable
import com.linute.linute.UtilsAndHelpers.Utils
import org.json.JSONException
import org.json.JSONObject
import java.text.ParseException

/**
 * A comment under a post or a poll. The user id is null when the server names no owner, or only a
 * part of one.
 *
 * Created by Arman on 1/13/16.
 */
class Comment : Parcelable {

    val commentUserId: String?
    val commentUserProfileImage: String
    val commentUserName: String
    val commentPostText: String
    val commentPostId: String
    private val dateLong: Long

    @set:JvmName("setIsAnon")
    var isAnon: Boolean

    var isLiked: Boolean
        private set

    var anonImage: String

    var numberOfLikes: Int
        private set

    val imageUrl: String?

    /** [COMMENT_TEXT] or [COMMENT_IMAGE]. */
    val type: Int

    @JvmField
    var hasPrivacyChanged: Boolean

    /** Null after a parcel, which does not carry them. */
    val mentionedPeople: ArrayList<MentionedPersonLight>?

    /** An empty one. Nobody calls this. */
    constructor() {
        commentUserId = ""
        commentUserProfileImage = ""
        commentUserName = ""
        commentPostText = ""
        commentPostId = ""
        dateLong = 0
        isAnon = false
        isLiked = false
        anonImage = ""
        numberOfLikes = 0
        imageUrl = null
        type = COMMENT_TEXT.toInt()
        hasPrivacyChanged = false
        mentionedPeople = ArrayList()
    }

    @Throws(JSONException::class)
    constructor(json: JSONObject) {
        val mentions = json.getJSONArray("userMentions")
        mentionedPeople = ArrayList()
        for (i in 0 until mentions.length()) {
            val person = mentions.getJSONObject(i)
            mentionedPeople.add(MentionedPersonLight(person.getString("fullName"), person.getString("id")))
        }

        commentPostText = json.getString("text")
        commentPostId = json.getString("id")
        isAnon = json.getInt("privacy") == 1
        anonImage = json.getString("anonymousImage")
        hasPrivacyChanged = json.has("isPrivacyChanged") && json.getBoolean("isPrivacyChanged")

        // Both or none
        val likes = orNull { json.getInt("numberOfLikes") to json.getBoolean("isLiked") }
        numberOfLikes = likes?.first ?: 0
        isLiked = likes?.second ?: false

        dateLong = readDate(json)
        val images = json.getJSONArray("images")
        imageUrl = if (images.length() == 0) null else orNull { images.getString(0) }
        type = (if (imageUrl == null) COMMENT_TEXT else COMMENT_IMAGE).toInt()

        // All three or none
        val owner = orNull {
            json.getJSONObject("owner").let {
                Triple(it.getString("id"), it.getString("fullName"), it.getString("profileImage"))
            }
        }
        commentUserId = owner?.first
        commentUserName = owner?.second.orEmpty()
        commentUserProfileImage = owner?.third.orEmpty()
    }

    // Reads in the order of writeToParcel
    private constructor(parcel: Parcel) {
        commentUserId = parcel.readString()
        commentUserProfileImage = parcel.readString().orEmpty()
        commentUserName = parcel.readString().orEmpty()
        commentPostText = parcel.readString().orEmpty()
        commentPostId = parcel.readString().orEmpty()
        dateLong = parcel.readLong()
        isAnon = parcel.readByte() != 0.toByte()
        isLiked = parcel.readByte() != 0.toByte()
        anonImage = parcel.readString().orEmpty()
        numberOfLikes = parcel.readInt()
        imageUrl = parcel.readString()
        type = parcel.readInt()
        hasPrivacyChanged = parcel.readByte() != 0.toByte()
        mentionedPeople = null
    }

    /** How long ago, or nothing when the server's date could not be read. */
    val dateString: String
        get() = if (dateLong == 0L) "" else Utils.getTimeAgoString(dateLong)

    /** Returns whether it is liked now. */
    fun toggleLiked(): Boolean {
        isLiked = !isLiked
        return isLiked
    }

    fun decrementLikes(): Int = --numberOfLikes

    fun incrementLikes(): Int = ++numberOfLikes

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(commentUserId)
        dest.writeString(commentUserProfileImage)
        dest.writeString(commentUserName)
        dest.writeString(commentPostText)
        dest.writeString(commentPostId)
        dest.writeLong(dateLong)
        dest.writeByte(if (isAnon) 1 else 0)
        dest.writeByte(if (isLiked) 1 else 0)
        dest.writeString(anonImage)
        dest.writeInt(numberOfLikes)
        dest.writeString(imageUrl)
        dest.writeInt(type)
        dest.writeByte(if (hasPrivacyChanged) 1 else 0)
    }

    /** Somebody named in a comment. The text of the comment holds [formattedFullName]. */
    class MentionedPersonLight(val fullName: String, val id: String) {
        val formattedFullName: String = "@" + fullName.replace(Regex("[^a-zA-Z]"), "")
    }

    companion object {
        const val COMMENT_TEXT: Short = 0
        const val COMMENT_IMAGE: Short = 1

        private fun <T> orNull(read: () -> T): T? = try {
            read()
        } catch (e: JSONException) {
            null
        }

        private fun readDate(json: JSONObject): Long = try {
            Utils.getDateFormat().parse(json.getString("date"))!!.time
        } catch (e: ParseException) {
            0
        } catch (e: JSONException) {
            0
        }

        @JvmField
        val CREATOR: Parcelable.Creator<Comment> = object : Parcelable.Creator<Comment> {
            override fun createFromParcel(parcel: Parcel): Comment = Comment(parcel)

            override fun newArray(size: Int): Array<Comment?> = arrayOfNulls(size)
        }
    }
}
