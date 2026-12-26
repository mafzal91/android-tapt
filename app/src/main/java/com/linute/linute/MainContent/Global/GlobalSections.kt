package com.linute.linute.MainContent.Global

import org.json.JSONException
import org.json.JSONObject

/**
 * Global's list: the Hottest and Friends shortcuts, then Trends, then News.
 * A section with nothing in it is left out, heading and all.
 */
internal object GlobalSections {

    @JvmStatic
    fun build(trends: List<GlobalChoiceItem>, articles: List<GlobalChoiceItem>): MutableList<GlobalChoiceItem> {
        val items = ArrayList<GlobalChoiceItem>(trends.size + articles.size + 4)
        items.add(GlobalChoiceItem("Hottest", null, GlobalChoiceItem.TYPE_HEADER_HOT))
        items.add(GlobalChoiceItem("Friends", null, GlobalChoiceItem.TYPE_HEADER_FRIEND))
        addSection(items, "Trends", trends)
        addSection(items, "News", articles)
        return items
    }

    private fun addSection(items: MutableList<GlobalChoiceItem>, title: String, section: List<GlobalChoiceItem>) {
        if (section.isEmpty()) return
        items.add(GlobalChoiceItem(title, null, GlobalChoiceItem.TYPE_SECTION_TEXT))
        items.addAll(section)
    }

    /**
     * The trend cards in a GET /trends response, in the server's order. A trend
     * without an id or a name can't be opened or labelled, so it's skipped.
     */
    @JvmStatic
    @Throws(JSONException::class)
    fun trendsFrom(response: JSONObject): MutableList<GlobalChoiceItem> {
        val trends = response.getJSONArray("trends")
        val items = ArrayList<GlobalChoiceItem>(trends.length())
        for (i in 0 until trends.length()) {
            val trend = trends.optJSONObject(i) ?: continue

            val id = text(trend, "id")
            val name = text(trend, "name")
            if (id.isEmpty() || name.isEmpty()) continue

            // The image is a file name under the media host's trends/ folder, or "" for none
            val image = text(trend, "image")
            items.add(GlobalChoiceItem(name, text(trend, "description"), image.ifEmpty { null }, id))
        }
        return items
    }

    // "" when the key is missing or null. Android's optString turns a JSON null into "null".
    private fun text(json: JSONObject, key: String): String = if (json.isNull(key)) "" else json.optString(key)
}
