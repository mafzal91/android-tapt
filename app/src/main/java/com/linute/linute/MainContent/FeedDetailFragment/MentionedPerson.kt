package com.linute.linute.MainContent.FeedDetailFragment

import android.os.Parcel
import android.os.Parcelable
import com.linkedin.android.spyglass.mentions.Mentionable

/**
 * Someone mentioned in a comment. The id is missing when replying to a comment whose owner the
 * server left out.
 *
 * Created by QiFeng on 2/15/16.
 */
class MentionedPerson(val fullname: String, val userId: String?, val profileImage: String) : Mentionable {

    constructor(parcel: Parcel) : this(
        fullname = parcel.readString().orEmpty(),
        userId = parcel.readString(),
        profileImage = parcel.readString().orEmpty(),
    )

    val userName: String
        get() = getSuggestiblePrimaryText() + " "

    override fun getTextForDisplayMode(mode: Mentionable.MentionDisplayMode): String = userName

    override fun getDeleteStyle(): Mentionable.MentionDeleteStyle = Mentionable.MentionDeleteStyle.FULL_DELETE

    override fun getSuggestibleId(): Int = fullname.hashCode()

    override fun getSuggestiblePrimaryText(): String = "@" + fullname.replace(Regex("[^a-zA-Z]"), "")

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(fullname)
        dest.writeString(userId)
        dest.writeString(profileImage)
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<MentionedPerson> = object : Parcelable.Creator<MentionedPerson> {
            override fun createFromParcel(parcel: Parcel): MentionedPerson = MentionedPerson(parcel)

            override fun newArray(size: Int): Array<MentionedPerson?> = arrayOfNulls(size)
        }
    }
}
