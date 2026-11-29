package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertEquals;

import com.linute.linute.BuildConfig;

import org.junit.Test;

public class ArticleImageUrlTest {

    @Test
    public void fullUrlFromTheServerIsUsedAsIs() {
        String url = "https://media.example.com/articles/original/abc-3.jpg";
        assertEquals(url, Utils.getArticleImageUrl(url));
    }

    @Test
    public void bareFileNameGetsTheMediaHost() {
        assertEquals(BuildConfig.MEDIA_URL + "/articles/original/abc-3.jpg",
                Utils.getArticleImageUrl("abc-3.jpg"));
    }
}
