package com.linute.linute.MainContent.DiscoverFragment

import android.graphics.Color
import android.os.Parcel
import android.os.Parcelable
import org.json.JSONException
import org.json.JSONObject

/**
 * Created by QiFeng on 10/21/16.
 */
class PollChoiceItem private constructor(
    @JvmField val mOptionText: String,
    votes: Int,
    @JvmField val id: String,
    @JvmField val mColor: Int,
) : Parcelable {

    var votes: Int = votes
        private set

    @Throws(JSONException::class)
    constructor(json: JSONObject) : this(
        mOptionText = json.getString("text"),
        votes = json.getInt("votes"),
        id = json.getString("id"),
        mColor = colorFrom(json.getString("color")),
    )

    fun incrementVotes() {
        votes++
    }

    override fun describeContents(): Int = 0

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(mOptionText)
        parcel.writeInt(votes)
        parcel.writeInt(mColor)
        parcel.writeString(id)
    }

    companion object {
        // 0 means no color. Six letters that are no color fail.
        private fun colorFrom(hex: String): Int = if (hex.length == 6) Color.parseColor("#$hex") else 0

        @JvmField
        val CREATOR: Parcelable.Creator<PollChoiceItem> = object : Parcelable.Creator<PollChoiceItem> {
            // Named arguments run in the order written here, which must match writeToParcel.
            override fun createFromParcel(parcel: Parcel): PollChoiceItem = PollChoiceItem(
                mOptionText = parcel.readString().orEmpty(),
                votes = parcel.readInt(),
                mColor = parcel.readInt(),
                id = parcel.readString().orEmpty(),
            )

            override fun newArray(size: Int): Array<PollChoiceItem?> = arrayOfNulls(size)
        }
    }
}
