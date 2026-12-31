package com.linute.linute.MainContent.Global.Articles;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.net.Uri;
import android.os.Parcel;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.MainContent.DiscoverFragment.Post;
import com.linute.linute.MainContent.Global.GlobalChoiceItem;
import com.linute.linute.ParcelCopy;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.text.DateFormat;

/** Runs with Android's own org.json, because the one from Maven reads some values differently. */
@RunWith(AndroidJUnit4.class)
public class ArticleTest {

    private static final String COVER = "https://media.example.com/cover.jpg";
    private static final String DATE = "2026-11-28T12:00:00.000Z";

    /** Shaped like an item of GET /articles. */
    private static JSONObject json() throws JSONException {
        return new JSONObject()
                .put("id", "article").put("title", "Title").put("description", "Description")
                .put("author", "Author").put("date", DATE).put("source", "Example News").put("image", COVER)
                .put("content", new JSONArray()
                        .put(new JSONObject().put("type", 3).put("value", "Header"))
                        .put(new JSONObject().put("type", 11).put("value", "Link").put("attribution", "http://example.com")))
                .put("event", new JSONObject()
                        .put("id", "post").put("numberOfLikes", 2).put("numberOfComments", 1).put("isLiked", true)
                        .put("numberOfImpressions", 7).put("numberOfShares", 5));
    }

    private static Article without(String key) throws JSONException {
        JSONObject json = json();
        json.remove(key);
        return new Article(json);
    }

    private static void assertText(Article article) throws Exception {
        assertEquals("Title", article.title);
        assertEquals("Description", article.description);
        assertEquals(COVER, article.imageUrl);
        assertEquals("article", article.key);
        assertEquals(GlobalChoiceItem.TYPE_ARTICLE, article.type);
        assertEquals("Author", article.author);
        assertEquals(DateFormat.getDateInstance().format(Utils.getDateFormat().parse(DATE)), article.date);
        assertEquals("Example News", article.source);
        assertEquals("Example News", article.cardSubtitle());

        assertEquals(2, article.elements.size());
        assertEquals("Header", article.elements.get(0).content);
        assertEquals("Link", article.elements.get(1).content);

        assertEquals("post", article.getPostId());
        assertEquals("2", article.getNumberOfLikes());
        assertEquals(1, article.getNumberOfComments());
        assertTrue(article.isPostLiked());
    }

    @Test
    public void readsAServerAnswer() throws Exception {
        Article article = new Article(json());

        assertText(article);
        assertSame(ArticleLinkElement.class, article.elements.get(1).getClass());
        assertEquals(7, article.getNumberOfViews());
        assertEquals(5, article.getNumberOfShares());
        assertFalse("nothing reads or sets this one", article.mIsPostLiked);
    }

    @Test
    public void theCoverCanAlsoBeTheFirstPicture() throws Exception {
        JSONObject json = json().put("images", new JSONArray().put("first").put("second"));
        assertEquals("a cover goes first", COVER, new Article(json).imageUrl);

        assertEquals("first", new Article(json.put("image", "")).imageUrl);
        json.remove("image");
        assertEquals("first", new Article(json).imageUrl);
    }

    @Test
    public void anArticleCanHaveNoCover() throws Exception {
        assertNull(without("image").imageUrl);
        JSONObject json = json().put("image", "").put("images", new JSONArray());
        assertNull(new Article(json).imageUrl);
        assertThrows(JSONException.class, () -> new Article(json.put("images", "text")));
    }

    @Test
    public void theSourceIsOptional() throws Exception {
        assertEquals("", without("source").source);
        assertNull(without("source").cardSubtitle());

        Article blank = new Article(json().put("source", " "));
        assertEquals(" ", blank.source);
        assertNull(blank.cardSubtitle());
    }

    private static String link(Object showSource, String source) throws JSONException {
        Uri link = new Article(json().put("showSource", showSource).put("source", source)).sourceLink();
        return link == null ? null : link.toString();
    }

    @Test
    public void aTapCanOpenTheSource() throws Exception {
        assertEquals("https://example.com/news?id=1#top", link(true, "https://example.com/news?id=1#top"));
        assertEquals("http://example.com", link(true, "http://example.com"));
        assertEquals("Android only knows the small letters", "https://example.com/News", link(true, "HTTPS://example.com/News"));
    }

    @Test
    public void aTapOpensTheArticleUnlessTheServerSaysOtherwise() throws Exception {
        assertNull(link(false, "https://example.com"));
        assertNull(link(JSONObject.NULL, "https://example.com"));
        assertNull("an older server", new Article(json().put("source", "https://example.com")).sourceLink());
    }

