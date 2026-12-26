package com.linute.linute;

import static org.junit.Assert.assertEquals;

import android.os.Parcel;
import android.os.Parcelable;

/** Sends an object through a parcel, as Android does when it saves a screen. */
public final class ParcelCopy {

    private ParcelCopy() {}

    /** The type is the caller's guess: some subclasses come back as their parent class. */
    public static <T extends Parcelable> T of(Parcelable original) {
        Parcel parcel = Parcel.obtain();
        parcel.writeParcelable(original, 0);
        parcel.setDataPosition(0);
        T copy = parcel.readParcelable(original.getClass().getClassLoader());
        assertEquals("everything written is read", 0, parcel.dataAvail());
        parcel.recycle();
        return copy;
    }
}
