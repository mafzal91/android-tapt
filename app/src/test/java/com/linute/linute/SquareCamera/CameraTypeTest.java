package com.linute.linute.SquareCamera;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.ParcelCopy;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class CameraTypeTest {

    @Test
    public void addsWhatTheCameraOffers() {
        CameraType type = new CameraType(CameraType.CAMERA_PICTURE);

        assertSame(type, type.add(CameraType.CAMERA_VIDEO));

        assertTrue(type.contains(CameraType.CAMERA_PICTURE));
        assertTrue(type.contains(CameraType.CAMERA_VIDEO));
        assertFalse(type.contains(CameraType.CAMERA_GALLERY));
        assertFalse(type.contains(CameraType.CAMERA_STATUS));
        assertTrue("one match is enough", type.contains(CameraType.CAMERA_EVERYTHING));
        assertEquals(3, type.getType());
    }

    @Test
    public void everythingIsAllFour() {
        assertEquals(CameraType.CAMERA_EVERYTHING, new CameraType(CameraType.CAMERA_PICTURE)
                .add(CameraType.CAMERA_VIDEO).add(CameraType.CAMERA_GALLERY).add(CameraType.CAMERA_STATUS).getType());
        assertEquals(1, CameraType.CAMERA_PICTURE);
        assertEquals(2, CameraType.CAMERA_VIDEO);
        assertEquals(4, CameraType.CAMERA_GALLERY);
        assertEquals(8, CameraType.CAMERA_STATUS);
    }

    @Test
    public void survivesAParcel() {
        assertEquals(5, ParcelCopy.<CameraType>of(new CameraType(5)).getType());
        assertEquals(2, CameraType.CREATOR.newArray(2).length);
    }
}
