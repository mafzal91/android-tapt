package com.linute.linute.MainContent.CreateContent.Gallery

import android.os.Parcel
import android.os.Parcelable

/**
 * A picture or video on the phone. The phone's media list can leave the texts empty.
 *
 * Created by QiFeng on 8/30/16.
 */
class GalleryItem(
    @JvmField val id: String?,
    @JvmField val path: String?,
    @JvmField val type: Int,
    @JvmField val bucketId: String?,
) : Parcelable {

    // The order must match writeToParcel.
    private constructor(parcel: Parcel) : this(
        id = parcel.readString(),
        path = parcel.readString(),
        type = parcel.readInt(),
        bucketId = parcel.readString(),
    )

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(id)
        dest.writeString(path)
        dest.writeInt(type)
        dest.writeString(bucketId)
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<GalleryItem> = object : Parcelable.Creator<GalleryItem> {
            override fun createFromParcel(parcel: Parcel): GalleryItem = GalleryItem(parcel)

            override fun newArray(size: Int): Array<GalleryItem?> = arrayOfNulls(size)
        }
    }
}
