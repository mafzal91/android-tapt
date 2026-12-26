package com.linute.linute.MainContent.DiscoverFragment;

import static org.junit.Assert.assertEquals;

import android.os.Parcel;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class PostSizeTest {

    @Test
    public void survivesAParcel() {
        Parcel parcel = Parcel.obtain();
        parcel.writeParcelable(new PostSize(1080, 1296), 0);
        parcel.setDataPosition(0);

        PostSize copy = parcel.readParcelable(PostSize.class.getClassLoader());
        parcel.recycle();

        assertEquals(1080, copy.width);
        assertEquals(1296, copy.height);
    }

    @Test
    public void writesTheWidthFirst() {
        Parcel parcel = Parcel.obtain();
        new PostSize(3, 4).writeToParcel(parcel, 0);
        parcel.setDataPosition(0);

        assertEquals(3, parcel.readInt());
        assertEquals(4, parcel.readInt());
        assertEquals(0, parcel.dataAvail());
        parcel.recycle();
    }

    @Test
    public void makesArrays() {
        assertEquals(2, PostSize.CREATOR.newArray(2).length);
        assertEquals(0, new PostSize(1, 1).describeContents());
    }
}
