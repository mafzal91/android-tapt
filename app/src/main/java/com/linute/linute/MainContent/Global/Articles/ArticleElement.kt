package com.linute.linute.MainContent.Global.Articles

import android.os.Parcel
import android.os.Parcelable
import org.json.JSONException
import org.json.JSONObject

/**
 * One piece of an article: a title, a paragraph, a picture.
 *
 * Created by mikhail on 10/25/16.
 */
open class ArticleElement protected constructor(
    @JvmField val type: Int,
    @JvmField val content: String,
) : Parcelable {

    object ElementTypes {
        const val TITLE = 0
        const val DATE = 1
        const val AUTHOR = 2
        const val HEADER = 3
        const val PARAGRAPH = 4
        const val CAPTION = 5
        const val ATTRIBUTION = 6
        const val IMAGE = 7
        const val VIDEO = 8
        const val GIF = 9
        const val QUOTE = 10
        const val LINK = 11
    }

    @Throws(JSONException::class)
    protected constructor(json: JSONObject) : this(json.getInt("type"), json.getString("value"))

    protected constructor(parcel: Parcel) : this(parcel.readInt(), parcel.readString().orEmpty())

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeInt(type)
        dest.writeString(content)
    }

    override fun toString(): String {
        val name = when (type) {
            ElementTypes.TITLE -> "Title"
            ElementTypes.DATE -> "Date"
            ElementTypes.AUTHOR -> "Author"
            ElementTypes.HEADER -> "Header"
            ElementTypes.PARAGRAPH -> "Paragraph"
            ElementTypes.CAPTION -> "Caption"
            ElementTypes.ATTRIBUTION -> "Attribution"
            ElementTypes.IMAGE -> "Image"
            ElementTypes.VIDEO -> "Video"
            ElementTypes.GIF -> "Gif"
            ElementTypes.QUOTE -> "Quote"
            else -> "Err"
        }
        return "$name: $content"
    }

    companion object {
        // Subclasses have no CREATOR of their own, so they come back from a parcel as a plain element.
        @JvmField
        val CREATOR: Parcelable.Creator<ArticleElement> = object : Parcelable.Creator<ArticleElement> {
            override fun createFromParcel(parcel: Parcel): ArticleElement = ArticleElement(parcel)

            override fun newArray(size: Int): Array<ArticleElement?> = arrayOfNulls(size)
        }

        @JvmStatic
        @Throws(JSONException::class)
        fun parseJSON(json: JSONObject): ArticleElement = when (json.getInt("type")) {
            ElementTypes.IMAGE, ElementTypes.VIDEO, ElementTypes.GIF -> ArticleMediaElement(json)
            ElementTypes.LINK -> ArticleLinkElement(json)
            else -> ArticleElement(json)
        }
    }
}
