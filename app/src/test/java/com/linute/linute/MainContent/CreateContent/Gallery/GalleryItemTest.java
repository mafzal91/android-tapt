package com.linute.linute.MainContent.CreateContent.Gallery;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.os.Parcel;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class GalleryItemTest {

    private static GalleryItem throughAParcel(GalleryItem item) {
        Parcel parcel = Parcel.obtain();
        parcel.writeParcelable(item, 0);
        parcel.setDataPosition(0);
        GalleryItem copy = parcel.readParcelable(GalleryItem.class.getClassLoader());
        assertEquals("everything written is read", 0, parcel.dataAvail());
        parcel.recycle();
        return copy;
    }

    @Test
    public void survivesAParcel() {
        GalleryItem copy = throughAParcel(new GalleryItem("7", "/pictures/a.jpg", 3, "42"));

        assertEquals("7", copy.id);
        assertEquals("/pictures/a.jpg", copy.path);
        assertEquals(3, copy.type);
        assertEquals("42", copy.bucketId);
    }

    /** The phone's media list can leave each of these empty. */
    @Test
    public void everyTextCanBeMissing() {
        GalleryItem copy = throughAParcel(new GalleryItem(null, null, 1, null));

        assertNull(copy.id);
        assertNull(copy.path);
        assertEquals(1, copy.type);
        assertNull(copy.bucketId);
    }

    @Test
    public void makesArrays() {
        assertEquals(2, GalleryItem.CREATOR.newArray(2).length);
        assertEquals(0, new GalleryItem("7", "/a.jpg", 1, "42").describeContents());
    }
}