    @Test
    public void onlyAWebAddressIsOpened() throws Exception {
        for (String source : new String[]{"", " ", "Example News", "example.com", "www.example.com", "//example.com",
                "https:", "https://", "https:///news", "https:example.com", "ftp://example.com", "tel:123",
                "file:///news", "market://details"}) {
            assertNull(source, link(true, source));
        }
        JSONObject json = json().put("showSource", true);
        json.remove("source");
        assertNull(new Article(json).sourceLink());
    }

    /** Oddity: Android reads a JSON null as the text "null". */
    @Test
    public void aNullIsReadAsText() throws Exception {
        JSONObject json = json();
        for (String key : new String[]{"title", "description", "author", "source", "image"}) json.put(key, JSONObject.NULL);
        Article article = new Article(json);

        assertEquals("null", article.title);
        assertEquals("null", article.description);
        assertEquals("null", article.author);
        assertEquals("null", article.source);
        assertEquals("null", article.cardSubtitle());
        assertEquals("null", article.imageUrl);
    }

    @Test
    public void aDateThatCannotBeReadIsEmpty() throws Exception {
        assertEquals("", new Article(json().put("date", "yesterday")).date);
        assertEquals("", new Article(json().put("date", JSONObject.NULL)).date);
    }

    @Test
    public void needsTheRest() throws Exception {
        for (String key : new String[]{"id", "title", "description", "content", "event", "author", "date"}) {
            assertThrows(key, JSONException.class, () -> without(key));
        }
        for (String key : new String[]{"id", "numberOfLikes", "numberOfComments", "isLiked", "numberOfImpressions",
                "numberOfShares"}) {
            JSONObject json = json();
            json.getJSONObject("event").remove(key);
            assertThrows(key, JSONException.class, () -> new Article(json));
        }
        assertThrows(JSONException.class, () -> new Article(json().put("content", new JSONArray().put("text"))));
    }

    /** The comment page gets this post, so what changes there shows on the article too. */
    @Test
    public void likesAndCommentsAreKeptInThePost() throws Exception {
        Article article = new Article(json());
        Post post = article.getPost();
        assertEquals("post", post.getId());

        article.incrementLikes();
        article.incrementLikes();
        article.decrementLikes();
        article.setPostLiked(false);
        assertEquals("3", article.getNumberOfLikes());
        assertEquals("3", post.getNumLike());
        assertFalse(post.isPostLiked());

        assertTrue(article.hasComments());
        article.setNumberOfComments(0);
        assertFalse(article.hasComments());
        assertEquals(0, post.getNumOfComments());

        post.setNumOfComments(4);
        post.setPostLiked(true);
        assertEquals(4, article.getNumberOfComments());
        assertTrue(article.isPostLiked());
        assertSame(post, article.getPost());
    }

    @Test
    public void viewsAndSharesCanChange() throws Exception {
        Article article = new Article(json());

        article.setNumberOfViews(8);
        article.setNumberOfShares(9);

        assertEquals(8, article.getNumberOfViews());
        assertEquals(9, article.getNumberOfShares());
    }

    /** Oddity: a link comes back as plain text. No screen shows an article after this. */
    @Test
    public void survivesAParcel() throws Exception {
        Article copy = ParcelCopy.of(new Article(json()));

        assertText(copy);
        assertFalse(copy.showSource);
        assertTrue(ParcelCopy.<Article>of(new Article(json().put("showSource", true))).showSource);
        assertEquals(7, copy.getNumberOfViews());
        assertEquals(5, copy.getNumberOfShares());
        assertSame(ArticleElement.class, copy.elements.get(1).getClass());
        assertEquals(2, Article.CREATOR.newArray(2).length);
    }

    @Test
    public void writesEveryValueInThisOrder() throws Exception {
        Article article = new Article(json().put("showSource", true));
        Parcel parcel = Parcel.obtain();
        article.writeToParcel(parcel, 0);
        parcel.setDataPosition(0);

        GlobalChoiceItem.CREATOR.createFromParcel(parcel);
        assertEquals("post", ((Post) parcel.readParcelable(Post.class.getClassLoader())).getId());
        assertEquals(2, parcel.readArrayList(ArticleElement.class.getClassLoader()).size());
        assertEquals("Author", parcel.readString());
        assertEquals(article.date, parcel.readString());
        assertEquals("Example News", parcel.readString());
        assertEquals(7, parcel.readInt());
        assertEquals(5, parcel.readInt());
        assertEquals("showSource", 1, parcel.readInt());
        assertEquals(0, parcel.dataAvail());
        parcel.recycle();
    }
}
