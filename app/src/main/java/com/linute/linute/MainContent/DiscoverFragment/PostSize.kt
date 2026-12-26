package com.linute.linute.MainContent.DiscoverFragment

import android.os.Parcel
import android.os.Parcelable

/**
 * Created by QiFeng on 8/30/16.
 */
class PostSize(@JvmField val width: Int, @JvmField val height: Int) : Parcelable {

    private constructor(parcel: Parcel) : this(width = parcel.readInt(), height = parcel.readInt())

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeInt(width)
        dest.writeInt(height)
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<PostSize> = object : Parcelable.Creator<PostSize> {
            override fun createFromParcel(parcel: Parcel): PostSize = PostSize(parcel)

            override fun newArray(size: Int): Array<PostSize?> = arrayOfNulls(size)
        }
    }
}
