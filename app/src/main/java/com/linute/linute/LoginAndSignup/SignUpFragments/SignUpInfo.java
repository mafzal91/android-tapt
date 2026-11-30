package com.linute.linute.LoginAndSignup.SignUpFragments;

import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;

import com.linute.linute.LoginAndSignup.College;

/**
 * Created by QiFeng on 7/28/16.
 */
public class SignUpInfo implements Parcelable{

    private String mFirstName;
    private String mLastName;
    private String mEmail;
    // The college picked on the college step. That step only shows when the invite has none.
    private College mCollege;
    // The invite's college, from the sign-up PIN check. Null when the invite has none.
    private College mAssignedCollege;
    private Uri mImage;
    private String mPassword;

    public SignUpInfo() {
        mFirstName = "";
        mLastName = "";
        mCollege = null;
        mAssignedCollege = null;
        mEmail = "";
        mImage = null;
        mPassword = "";
    }

    protected SignUpInfo(Parcel in) {
        mFirstName = in.readString();
        mLastName = in.readString();
        mEmail = in.readString();
        mCollege = in.readParcelable(College.class.getClassLoader());
        mAssignedCollege = in.readParcelable(College.class.getClassLoader());
        mImage = in.readParcelable(Uri.class.getClassLoader());
        mPassword = in.readString();
    }

    public static final Creator<SignUpInfo> CREATOR = new Creator<SignUpInfo>() {
        @Override
        public SignUpInfo createFromParcel(Parcel in) {
            return new SignUpInfo(in);
        }

        @Override
        public SignUpInfo[] newArray(int size) {
            return new SignUpInfo[size];
        }
    };

    public String getFirstName() {
        return mFirstName;
    }

    public void setFirstName(String firstName) {
        mFirstName = firstName;
    }

    public String getLastName() {
        return mLastName;
    }

    public void setLastName(String lastName) {
        mLastName = lastName;
    }

    public String getEmail() {
        return mEmail;
    }

    public void setEmail(String email) {
        mEmail = email;
    }

    public Uri getImage() {
        return mImage;
    }

    public void setImage(Uri image) {
        mImage = image;
    }

    public College getCollege() {
        return mCollege;
    }

    public void setCollege(College college) {
        mCollege = college;
    }

    public College getAssignedCollege() {
        return mAssignedCollege;
    }

    public void setAssignedCollege(College college) {
        mAssignedCollege = college;
    }

    // Both colleges belong to the address whose PIN was checked. Forget them before the PIN is
    // checked again, so a changed address or a changed invite can't use an old answer.
    public void clearColleges() {
        mAssignedCollege = null;
        mCollege = null;
    }

    // The college to send when creating the account, or null to send none. With an invite's
    // college the server uses that one, so the app sends none.
    public String collegeIdToSend() {
        if (mAssignedCollege != null || mCollege == null) return null;
        return mCollege.getCollegeId();
    }

    public String getPassword() {
        return mPassword;
    }

    public void setPassword(String password) {
        mPassword = password;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(mFirstName);
        dest.writeString(mLastName);
        dest.writeString(mEmail);
        dest.writeParcelable(mCollege, 0);
        dest.writeParcelable(mAssignedCollege, 0);
        dest.writeParcelable(mImage, 0);
        dest.writeString(mPassword);
    }
}
