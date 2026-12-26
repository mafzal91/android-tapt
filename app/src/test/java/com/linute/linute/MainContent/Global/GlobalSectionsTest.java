package com.linute.linute.MainContent.Global;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class GlobalSectionsTest {

    private static final List<GlobalChoiceItem> NONE = Collections.emptyList();

    @Test
    public void trendsGoBetweenTheShortcutsAndNews() {
        GlobalChoiceItem trend = new GlobalChoiceItem("Finals", "", "finals.jpg", "t1");
        GlobalChoiceItem article = new GlobalChoiceItem("Story", "", null, "a1", GlobalChoiceItem.TYPE_ARTICLE);

        List<GlobalChoiceItem> items = GlobalSections.build(Arrays.asList(trend), Arrays.asList(article));

        assertEquals(Arrays.asList("Hottest", "Friends", "Trends", "Finals", "News", "Story"), titles(items));
        assertEquals(GlobalChoiceItem.TYPE_SECTION_TEXT, items.get(2).type);
        assertEquals(GlobalChoiceItem.TYPE_SECTION_TEXT, items.get(4).type);
    }

    @Test
    public void noTrendsMeansNoTrendsSection() {
        GlobalChoiceItem article = new GlobalChoiceItem("Story", "", null, "a1", GlobalChoiceItem.TYPE_ARTICLE);

        List<GlobalChoiceItem> items = GlobalSections.build(NONE, Arrays.asList(article));

        assertEquals(Arrays.asList("Hottest", "Friends", "News", "Story"), titles(items));
    }

    @Test
    public void theShortcutsShowWhenNothingElseLoaded() {
        assertEquals(Arrays.asList("Hottest", "Friends"), titles(GlobalSections.build(NONE, NONE)));
    }

    @Test
    public void trendsKeepTheServersOrderAndOpenByTheirId() throws JSONException {
        JSONObject response = new JSONObject("{\"trends\": ["
                + "{\"id\": \"t2\", \"name\": \"Finals\", \"description\": \"Study up\", \"image\": \"finals.jpg\", \"badge\": 3},"
                + "{\"id\": \"t1\", \"name\": \"Homecoming\", \"description\": \"\", \"image\": \"\", \"badge\": 0}"
                + "]}");

        List<GlobalChoiceItem> trends = GlobalSections.trendsFrom(response);

        assertEquals(2, trends.size());
        GlobalChoiceItem finals = trends.get(0);
        assertEquals("Finals", finals.title);
        assertEquals("t2", finals.key);
        assertEquals("Study up", finals.description);
        assertEquals("finals.jpg", finals.imageUrl);
        assertEquals(GlobalChoiceItem.TYPE_TREND, finals.type);

        GlobalChoiceItem homecoming = trends.get(1);
        assertEquals("t1", homecoming.key);
        assertNull("no image file means no image to load", homecoming.imageUrl);
    }

    @Test
    public void trendsWithoutAnIdOrNameAreSkipped() throws JSONException {
        JSONObject response = new JSONObject("{\"trends\": ["
                + "{\"name\": \"No id\"},"
                + "{\"id\": \"t1\", \"name\": null},"
                + "{\"id\": \"t2\", \"name\": \"Finals\", \"image\": null, \"description\": null},"
                + "\"not a trend\""
                + "]}");

        List<GlobalChoiceItem> trends = GlobalSections.trendsFrom(response);

        assertEquals(1, trends.size());
        assertEquals("t2", trends.get(0).key);
        assertNull(trends.get(0).imageUrl);
        assertEquals("", trends.get(0).description);
    }

    @Test
    public void namesThatArentTextAreShownAsText() throws JSONException {
        JSONObject response = new JSONObject("{\"trends\": [{\"id\": 7, \"name\": 2026, \"image\": false}]}");

        GlobalChoiceItem trend = GlobalSections.trendsFrom(response).get(0);

        assertEquals("7", trend.key);
        assertEquals("2026", trend.title);
        assertEquals("false", trend.imageUrl);
    }

    @Test
    public void theListCanBeChangedAfterwards() {
        List<GlobalChoiceItem> items = GlobalSections.build(NONE, NONE);
        items.clear();
        assertTrue(items.isEmpty());
    }

    @Test
    public void anEmptyListHasNoTrends() throws JSONException {
        assertTrue(GlobalSections.trendsFrom(new JSONObject("{\"trends\": [], \"totalCount\": 0}")).isEmpty());
    }

    @Test(expected = JSONException.class)
    public void aResponseWithoutTrendsIsAnError() throws JSONException {
        GlobalSections.trendsFrom(new JSONObject("{\"error\": \"boom\"}"));
    }

    private static List<String> titles(List<GlobalChoiceItem> items) {
        List<String> titles = new ArrayList<>();
        for (GlobalChoiceItem item : items) titles.add(item.title);
        return titles;
    }
}
