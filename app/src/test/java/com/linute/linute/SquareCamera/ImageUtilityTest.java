package com.linute.linute.SquareCamera;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.linute.linute.MainContent.EditScreen.PostOptions;

import org.junit.Test;

public class ImageUtilityTest {

    @Test
    public void onlyCameraPhotosGetACopyOnThePhone() {
        assertTrue(ImageUtility.keepsPhoneCopy(PostOptions.ContentType.Photo));
        assertFalse(ImageUtility.keepsPhoneCopy(PostOptions.ContentType.UploadedPhoto));
    }
}
