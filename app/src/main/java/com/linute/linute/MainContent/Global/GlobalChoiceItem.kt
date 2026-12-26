package com.linute.linute.MainContent.Global

import android.os.Parcel
import android.os.Parcelable

/**
 * A row in Global: a tile, a section title, a trend or an article. Tiles and section titles have
 * no key, picture or description.
 *
 * Created by QiFeng on 5/14/16.
 */
open class GlobalChoiceItem private constructor(
    @JvmField var title: String,
    @JvmField val imageUrl: String?,
    @JvmField val key: String?,
    var unread: Int,
    @JvmField var description: String?,
    @JvmField val type: Int,
) : Parcelable {

    @JvmOverloads
    constructor(
        title: String,
        description: String?,
        imageUrl: String?,
        key: String?,
        type: Int = TYPE_TREND,
    ) : this(title, imageUrl, key, unread = 0, description, type)

    constructor(title: String, key: String?, type: Int) :
        this(title, imageUrl = null, key, UNREAD_UNKNOWN, description = null, type)

    // Runs in the order written here, which must match writeToParcel.
    protected constructor(parcel: Parcel) : this(
        title = parcel.readString().orEmpty(),
        imageUrl = parcel.readString(),
        key = parcel.readString(),
        unread = parcel.readInt(),
        description = parcel.readString(),
        type = parcel.readInt(),
    )

    fun hasUnread(): Boolean = unread > 0

    /**
     * "1 new post" or "5 new posts" for a Hottest or Friends tile, or null when
     * there's no count to show: nothing new, or the count isn't known.
     */
    fun newPostsText(): String? {
        if (unread <= 0 || unread == UNREAD_UNKNOWN) return null
        return if (unread == 1) "1 new post" else "$unread new posts"
    }

    /**
     * The smaller line under a Trends card's title: the trend's description, or null when
     * it has none. A News card shows the article's source there instead (see Article).
     */
    open fun cardSubtitle(): String? = blankToNull(description)

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(title)
        dest.writeString(imageUrl)
        dest.writeString(key)
        dest.writeInt(unread)
        dest.writeString(description)
        dest.writeInt(type)
    }

    companion object {
        const val TYPE_HEADER_HOT = 0
        const val TYPE_HEADER_FRIEND = 1
        const val TYPE_TREND = 2
        const val TYPE_ARTICLE = 3
        const val TYPE_SECTION_TEXT = 4

        // The Hottest and Friends tiles start here: no new-post count has come from the server
        private const val UNREAD_UNKNOWN = Int.MAX_VALUE

        // null for a missing or blank line, so the card hides it.
        // Java's trim(), because Kotlin's also removes a no-break space.
        @JvmStatic
        protected fun blankToNull(text: String?): String? =
            if (text == null || text.trim { it <= ' ' }.isEmpty()) null else text

        @JvmField
        val CREATOR: Parcelable.Creator<GlobalChoiceItem> = object : Parcelable.Creator<GlobalChoiceItem> {
            override fun createFromParcel(parcel: Parcel): GlobalChoiceItem = GlobalChoiceItem(parcel)

            override fun newArray(size: Int): Array<GlobalChoiceItem?> = arrayOfNulls(size)
        }
    }
}
