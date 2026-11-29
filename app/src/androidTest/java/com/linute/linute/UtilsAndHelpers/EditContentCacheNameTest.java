package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * A post sends the cached sticker and filter file names, and the server reads
 * everything before the first "." as the meme or filter id. A display name such
 * as "funny face" is not an id, so the post fails.
 */
@RunWith(AndroidJUnit4.class)
public class EditContentCacheNameTest {

    @Test
    public void cacheFileNameIsTheIdNotTheDisplayName() throws Exception {
        JSONObject meme = new JSONObject()
                .put("id", "5f0c1d2e3a4b5c6d7e8f9012")
                .put("name", "funny face")
                .put("image", "5f0c1d2e3a4b5c6d7e8f9012.png");

        assertEquals("5f0c1d2e3a4b5c6d7e8f9012.png", EditContentUtils.cacheFileName(meme));
    }
}
