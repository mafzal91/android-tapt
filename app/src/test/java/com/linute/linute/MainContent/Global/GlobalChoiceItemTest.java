package com.linute.linute.MainContent.Global;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.linute.linute.MainContent.Global.Articles.Article;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class GlobalChoiceItemTest {

    @Test
    public void theHottestAndFriendsTilesShowNoCountUntilOneArrives() {
        List<GlobalChoiceItem> items = GlobalSections.build(
                Collections.<GlobalChoiceItem>emptyList(), Collections.<GlobalChoiceItem>emptyList());

        assertNull(items.get(0).newPostsText());
        assertNull(items.get(1).newPostsText());
    }

    @Test
    public void aKnownCountIsShownWithTheRightNoun() {
        GlobalChoiceItem hot = new GlobalChoiceItem("Hottest", null, GlobalChoiceItem.TYPE_HEADER_HOT);

        hot.setUnread(1);
        assertEquals("1 new post", hot.newPostsText());

        hot.setUnread(5);
        assertEquals("5 new posts", hot.newPostsText());
    }

    @Test
    public void nothingNewShowsNoCount() {
        GlobalChoiceItem friends = new GlobalChoiceItem("Friends", null, GlobalChoiceItem.TYPE_HEADER_FRIEND);

        friends.setUnread(0);
        assertNull(friends.newPostsText());

        friends.setUnread(-1);
        assertNull(friends.newPostsText());
    }

    @Test
    public void aTrendCardShowsItsDescriptionUnderTheTitle() throws JSONException {
        List<GlobalChoiceItem> trends = GlobalSections.trendsFrom(new JSONObject("{\"trends\": ["
                + "{\"id\": \"t1\", \"name\": \"Finals\", \"description\": \"Study up\"},"
                + "{\"id\": \"t2\", \"name\": \"Empty\", \"description\": \"\"},"
                + "{\"id\": \"t3\", \"name\": \"Blank\", \"description\": \"   \"},"
                + "{\"id\": \"t4\", \"name\": \"Null\", \"description\": null},"
                + "{\"id\": \"t5\", \"name\": \"Missing\"}"
                + "]}"));

        List<String> subtitles = new ArrayList<>();
        for (GlobalChoiceItem trend : trends) subtitles.add(trend.cardSubtitle());

        assertEquals(Arrays.asList("Study up", null, null, null, null), subtitles);
    }

    @Test
    public void aNewsCardShowsTheSourceNotTheDescription() throws JSONException {
        assertEquals("bloomberg", article("\"bloomberg\"").cardSubtitle());
        assertNull(article("\"\"").cardSubtitle());
        assertNull(article("\" \"").cardSubtitle());
    }

    private static Article article(String sourceJson) throws JSONException {
        return new Article(new JSONObject("{\"id\": \"a1\", \"title\": \"Story\","
                + " \"description\": \"The whole story\", \"image\": \"https://example.com/a.jpg\","
                + " \"content\": [], \"author\": \"Tapt\", \"date\": \"2026-12-04T12:00:00.000Z\","
                + " \"source\": " + sourceJson + ","
                + " \"event\": {\"id\": \"e1\", \"numberOfLikes\": 0, \"numberOfComments\": 0,"
                + " \"isLiked\": false, \"numberOfImpressions\": 3, \"numberOfShares\": 0}}"));
    }
}
