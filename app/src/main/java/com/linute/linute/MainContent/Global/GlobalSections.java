package com.linute.linute.MainContent.Global;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Global's list: the Hottest and Friends shortcuts, then Trends, then News.
 * A section with nothing in it is left out, heading and all.
 */
final class GlobalSections {

    private GlobalSections() {
    }

    static List<GlobalChoiceItem> build(List<GlobalChoiceItem> trends, List<GlobalChoiceItem> articles) {
        List<GlobalChoiceItem> items = new ArrayList<>(trends.size() + articles.size() + 4);
        items.add(new GlobalChoiceItem("Hottest", null, GlobalChoiceItem.TYPE_HEADER_HOT));
        items.add(new GlobalChoiceItem("Friends", null, GlobalChoiceItem.TYPE_HEADER_FRIEND));
        addSection(items, "Trends", trends);
        addSection(items, "News", articles);
        return items;
    }

    private static void addSection(List<GlobalChoiceItem> items, String title, List<GlobalChoiceItem> section) {
        if (section.isEmpty()) return;
        items.add(new GlobalChoiceItem(title, null, GlobalChoiceItem.TYPE_SECTION_TEXT));
        items.addAll(section);
    }

    /**
     * The trend cards in a GET /trends response, in the server's order. A trend
     * without an id or a name can't be opened or labelled, so it's skipped.
     */
    static List<GlobalChoiceItem> trendsFrom(JSONObject response) throws JSONException {
        JSONArray trends = response.getJSONArray("trends");
        List<GlobalChoiceItem> items = new ArrayList<>(trends.length());
        for (int i = 0; i < trends.length(); i++) {
            JSONObject trend = trends.optJSONObject(i);
            if (trend == null) continue;

            String id = text(trend, "id");
            String name = text(trend, "name");
            if (id.isEmpty() || name.isEmpty()) continue;

            // The image is a file name under the media host's trends/ folder, or "" for none
            String image = text(trend, "image");
            items.add(new GlobalChoiceItem(name, text(trend, "description"), image.isEmpty() ? null : image, id));
        }
        return items;
    }

    // "" when the key is missing or null. Android's optString turns a JSON null into "null".
    private static String text(JSONObject json, String key) {
        return json.isNull(key) ? "" : json.optString(key);
    }
}
