package com.linute.linute.MainContent.Global.Articles;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.ParcelCopy;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Runs with Android's own org.json, because the one from Maven reads some values differently. */
@RunWith(AndroidJUnit4.class)
public class ArticleElementTest {

    private static final String SIZE = ", 'size': {'width': 3, 'height': 4}";

    private static ArticleElement element(int type, String more) throws JSONException {
        return ArticleElement.parseJSON(new JSONObject("{'type': " + type + ", 'value': 'Hello'" + more + "}"));
    }

    @Test
    public void textIsAPlainElement() throws Exception {
        for (int type : new int[]{0, 1, 2, 3, 4, 5, 6, 10, 99}) {
            ArticleElement element = element(type, "");
            assertSame(ArticleElement.class, element.getClass());
            assertEquals(type, element.type);
            assertEquals("Hello", element.content);
        }
    }

    @Test
    public void picturesAndVideosHaveASize() throws Exception {
        for (int type : new int[]{7, 8, 9}) {
            ArticleMediaElement media = (ArticleMediaElement)
                    element(type, SIZE + ", 'preloader': 'abc', 'attribution': 'by Jo'");
            assertEquals(type, media.type);
            assertEquals("Hello", media.content);
            assertEquals(3, media.width);
            assertEquals(4, media.height);
            assertEquals("abc", media.preload);
            assertEquals("by Jo", media.attribution);
        }
    }

    @Test
    public void aLinkHasAnAddress() throws Exception {
        ArticleLinkElement link = (ArticleLinkElement) element(11, ", 'attribution': 'http://www.example.com'");

        assertEquals("Hello", link.content);
        assertEquals("http://www.example.com", link.link);
    }

    @Test
    public void aMissingValueFails() {
        assertThrows(JSONException.class, () -> ArticleElement.parseJSON(new JSONObject("{'value': 'Hello'}")));
        assertThrows(JSONException.class, () -> ArticleElement.parseJSON(new JSONObject("{'type': 4}")));
        assertThrows(JSONException.class, () -> element(11, ""));
        assertThrows(JSONException.class, () -> element(7, ", 'preloader': '', 'attribution': ''"));
        assertThrows(JSONException.class, () -> element(7, SIZE + ", 'attribution': ''"));
        assertThrows(JSONException.class, () -> element(7, SIZE + ", 'preloader': ''"));
    }

    @Test
    public void aNullBecomesTheWordNull() throws Exception {
        assertEquals("null", ArticleElement.parseJSON(new JSONObject("{'type': 4, 'value': null}")).content);
        assertEquals("null", ((ArticleMediaElement)
                element(7, SIZE + ", 'preloader': null, 'attribution': ''")).preload);
    }

    @Test
    public void namesItsTypeInTheLog() throws Exception {
        String[] names = {"Title", "Date", "Author", "Header", "Paragraph", "Caption", "Attribution"};
        for (int type = 0; type < names.length; type++)
            assertEquals(names[type] + ": Hello", element(type, "").toString());

        String media = SIZE + ", 'preloader': '', 'attribution': ''";
        assertEquals("Image: Hello", element(7, media).toString());
        assertEquals("Video: Hello", element(8, media).toString());
        assertEquals("Gif: Hello", element(9, media).toString());
        assertEquals("Quote: Hello", element(10, "").toString());
        assertEquals("Err: Hello", element(11, ", 'attribution': ''").toString());
        assertEquals("Err: Hello", element(99, "").toString());
    }

    /** A picture or link loses its extra values, and comes back as a plain element. */
    @Test
    public void onlyTheTypeAndTheTextSurviveAParcel() throws Exception {
        ArticleElement copy = ParcelCopy.of(element(11, ", 'attribution': 'http://www.example.com'"));

        assertSame(ArticleElement.class, copy.getClass());
        assertEquals(11, copy.type);
        assertEquals("Hello", copy.content);
        assertEquals(2, ArticleElement.CREATOR.newArray(2).length);
    }

    @Test
    public void typeNumbersStayTheSame() {
        assertEquals(0, ArticleElement.ElementTypes.TITLE);
        assertEquals(1, ArticleElement.ElementTypes.DATE);
        assertEquals(2, ArticleElement.ElementTypes.AUTHOR);
        assertEquals(3, ArticleElement.ElementTypes.HEADER);
        assertEquals(4, ArticleElement.ElementTypes.PARAGRAPH);
        assertEquals(5, ArticleElement.ElementTypes.CAPTION);
        assertEquals(6, ArticleElement.ElementTypes.ATTRIBUTION);
        assertEquals(7, ArticleElement.ElementTypes.IMAGE);
        assertEquals(8, ArticleElement.ElementTypes.VIDEO);
        assertEquals(9, ArticleElement.ElementTypes.GIF);
        assertEquals(10, ArticleElement.ElementTypes.QUOTE);
        assertEquals(11, ArticleElement.ElementTypes.LINK);
    }
}
