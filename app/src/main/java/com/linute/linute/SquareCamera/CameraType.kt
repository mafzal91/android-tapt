package com.linute.linute.SquareCamera

import android.os.Parcel
import android.os.Parcelable

/**
 * What the camera screen offers, as a sum of the CAMERA_ values.
 *
 * Created by QiFeng on 7/14/16.
 */
class CameraType(start: Int) : Parcelable {

    var type: Int = start
        private set

    private constructor(parcel: Parcel) : this(parcel.readInt())

    fun add(type: Int): CameraType {
        this.type = this.type or type
        return this
    }

    fun contains(type: Int): Boolean = (this.type and type) > 0

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeInt(type)
    }

    companion object {
        const val CAMERA_PICTURE = 0b1
        const val CAMERA_VIDEO = 0b10
        const val CAMERA_GALLERY = 0b100
        const val CAMERA_STATUS = 0b1000
        const val CAMERA_EVERYTHING = 0b1111

        @JvmField
        val CREATOR: Parcelable.Creator<CameraType> = object : Parcelable.Creator<CameraType> {
            override fun createFromParcel(parcel: Parcel): CameraType = CameraType(parcel)

            override fun newArray(size: Int): Array<CameraType?> = arrayOfNulls(size)
        }
    }
}
