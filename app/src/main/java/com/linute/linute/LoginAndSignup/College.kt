package com.linute.linute.LoginAndSignup

import android.os.Parcel
import android.os.Parcelable
import org.json.JSONException
import org.json.JSONObject

/**
 * Created by QiFeng on 1/12/16.
 */
class College(val collegeName: String, val collegeId: String, val address: String) : Parcelable {

    @Throws(JSONException::class)
    constructor(json: JSONObject) : this(
        collegeName = json.getString("name"),
        collegeId = json.getString("id"),
        address = addressFrom(json),
    )

    private constructor(parcel: Parcel) : this(
        collegeName = parcel.readString().orEmpty(),
        collegeId = parcel.readString().orEmpty(),
        address = parcel.readString().orEmpty(),
    )

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(collegeName)
        dest.writeString(collegeId)
        dest.writeString(address)
    }

    companion object {
        // Empty when any part of the address is missing
        private fun addressFrom(json: JSONObject): String =
            try {
                json.getString("address") + ", " + json.getString("city") + ", " +
                    json.getString("state") + " " + json.getString("zip")
            } catch (e: JSONException) {
                e.printStackTrace()
                ""
            }

        @JvmField
        val CREATOR: Parcelable.Creator<College> = object : Parcelable.Creator<College> {
            override fun createFromParcel(parcel: Parcel): College = College(parcel)

            override fun newArray(size: Int): Array<College?> = arrayOfNulls(size)
        }
    }
}
