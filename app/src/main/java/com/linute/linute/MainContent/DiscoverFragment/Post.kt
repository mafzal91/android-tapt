package com.linute.linute.MainContent.DiscoverFragment

import android.content.Context
import android.os.Parcel
import android.os.Parcelable
import com.linute.linute.MainContent.FeedDetailFragment.Comment
import com.linute.linute.UtilsAndHelpers.JsonHelpers
import com.linute.linute.UtilsAndHelpers.Utils
import org.json.JSONException
import org.json.JSONObject
import java.text.ParseException
import java.util.LinkedList

/**
 * A status, picture or video, with its owner and its counts. The id makes it the same post.
 *
 * Created by Arman on 12/27/15.
 */
class Post : BaseFeedItem, Parcelable {

    /** The id of the owner, also when they are anonymous. */
    var userId: String? = null

    private var ownerName: String? = null
    private var ownerImage: String? = null

    var collegeName: String? = null
        private set

    /** The picture an anonymous owner has here. */
    var anonImage: String? = null

    var videoUrl: String? = ""
        private set

    /** The text of a status, or on a picture. */
    var title: String? = null

    var image: String? = ""

    var imageSize: PostSize? = null
        private set

    /** 1 is anonymous, 0 is public. */
    var privacy: Int = 0
        private set

    private var likes = 0

    /** In milliseconds since 1970, or 0 when it isn't known. */
    private var time = 0L

    var numOfComments: Int = 0

    /** Whether the person using the app likes it. */
    var isPostLiked: Boolean = false

    /** Whether they hid it from their feed. */
    var isPostHidden: Boolean = false

    /** Whether they turned off its notifications. */
    var isPostMuted: Boolean = false

    var isDeleted: Boolean = false
        private set

    var isCommentAnonDisabled: Boolean = false
        private set

    /** One of the POST_TYPE numbers, or one the server uses for something else, such as an article. */
    var type: Int = 0

    /** A tiny copy of the picture, to show while the real one loads. */
    @JvmField
    var imageBase64: String? = null

    var isPrivacyChanged: Boolean = false

    /** The latest comments, and whatever else the feed shows between them. */
    val comments: LinkedList<Any> = LinkedList()

    constructor() : super()

    constructor(imageurl: String?, postid: String?, userid: String?, userName: String?) : super(postid) {
        image = imageurl
        userId = userid
        ownerName = Utils.stripUnsupportedCharacters(userName)
        ownerImage = ""
        title = ""
        isCommentAnonDisabled = true
        anonImage = ""
        collegeName = ""
    }

    constructor(postId: String?) : super(postId) {
        isCommentAnonDisabled = true
    }

    @Throws(JSONException::class)
    constructor(json: JSONObject) : super(json.getString("id")) {
        type = json.getInt("type")

        if (json.getJSONArray("images").length() > 0) {
            image = Utils.getEventImageURL(json.getJSONArray("images").getString(0))
        }

        if (type == POST_TYPE_VIDEO && json.getJSONArray("videos").length() > 0) {
            videoUrl = Utils.getVideoURL(json.getJSONArray("videos").getString(0))
        }

        time = readTime(json.getString("date"))

        try {
            val owner = json.getJSONObject("owner")
            userId = owner.getString("id")
            ownerName = Utils.stripUnsupportedCharacters(owner.getString("fullName"))
            ownerImage = Utils.getImageUrlOfUser(owner.getString("profileImage"))
        } catch (e: JSONException) {
            userId = json.getString("owner")
            ownerName = ""
            ownerImage = ""
        }

        collegeName = readCollege(json)

        title = json.getString("title")
        privacy = json.getInt("privacy")
        isCommentAnonDisabled = json.getBoolean("isAnonymousCommentsDisabled")
        anonImage = readAnonImage(json)

        readCounts(json)
        imageSize = readImageSize(json)

        isPostHidden = JsonHelpers.getBoolean(json, "isHidden")
        isPostMuted = JsonHelpers.getBoolean(json, "isMuted")
        isDeleted = JsonHelpers.getBoolean(json, "isDeleted")
        isPrivacyChanged = JsonHelpers.getBoolean(json, "isPrivacyChanged")

        if (json.has("preloaders") && json.getJSONArray("preloaders").length() > 0) {
            imageBase64 = json.getJSONArray("preloaders").getString(0)
        }

        // Only the feeds send the latest comments. Updates (activities) and the live
        // "new post" event don't, and requiring them dropped those posts.
        val latest = json.optJSONArray("comments") ?: return
        for (i in 0 until latest.length()) {
            try {
                comments.add(Comment(latest.getJSONObject(i)))
            } catch (e: JSONException) {
                e.printStackTrace()
            }
        }
    }

    // Reads in the order of writeToParcel.
    private constructor(parcel: Parcel) : super(parcel) {
        userId = parcel.readString()
        ownerName = parcel.readString()
        ownerImage = parcel.readString()
        title = parcel.readString()
        image = parcel.readString()
        privacy = parcel.readInt()
        likes = parcel.readInt()
        time = parcel.readLong()
        numOfComments = parcel.readInt()
        anonImage = parcel.readString()
        isPostLiked = parcel.readByte() != 0.toByte()
        videoUrl = parcel.readString()
        collegeName = parcel.readString()
        @Suppress("DEPRECATION") // the typed read needs Android 13
        imageSize = parcel.readParcelable(PostSize::class.java.classLoader)
        isDeleted = parcel.readByte() != 0.toByte()
        isPrivacyChanged = parcel.readByte() != 0.toByte()
        imageBase64 = parcel.readString()
        type = parcel.readInt()
    }

