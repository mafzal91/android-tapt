package com.linute.linute.MainContent.FindFriends.FindFriendsFragment

import android.os.Parcel
import android.os.Parcelable

/**
 * Created by QiFeng on 9/27/16.
 */
class SearchFilter(@JvmField val key: String, @JvmField val value: String) : Parcelable {

    private constructor(parcel: Parcel) : this(
        key = parcel.readString().orEmpty(),
        value = parcel.readString().orEmpty(),
    )

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(key)
        dest.writeString(value)
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<SearchFilter> = object : Parcelable.Creator<SearchFilter> {
            override fun createFromParcel(parcel: Parcel): SearchFilter = SearchFilter(parcel)

            override fun newArray(size: Int): Array<SearchFilter?> = arrayOfNulls(size)
        }
    }
}
