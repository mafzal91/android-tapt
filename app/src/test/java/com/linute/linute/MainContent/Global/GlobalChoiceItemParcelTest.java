package com.linute.linute.MainContent.Global;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.ParcelCopy;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class GlobalChoiceItemParcelTest {

    @Test
    public void aTrendSurvivesAParcel() {
        GlobalChoiceItem trend = new GlobalChoiceItem("Finals", "Study up", "finals.jpg", "t1");
        trend.setUnread(3);

        GlobalChoiceItem copy = ParcelCopy.of(trend);

        assertEquals("Finals", copy.title);
        assertEquals("Study up", copy.description);
        assertEquals("finals.jpg", copy.imageUrl);
        assertEquals("t1", copy.key);
        assertEquals(3, copy.getUnread());
        assertEquals(GlobalChoiceItem.TYPE_TREND, copy.type);
        assertEquals(2, GlobalChoiceItem.CREATOR.newArray(2).length);
    }

    /** Hottest and Friends have no key, picture or description. */
    @Test
    public void aTileSurvivesAParcel() {
        GlobalChoiceItem copy = ParcelCopy.of(
                new GlobalChoiceItem("Hottest", null, GlobalChoiceItem.TYPE_HEADER_HOT));

        assertEquals("Hottest", copy.title);
        assertNull(copy.key);
        assertNull(copy.imageUrl);
        assertNull(copy.description);
        assertNull(copy.cardSubtitle());
        assertNull("the count is still unknown", copy.newPostsText());
        assertEquals(GlobalChoiceItem.TYPE_HEADER_HOT, copy.type);
    }

    @Test
    public void onlyATileStartsWithAnUnknownCount() {
        GlobalChoiceItem tile = new GlobalChoiceItem("Hottest", null, GlobalChoiceItem.TYPE_HEADER_HOT);
        assertTrue(tile.hasUnread());
        assertEquals(Integer.MAX_VALUE, tile.getUnread());

        GlobalChoiceItem article = new GlobalChoiceItem("Story", null, null, "a1", GlobalChoiceItem.TYPE_ARTICLE);
        assertFalse(article.hasUnread());
        assertEquals(0, article.getUnread());
        assertEquals(GlobalChoiceItem.TYPE_ARTICLE, article.type);
    }

    /** Android's trim() removes spaces and control characters, but not a no-break space. */
    @Test
    public void aBlankDescriptionIsHidden() {
        assertNull(new GlobalChoiceItem("Finals", " \n\t", null, "t1").cardSubtitle());
        assertEquals("\u00A0", new GlobalChoiceItem("Finals", "\u00A0", null, "t1").cardSubtitle());
        assertEquals("the text itself is not trimmed",
                " Study ", new GlobalChoiceItem("Finals", " Study ", null, "t1").cardSubtitle());
    }

    @Test
    public void typeNumbersStayTheSame() {
        assertEquals(0, GlobalChoiceItem.TYPE_HEADER_HOT);
        assertEquals(1, GlobalChoiceItem.TYPE_HEADER_FRIEND);
        assertEquals(2, GlobalChoiceItem.TYPE_TREND);
        assertEquals(3, GlobalChoiceItem.TYPE_ARTICLE);
        assertEquals(4, GlobalChoiceItem.TYPE_SECTION_TEXT);
    }
}
