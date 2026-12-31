package com.linute.linute.MainContent.Global.Articles

import android.net.Uri
import android.os.Parcel
import android.os.Parcelable
import com.linute.linute.MainContent.DiscoverFragment.Post
import com.linute.linute.MainContent.Global.GlobalChoiceItem
import com.linute.linute.UtilsAndHelpers.Utils
import org.json.JSONException
import org.json.JSONObject
import java.text.DateFormat
import java.text.ParseException

/**
 * A news article. Its likes and comments belong to a post.
 *
 * Created by mikhail on 10/25/16.
 */
class Article : GlobalChoiceItem {

    @JvmField
    val author: String

    /** The day, written for the reader, or empty when the server's date can't be read. */
    @JvmField
    val date: String

    @JvmField
    val source: String

    /** Whether a tap opens the source instead of the article, see sourceLink(). */
    @JvmField
    val showSource: Boolean

    @JvmField
    val elements: ArrayList<ArticleElement> = ArrayList()

    val post: Post

    // Nothing reads or sets it, see isPostLiked()
    @JvmField
    var mIsPostLiked: Boolean = false

    var numberOfViews: Int = 0
    var numberOfShares: Int = 0

    @Throws(JSONException::class)
    constructor(json: JSONObject) : super(
        json.getString("title"),
        json.getString("description"),
        coverImage(json),
        json.getString("id"),
        TYPE_ARTICLE,
    ) {
        val content = json.getJSONArray("content")
        for (i in 0 until content.length()) {
            elements.add(ArticleElement.parseJSON(content.getJSONObject(i)))
        }

        val event = json.getJSONObject("event")
        post = Post()
        post.id = event.getString("id")
        post.setNumLike(event.getInt("numberOfLikes"))
        post.numOfComments = event.getInt("numberOfComments")
        post.isPostLiked = event.getBoolean("isLiked")

        numberOfViews = event.getInt("numberOfImpressions")
        numberOfShares = event.getInt("numberOfShares")

        author = json.getString("author")
        date = readDate(json.getString("date"))
        source = json.optString("source")
        // An older server doesn't send it
        showSource = json.optBoolean("showSource")
    }

    // Reads in the order of writeToParcel.
    constructor(parcel: Parcel) : super(parcel) {
        @Suppress("DEPRECATION") // the typed reads need Android 13
        post = parcel.readParcelable<Post>(Post::class.java.classLoader)!!
        @Suppress("DEPRECATION")
        parcel.readList(elements, ArticleElement::class.java.classLoader)
        author = parcel.readString().orEmpty()
        date = parcel.readString().orEmpty()
        source = parcel.readString().orEmpty()
        numberOfViews = parcel.readInt()
        numberOfShares = parcel.readInt()
        showSource = parcel.readInt() != 0
    }

    /** A News card shows the source under its title, not the description. */
    override fun cardSubtitle(): String? = blankToNull(source)

    /** The web address a tap opens in the browser, or null when it opens the article. */
    fun sourceLink(): Uri? {
        if (!showSource) return null
        // Android finds no browser for "HTTPS://"
        val link = Uri.parse(source).normalizeScheme()
        val isWebAddress = (link.scheme == "http" || link.scheme == "https") && !link.host.isNullOrEmpty()
        return if (isWebAddress) link else null
    }

    var isPostLiked: Boolean
        get() = post.isPostLiked
        set(isLiked) {
            post.isPostLiked = isLiked
        }

    val postId: String
        get() = post.id

    var numberOfComments: Int
        get() = post.numOfComments
        set(number) {
            post.numOfComments = number
        }

    val numberOfLikes: String
        get() = post.numLike

    fun hasComments(): Boolean = numberOfComments > 0

    fun incrementLikes() {
        post.incrementLikes()
    }

    fun decrementLikes() {
        post.decrementLikes()
    }

    override fun writeToParcel(dest: Parcel, flags: Int) {
        super.writeToParcel(dest, flags)
        dest.writeParcelable(post, 0)
        dest.writeList(elements)
        dest.writeString(author)
        dest.writeString(date)
        dest.writeString(source)
        dest.writeInt(numberOfViews)
        dest.writeInt(numberOfShares)
        dest.writeInt(if (showSource) 1 else 0)
    }

    companion object {
        // Without its own, Android brings an article back as a plain GlobalChoiceItem
        @JvmField
        val CREATOR: Parcelable.Creator<Article> = object : Parcelable.Creator<Article> {
            override fun createFromParcel(parcel: Parcel): Article = Article(parcel)

            override fun newArray(size: Int): Array<Article?> = arrayOfNulls(size)
        }

        private val DATE_FORMAT: DateFormat = DateFormat.getDateInstance()

        private fun readDate(date: String): String = try {
            DATE_FORMAT.format(Utils.getDateFormat().parse(date)!!.time)
        } catch (e: ParseException) {
            e.printStackTrace()
            ""
        }

        // GET /articles sends the cover as a full URL in "image"
        private fun coverImage(json: JSONObject): String? {
            val image = json.optString("image")
            if (image.isNotEmpty()) return image
            return if (json.has("images") && json.getJSONArray("images").length() > 0) {
                json.getJSONArray("images").getString(0)
            } else {
                null
            }
        }
    }
}
