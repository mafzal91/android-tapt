package com.linute.linute.LoginAndSignup.SignUpFragments

import android.net.Uri
import android.os.Parcel
import android.os.Parcelable
import com.linute.linute.API.CodeProof
import com.linute.linute.LoginAndSignup.College

/**
 * Created by QiFeng on 7/28/16.
 */
class SignUpInfo() : Parcelable {

    var firstName: String = ""
    var lastName: String = ""
    var email: String = ""

    /** The college picked on the college step. That step only shows when the invite has none. */
    var college: College? = null

    /** The invite's college, from the sign-up PIN check. Null when the invite has none. */
    var assignedCollege: College? = null

    /** The confirmation of the email address, to send with the account. See [CodeProof]. */
    var proof: String? = null
    var image: Uri? = null
    var password: String = ""

    // The order must match writeToParcel.
    @Suppress("DEPRECATION")
    private constructor(parcel: Parcel) : this() {
        firstName = parcel.readString().orEmpty()
        lastName = parcel.readString().orEmpty()
        email = parcel.readString().orEmpty()
        college = parcel.readParcelable(College::class.java.classLoader)
        assignedCollege = parcel.readParcelable(College::class.java.classLoader)
        image = parcel.readParcelable(Uri::class.java.classLoader)
        password = parcel.readString().orEmpty()
        proof = parcel.readString()
    }

    // The colleges and the proof belong to the address whose PIN was checked. Forget them before the
    // PIN is checked again, so a changed address or a changed invite can't use an old answer.
    fun clearPinAnswer() {
        proof = null
        assignedCollege = null
        college = null
    }

    // The college to send when creating the account, or null to send none. With an invite's
    // college the server uses that one, so the app sends none.
    fun collegeIdToSend(): String? = if (assignedCollege != null) null else college?.collegeId

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(firstName)
        dest.writeString(lastName)
        dest.writeString(email)
        dest.writeParcelable(college, 0)
        dest.writeParcelable(assignedCollege, 0)
        dest.writeParcelable(image, 0)
        dest.writeString(password)
        dest.writeString(proof)
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<SignUpInfo> = object : Parcelable.Creator<SignUpInfo> {
            override fun createFromParcel(parcel: Parcel): SignUpInfo = SignUpInfo(parcel)

            override fun newArray(size: Int): Array<SignUpInfo?> = arrayOfNulls(size)
        }
    }
}
