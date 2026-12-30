package com.linute.linute.MainContent.Uploading

import android.os.Parcel
import android.os.Parcelable
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** A new post that waits for its upload. */
class PendingUploadPost(
    val id: String?,
    val collegeId: String?,
    val privacy: Int,
    @get:JvmName("getIsAnonymousCommentsDisabled") val isAnonymousCommentsDisabled: Int,
    val title: String?,
    val type: Int,
    val imagePath: String?,
    val videoPath: String?,
    val stickers: ArrayList<String>?,
    val filters: ArrayList<String>?,
    val owner: String?,
    val userToken: String?,
    val trendId: String?,
) : Parcelable {

    // The app doesn't say where a post was made
    val latitude = 0
    val longitude = 0

    var people: ArrayList<String>? = null
        private set
    var trends: ArrayList<String>? = null
        private set

    fun setShareParams(people: ArrayList<String>?, trends: ArrayList<String>?) {
        this.people = people
        this.trends = trends
    }

    /**
     * Saved to a file while the upload waits, because WorkManager's own storage holds at most 10KB
     * and neither the text nor the list of people it's shared with has a limit.
     */
    @Throws(JSONException::class)
    fun toJson(): String = JSONObject()
        .put("id", id)
        .put("collegeId", collegeId)
        .put("privacy", privacy)
        .put("isAnonymousCommentsDisabled", isAnonymousCommentsDisabled)
        .put("title", title)
        .put("type", type)
        .put("imagePath", imagePath)
        .put("videoPath", videoPath)
        .put("owner", owner)
        .put("userToken", userToken)
        .put("trendId", trendId)
        .put("stickers", JSONArray(stickers.orEmpty()))
        .put("filters", JSONArray(filters.orEmpty()))
        .put("people", JSONArray(people.orEmpty()))
        .put("trends", JSONArray(trends.orEmpty()))
        .toString()

    override fun describeContents() = 0

    // CREATOR reads in the same order
    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(id)
        dest.writeString(collegeId)
        dest.writeInt(privacy)
        dest.writeInt(isAnonymousCommentsDisabled)
        dest.writeString(title)
        dest.writeInt(latitude)
        dest.writeInt(longitude)
        dest.writeInt(type)
        dest.writeString(imagePath)
        dest.writeString(videoPath)
        dest.writeString(owner)
        dest.writeString(userToken)
        dest.writeStringList(people)
        dest.writeStringList(trends)
        dest.writeStringList(stickers)
        dest.writeStringList(filters)
        dest.writeString(trendId)
    }

    companion object {

        const val PENDING_POST_KEY = "pending_post_key"

        @JvmStatic
        @Throws(JSONException::class)
        fun fromJson(json: String): PendingUploadPost {
            val data = JSONObject(json)
            val post = PendingUploadPost(
                id = data.text("id"),
                collegeId = data.text("collegeId"),
                privacy = data.optInt("privacy", 0),
                isAnonymousCommentsDisabled = data.optInt("isAnonymousCommentsDisabled", 0),
                title = data.text("title"),
                type = data.optInt("type", 0),
                imagePath = data.text("imagePath"),
                videoPath = data.text("videoPath"),
                stickers = data.texts("stickers"),
                filters = data.texts("filters"),
                owner = data.text("owner"),
                userToken = data.text("userToken"),
                trendId = data.text("trendId"),
            )
            post.setShareParams(data.texts("people"), data.texts("trends"))
            return post
        }

        // Android's own signature says that the fallback can't be null, but it can
        private fun JSONObject.text(name: String): String? = if (has(name)) optString(name) else null

        private fun JSONObject.texts(name: String): ArrayList<String> {
            val array = optJSONArray(name) ?: JSONArray()
            return (0 until array.length()).mapTo(ArrayList()) { array.getString(it) }
        }

        // Never null: a missing list comes back empty
        private fun Parcel.texts(): ArrayList<String> = ArrayList<String>().also { readStringList(it) }

        @JvmField
        val CREATOR = object : Parcelable.Creator<PendingUploadPost> {

            override fun createFromParcel(parcel: Parcel): PendingUploadPost {
                val id = parcel.readString()
                val collegeId = parcel.readString()
                val privacy = parcel.readInt()
                val isAnonymousCommentsDisabled = parcel.readInt()
                val title = parcel.readString()
                parcel.readInt() // latitude
                parcel.readInt() // longitude
                val type = parcel.readInt()
                val imagePath = parcel.readString()
                val videoPath = parcel.readString()
                val owner = parcel.readString()
                val userToken = parcel.readString()
                val people = parcel.texts()
                val trends = parcel.texts()
                val stickers = parcel.texts()
                val filters = parcel.texts()
                val trendId = parcel.readString()

                val post = PendingUploadPost(
                    id, collegeId, privacy, isAnonymousCommentsDisabled, title, type, imagePath, videoPath,
                    stickers, filters, owner, userToken, trendId,
                )
                post.setShareParams(people, trends)
                return post
            }

            override fun newArray(size: Int): Array<PendingUploadPost?> = arrayOfNulls(size)
        }
    }
}