    /**
     * Reads a newer answer into this post. It keeps the picture and video when the answer has none,
     * and a college it already has. It never touches the comments, the preloader or [isPrivacyChanged].
     */
    @Throws(JSONException::class)
    fun updateInfo(json: JSONObject) {
        id = json.getString("id")
        type = json.getInt("type")

        if (json.getJSONArray("images").length() > 0) {
            image = Utils.getEventImageURL(json.getJSONArray("images").getString(0))
        }

        if (type == POST_TYPE_VIDEO && json.getJSONArray("videos").length() > 0) {
            videoUrl = Utils.getVideoURL(json.getJSONArray("videos").getString(0))
        }

        time = readTime(json.getString("date"))

        if (collegeName.isNullOrEmpty()) collegeName = readCollege(json)

        try {
            val owner = json.getJSONObject("owner")
            userId = owner.getString("id")
            ownerName = owner.getString("fullName")
            ownerImage = Utils.getImageUrlOfUser(owner.getString("profileImage"))
        } catch (e: JSONException) {
            userId = json.getString("owner")
            ownerName = ""
            ownerImage = ""
        }

        title = json.getString("title")
        privacy = json.getInt("privacy")
        isCommentAnonDisabled = json.getBoolean("isAnonymousCommentsDisabled")
        anonImage = readAnonImage(json)

        readCounts(json)

        isPostHidden = JsonHelpers.getBoolean(json, "isHidden")
        isPostMuted = JsonHelpers.getBoolean(json, "isMuted")
        isDeleted = JsonHelpers.getBoolean(json, "isDeleted")

        imageSize = readImageSize(json)
    }

    /** All three, or none of them. */
    private fun readCounts(json: JSONObject) {
        try {
            likes = json.getInt("numberOfLikes")
            numOfComments = json.getInt("numberOfComments")
            isPostLiked = json.getBoolean("isLiked")
        } catch (e: JSONException) {
            likes = 0
            numOfComments = 0
            isPostLiked = false
        }
    }

    /** The number as text. [setNumLike] takes a number, so the two are not one property. */
    val numLike: String
        get() = likes.toString()

    fun setNumLike(numLike: Int) {
        likes = numLike
    }

    fun incrementLikes() {
        likes++
    }

    fun decrementLikes() {
        likes--
    }

    val userName: String?
        get() = if (privacy == 1) "Anonymous" else ownerName

    /** What the screens show. Setting it never changes the picture of an anonymous owner. */
    var userImage: String?
        get() = if (privacy == 1) anonImage else ownerImage
        set(image) {
            ownerImage = image
        }

    fun setProfileImage(profileImage: String?) {
        ownerImage = profileImage
    }

    fun setPostPrivacy(privacy: Int) {
        this.privacy = privacy
    }

    /** How long ago it was, such as "3d", or empty when that isn't known. */
    val postTime: String
        get() = Utils.getTimeAgoString(time)

    val isImagePost: Boolean
        get() = !image.isNullOrEmpty()

    val isVideoPost: Boolean
        get() = !videoUrl.isNullOrEmpty()

    // As before, this crashes without a picture address, and a missing title is the text "null"
    override fun toString(): String = if (image!!.isEmpty()) title.toString() else "Content: Image - $title"

    // As before, a post without an id crashes in both
    override fun hashCode(): Int = id!!.hashCode()

    override fun equals(other: Any?): Boolean = other is Post && other.id!! == id

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        super.writeToParcel(dest, flags)
        dest.writeString(userId)
        dest.writeString(ownerName)
        dest.writeString(ownerImage)
        dest.writeString(title)
        dest.writeString(image)
        dest.writeInt(privacy)
        dest.writeInt(likes)
        dest.writeLong(time)
        dest.writeInt(numOfComments)
        dest.writeString(anonImage)
        dest.writeByte(if (isPostLiked) 1 else 0)
        dest.writeString(videoUrl)
        dest.writeString(collegeName)
        dest.writeParcelable(imageSize, 0)
        dest.writeByte(if (isDeleted) 1 else 0)
        dest.writeByte(if (isPrivacyChanged) 1 else 0)
        dest.writeString(imageBase64)
        dest.writeInt(type)
    }

    /** Saves a picture or video of this post, and tells the [listener] where it is. */
    override fun getShareUri(context: Context, listener: OnUriReadyListener?) {
        requireNotNull(listener) { "listener can not be null" }

        when (type) {
            POST_TYPE_IMAGE, POST_TYPE_STATUS -> PostShare.shareImagePost(this, context, listener)
            POST_TYPE_VIDEO -> PostShare.shareVideoPost(this, context, listener)
        }
    }

    companion object {
        const val POST_TYPE_STATUS = 0
        const val POST_TYPE_IMAGE = 1
        const val POST_TYPE_VIDEO = 2

        @JvmField
        val CREATOR: Parcelable.Creator<Post> = object : Parcelable.Creator<Post> {
            override fun createFromParcel(parcel: Parcel): Post = Post(parcel)

            override fun newArray(size: Int): Array<Post?> = arrayOfNulls(size)
        }

        private fun readTime(date: String): Long = try {
            Utils.getDateFormat().parse(date)?.time ?: 0
        } catch (e: ParseException) {
            e.printStackTrace()
            0
        }

        private fun readCollege(json: JSONObject): String = try {
            json.getJSONObject("college").getString("name")
        } catch (e: JSONException) {
            ""
        }

        private fun readAnonImage(json: JSONObject): String {
            val image = json.getString("anonymousImage")
            return if (image.isEmpty()) "" else Utils.getAnonImageUrl(image)
        }

        private fun readImageSize(json: JSONObject): PostSize? = try {
            val size = json.getJSONObject("imageSizes")
            PostSize(size.getInt("width"), size.getInt("height"))
        } catch (e: JSONException) {
            null
        }
    }
}
