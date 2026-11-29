package com.linute.linute.MainContent.Global.Articles;

import static org.junit.Assert.assertEquals;

import android.os.Parcel;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ArticleParsingTest {

    private static final String COVER = "https://media.example.com/events/original/abc-1.jpg";

    // Shaped like an item of GET /articles: the cover is a full URL in "image"
    private static JSONObject article() throws Exception {
        return new JSONObject()
                .put("id", "aaaaaaaaaaaaaaaaaaaaaaaa")
                .put("title", "Title")
                .put("description", "Description")
                .put("author", "Author")
                .put("date", "2026-11-28T05:00:00.000Z")
                .put("source", "Example News")
                .put("image", COVER)
                .put("content", new JSONArray())
                .put("event", new JSONObject()
                        .put("id", "bbbbbbbbbbbbbbbbbbbbbbbb")
                        .put("numberOfLikes", 2)
                        .put("numberOfComments", 1)
                        .put("isLiked", false)
                        .put("numberOfImpressions", 7)
                        .put("numberOfShares", 0));
    }

    @Test
    public void cardDataComesFromTheArticle() throws Exception {
        Article article = new Article(article());

        assertEquals(COVER, article.imageUrl);
        assertEquals("Example News", article.source);
        assertEquals(7, article.getNumberOfViews());
    }

    @Test
    public void sourceSurvivesAParcel() throws Exception {
        Parcel parcel = Parcel.obtain();
        new Article(article()).writeToParcel(parcel, 0);
        parcel.setDataPosition(0);

        Article copy = new Article(parcel);
        parcel.recycle();

        assertEquals("Example News", copy.source);
        assertEquals("Author", copy.author);
    }
}
