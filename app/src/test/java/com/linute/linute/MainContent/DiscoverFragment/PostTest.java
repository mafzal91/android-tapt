package com.linute.linute.MainContent.DiscoverFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.MainContent.FeedDetailFragment.Comment;
import com.linute.linute.ParcelCopy;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Date;
import java.util.List;

/**
 * A server answer is read in two ways: into a new post, and into one that is already there. The two
 * are not the same, so most tests do both. Runs with Android's own org.json, because the one from
 * Maven reads some values differently.
 */
@RunWith(AndroidJUnit4.class)
public class PostTest {

    private static final long DAY = 24 * 60 * 60 * 1000L;

    private static JSONObject json() throws JSONException {
        return new JSONObject()
                .put("id", "p1").put("type", Post.POST_TYPE_VIDEO).put("title", "Hello").put("privacy", 0)
                .put("images", new JSONArray().put("one.jpg").put("two.jpg"))
                .put("videos", new JSONArray().put("one.mp4").put("two.mp4"))
                .put("date", Utils.getDateFormat().format(new Date(System.currentTimeMillis() - 3 * DAY - DAY / 2)))
                .put("owner", new JSONObject().put("id", "u1").put("fullName", "Jo Doe").put("profileImage", "jo.jpg"))
                .put("college", new JSONObject().put("name", "Test College"))
                .put("anonymousImage", "mask.jpg").put("isAnonymousCommentsDisabled", true)
                .put("numberOfLikes", 3).put("numberOfComments", 4).put("isLiked", true)
                .put("imageSizes", new JSONObject().put("width", 30).put("height", 20))
                .put("isHidden", true).put("isMuted", true).put("isDeleted", true).put("isPrivacyChanged", true)
                .put("preloaders", new JSONArray().put("abc").put("def"))
                .put("comments", new JSONArray().put(comment("c1")).put(comment("c2")));
    }

    private static JSONObject comment(String id) throws JSONException {
        return new JSONObject().put("id", id).put("text", id).put("privacy", 0).put("date", "")
                .put("anonymousImage", "").put("userMentions", new JSONArray()).put("images", new JSONArray())
                .put("owner", new JSONObject().put("id", "me").put("fullName", "Me").put("profileImage", ""));
    }

    private static JSONObject without(String... keys) throws JSONException {
        JSONObject json = json();
        for (String key : keys) json.remove(key);
        return json;
    }

    private static Post updated(JSONObject json) throws JSONException {
        Post post = new Post();
        post.updateInfo(json);
        return post;
    }

    private static List<Post> bothWays(JSONObject json) throws JSONException {
        return List.of(new Post(json), updated(json));
    }

    private static void assertCannotBeRead(JSONObject json) {
        assertThrows(JSONException.class, () -> new Post(json));
        assertThrows(JSONException.class, () -> updated(json));
    }

    @Test
    public void readsAServerAnswer() throws Exception {
        for (Post post : bothWays(json())) {
            assertEquals("p1", post.getId());
            assertEquals(2, post.getType());
            assertEquals("Hello", post.getTitle());
            assertEquals(0, post.getPrivacy());
            assertEquals(Utils.getEventImageURL("one.jpg"), post.getImage());
            assertTrue(post.isImagePost());
            assertEquals(Utils.getVideoURL("one.mp4"), post.getVideoUrl());
            assertTrue(post.isVideoPost());
            assertEquals("3d", post.getPostTime());
            assertEquals("u1", post.getUserId());
            assertEquals("Jo Doe", post.getUserName());
            assertEquals(Utils.getImageUrlOfUser("jo.jpg"), post.getUserImage());
            assertEquals("Test College", post.getCollegeName());
            assertEquals(Utils.getAnonImageUrl("mask.jpg"), post.getAnonImage());
            assertTrue(post.isCommentAnonDisabled());
            assertEquals("3", post.getNumLike());
            assertEquals(4, post.getNumOfComments());
            assertTrue(post.isPostLiked());
            assertEquals(30, post.getImageSize().width);
            assertEquals(20, post.getImageSize().height);
            assertTrue(post.isPostHidden());
            assertTrue(post.isPostMuted());
            assertTrue(post.isDeleted());
        }
    }

    /** Oddity: an update leaves these as they were. */
    @Test
    public void onlyANewPostReadsThese() throws Exception {
        Post post = new Post(json());
        assertTrue(post.isPrivacyChanged());
        assertEquals("abc", post.imageBase64);
        assertEquals(2, post.getComments().size());
        assertEquals("c1", ((Comment) post.getComments().get(0)).getCommentPostId());
        assertEquals("c2", ((Comment) post.getComments().get(1)).getCommentPostId());

        Post other = updated(json());
        assertFalse(other.isPrivacyChanged());
        assertNull(other.imageBase64);
        assertTrue(other.getComments().isEmpty());

        post.updateInfo(without("isPrivacyChanged", "preloaders", "comments"));
        assertTrue(post.isPrivacyChanged());
        assertEquals("abc", post.imageBase64);
        assertEquals(2, post.getComments().size());
    }

    @Test
    public void whatItNeeds() throws Exception {
        for (String key : new String[]{"id", "type", "images", "videos", "date", "owner", "title", "privacy",
                "isAnonymousCommentsDisabled", "anonymousImage"}) {
            assertCannotBeRead(without(key));
        }
    }

    @Test
    public void theRestCanBeMissing() throws Exception {
        for (Post post : bothWays(without("college", "numberOfLikes", "numberOfComments", "isLiked", "imageSizes",
                "isHidden", "isMuted", "isDeleted", "isPrivacyChanged", "preloaders", "comments"))) {
            assertEquals("", post.getCollegeName());
            assertEquals("0", post.getNumLike());
            assertEquals(0, post.getNumOfComments());
            assertFalse(post.isPostLiked());
            assertNull(post.getImageSize());
            assertFalse(post.isPostHidden());
            assertFalse(post.isPostMuted());
            assertFalse(post.isDeleted());
            assertFalse(post.isPrivacyChanged());
            assertNull(post.imageBase64);
            assertTrue(post.getComments().isEmpty());
        }
    }

    /** Oddity: Android reads a JSON null as the text "null". */
    @Test
    public void aNullIsReadAsText() throws Exception {
        for (Post post : bothWays(json().put("id", JSONObject.NULL).put("title", JSONObject.NULL)
                .put("anonymousImage", JSONObject.NULL).put("images", new JSONArray().put(JSONObject.NULL))
                .put("videos", new JSONArray().put(JSONObject.NULL))
                .put("college", new JSONObject().put("name", JSONObject.NULL))
                .put("owner", new JSONObject().put("id", JSONObject.NULL).put("fullName", JSONObject.NULL)
                        .put("profileImage", JSONObject.NULL)))) {
            assertEquals("null", post.getId());
            assertEquals("null", post.getTitle());
            assertEquals(Utils.getAnonImageUrl("null"), post.getAnonImage());
            assertEquals(Utils.getEventImageURL("null"), post.getImage());
            assertEquals(Utils.getVideoURL("null"), post.getVideoUrl());
            assertEquals("null", post.getCollegeName());
            assertEquals("null", post.getUserId());
            assertEquals("null", post.getUserName());
            assertEquals(Utils.getImageUrlOfUser("null"), post.getUserImage());
        }
        assertEquals("null", new Post(json().put("preloaders", new JSONArray().put(JSONObject.NULL))).imageBase64);
    }

    @Test
    public void aNullThatIsNoTextIsMissing() throws Exception {
        for (String key : new String[]{"type", "images", "videos", "privacy", "isAnonymousCommentsDisabled"}) {
            assertCannotBeRead(json().put(key, JSONObject.NULL));
        }
        for (Post post : bothWays(json().put("college", JSONObject.NULL).put("imageSizes", JSONObject.NULL)
                .put("isLiked", JSONObject.NULL).put("isHidden", JSONObject.NULL).put("isMuted", JSONObject.NULL)
                .put("isDeleted", JSONObject.NULL).put("date", JSONObject.NULL).put("comments", JSONObject.NULL))) {
            assertEquals("", post.getCollegeName());
            assertNull(post.getImageSize());
            assertEquals("0", post.getNumLike());
            assertFalse(post.isPostHidden());
            assertFalse(post.isPostMuted());
            assertFalse(post.isDeleted());
            assertEquals("", post.getPostTime());
            assertTrue(post.getComments().isEmpty());
        }
    }

    /** Some answers have only the owner's id. */
    @Test
    public void theOwnerCanBeAnId() throws Exception {
        for (Post post : bothWays(json().put("owner", "u2"))) {
            assertEquals("u2", post.getUserId());
            assertEquals("", post.getUserName());
            assertEquals("", post.getUserImage());
        }
        for (Post post : bothWays(json().put("owner", JSONObject.NULL))) assertEquals("null", post.getUserId());
    }

    /** The server sends an empty owner for somebody else's anonymous post. Oddity: the id is then the text "{}". */
    @Test
    public void anEmptyOwnerIsNobody() throws Exception {
        for (Post post : bothWays(json().put("privacy", 1).put("owner", new JSONObject()))) {
            assertEquals("{}", post.getUserId());
            assertEquals("Anonymous", post.getUserName());
            assertEquals(Utils.getAnonImageUrl("mask.jpg"), post.getUserImage());

            post.setPostPrivacy(0);
            assertEquals("", post.getUserName());
            assertEquals("", post.getUserImage());
        }
    }

    /** Oddity: then the id is the whole owner as text. */
    @Test
    public void anOwnerWithoutANameOrPictureIsNotRead() throws Exception {
        for (String key : new String[]{"id", "fullName", "profileImage"}) {
            JSONObject json = json();
            json.getJSONObject("owner").remove(key);
            for (Post post : bothWays(json)) {
                assertEquals(json.getString("owner"), post.getUserId());
                assertEquals("", post.getUserName());
                assertEquals("", post.getUserImage());
            }
        }
    }

    /** My own anonymous post still has me, so I can take the mask off. */
    @Test
    public void onlyPrivacyOneHidesTheOwner() throws Exception {
        for (Post post : bothWays(json().put("privacy", 1))) {
            assertEquals("Anonymous", post.getUserName());
            assertEquals(Utils.getAnonImageUrl("mask.jpg"), post.getUserImage());
            assertEquals("u1", post.getUserId());

            post.setPostPrivacy(0);
            assertEquals("Jo Doe", post.getUserName());
            assertEquals(Utils.getImageUrlOfUser("jo.jpg"), post.getUserImage());
        }
        for (Post post : bothWays(json().put("privacy", 2))) assertEquals("Jo Doe", post.getUserName());
    }

    @Test
    public void withoutAMaskThereIsNoPicture() throws Exception {
        for (Post post : bothWays(json().put("privacy", 1).put("anonymousImage", ""))) {
            assertEquals("", post.getAnonImage());
            assertEquals("", post.getUserImage());
        }
    }

    /** Oddity: one count that is missing takes the others with it. */
    @Test
    public void theCountsAreReadTogether() throws Exception {
        for (String key : new String[]{"numberOfLikes", "numberOfComments", "isLiked"}) {
            for (Post post : List.of(new Post(without(key)), updatedAgain(without(key)))) {
                assertEquals(key, "0", post.getNumLike());
                assertEquals(key, 0, post.getNumOfComments());
                assertFalse(key, post.isPostLiked());
            }
        }
    }

    /** A post that had everything before. */
    private static Post updatedAgain(JSONObject json) throws JSONException {
        Post post = new Post(json());
        post.updateInfo(json);
        return post;
    }

    @Test
    public void aSizeNeedsBothSides() throws Exception {
        for (String key : new String[]{"width", "height"}) {
            JSONObject json = json();
            json.getJSONObject("imageSizes").remove(key);
            assertNull(new Post(json).getImageSize());
            assertNull(updatedAgain(json).getImageSize());
        }
    }

    @Test
    public void aDateItCannotReadIsNoDate() throws Exception {
        for (Post post : List.of(new Post(json().put("date", "yesterday")), updatedAgain(json().put("date", "yesterday")))) {
            assertEquals("", post.getPostTime());
        }
    }

    @Test
    public void onlyAVideoNeedsVideos() throws Exception {
        for (int type : new int[]{Post.POST_TYPE_STATUS, Post.POST_TYPE_IMAGE, 3, 4, 99}) {
            for (Post post : bothWays(without("videos").put("type", type))) {
                assertEquals(type, post.getType());
                assertEquals("", post.getVideoUrl());
                assertFalse(post.isVideoPost());
            }
            for (Post post : bothWays(json().put("type", type))) assertFalse(post.isVideoPost());
        }
    }

    @Test
    public void emptyListsHaveNoPicture() throws Exception {
        for (Post post : bothWays(json().put("images", new JSONArray()).put("videos", new JSONArray()))) {
            assertEquals("", post.getImage());
            assertFalse(post.isImagePost());
            assertEquals("", post.getVideoUrl());
            assertFalse(post.isVideoPost());
        }
        assertNull(new Post(json().put("preloaders", new JSONArray())).imageBase64);
    }

    /** Oddity: an update never takes a picture, video or college away. */
    @Test
    public void anUpdateKeepsWhatWasThere() throws Exception {
        Post post = updatedAgain(json().put("images", new JSONArray()).put("videos", new JSONArray())
                .put("college", new JSONObject().put("name", "Other College")));

        assertEquals(Utils.getEventImageURL("one.jpg"), post.getImage());
        assertEquals(Utils.getVideoURL("one.mp4"), post.getVideoUrl());
        assertEquals("Test College", post.getCollegeName());
    }

    @Test
    public void anUpdateFillsInTheCollege() throws Exception {
        Post empty = new Post(without("college"));
        empty.updateInfo(json());
        assertEquals("Test College", empty.getCollegeName());

        Post none = new Post("p1");
        none.updateInfo(json());
        assertEquals("Test College", none.getCollegeName());
    }

    /** Oddity: an update that fails has changed everything before the missing value. */
    @Test
    public void anUpdateThatFailsStopsHalfway() throws Exception {
        Post post = new Post(json());
        JSONObject json = without("title").put("id", "p2").put("type", 1).put("privacy", 1).put("numberOfLikes", 9)
                .put("images", new JSONArray().put("new.jpg")).put("date", "").put("owner", "u2");

        assertThrows(JSONException.class, () -> post.updateInfo(json));

        assertEquals("p2", post.getId());
        assertEquals(1, post.getType());
        assertEquals(Utils.getEventImageURL("new.jpg"), post.getImage());
        assertEquals("", post.getPostTime());
        assertEquals("u2", post.getUserId());
        assertEquals("Hello", post.getTitle());
        assertEquals(0, post.getPrivacy());
        assertEquals("3", post.getNumLike());
    }

    @Test
    public void onlyAListOfPreloadersIsRead() throws Exception {
        assertThrows(JSONException.class, () -> new Post(json().put("preloaders", "abc")));
        assertThrows(JSONException.class, () -> new Post(json().put("preloaders", JSONObject.NULL)));
    }

    @Test
    public void aCommentItCannotReadIsLeftOut() throws Exception {
        Post post = new Post(json().put("comments",
                new JSONArray().put(comment("c1")).put("text").put(new JSONObject()).put(comment("c2"))));

        assertEquals(2, post.getComments().size());
        assertEquals("c2", ((Comment) post.getComments().get(1)).getCommentPostId());
        assertTrue(new Post(json().put("comments", "none")).getComments().isEmpty());
    }

    @Test
    public void theScreensChangeTheComments() throws Exception {
        Post post = new Post(json());
        assertSame(post.getComments(), post.getComments());
        post.getComments().clear();
        post.getComments().add("anything");
        assertEquals("anything", post.getComments().getFirst());
    }

    @Test
    public void anEmptyPost() {
        Post post = new Post();
        assertNull(post.getId());
        assertFalse(post.isCommentAnonDisabled());
        assertHasNothing(post);
    }

    @Test
    public void aPostWithOnlyAnId() {
        Post post = new Post("p1");
        assertEquals("p1", post.getId());
        assertTrue(post.isCommentAnonDisabled());
        assertHasNothing(post);
    }

    private static void assertHasNothing(Post post) {
        assertEquals("", post.getImage());
        assertFalse(post.isImagePost());
        assertEquals("", post.getVideoUrl());
        assertFalse(post.isVideoPost());
        assertNull(post.getUserId());
        assertNull(post.getUserName());
        assertNull(post.getUserImage());
        assertNull(post.getTitle());
        assertNull(post.getAnonImage());
        assertNull(post.getCollegeName());
        assertNull(post.getImageSize());
        assertNull(post.imageBase64);
        assertEquals("", post.getPostTime());
        assertEquals("0", post.getNumLike());
        assertEquals(0, post.getNumOfComments());
        assertEquals(0, post.getType());
        assertEquals(0, post.getPrivacy());
        assertFalse(post.isPostLiked());
        assertFalse(post.isPostHidden());
        assertFalse(post.isPostMuted());
        assertFalse(post.isDeleted());
        assertFalse(post.isPrivacyChanged());
        assertTrue(post.getComments().isEmpty());
    }

    @Test
    public void aPostMadeFromAPicture() {
        Post post = new Post("picture", "p1", "u1", "Jo Doe");
        assertEquals("picture", post.getImage());
        assertTrue(post.isImagePost());
        assertEquals("p1", post.getId());
        assertEquals("u1", post.getUserId());
        assertEquals("Jo Doe", post.getUserName());
        assertTrue(post.isCommentAnonDisabled());
        assertEquals("", post.getUserImage());
        assertEquals("", post.getTitle());
        assertEquals("", post.getAnonImage());
        assertEquals("", post.getCollegeName());
        assertEquals("", post.getVideoUrl());
        assertEquals("", post.getPostTime());
        assertEquals("a status all the same", Post.POST_TYPE_STATUS, post.getType());
        assertNull("a notification has no name", new Post("", "p1", null, null).getUserName());
        assertNull(new Post("", "p1", null, null).getUserId());
    }

    @Test
    public void whatTheScreensSet() throws Exception {
        Post post = new Post(json());
        post.setNumLike(7);
        assertEquals("7", post.getNumLike());
        post.incrementLikes();
        post.incrementLikes();
        post.decrementLikes();
        assertEquals("8", post.getNumLike());
        post.setNumLike(0);
        post.decrementLikes();
        assertEquals("-1", post.getNumLike());

        post.setNumOfComments(9);
        assertEquals(9, post.getNumOfComments());
        post.setPostLiked(false);
        assertFalse(post.isPostLiked());
        post.setPostHidden(false);
        assertFalse(post.isPostHidden());
        assertTrue(post.isPostMuted());
        post.setPostMuted(false);
        assertFalse(post.isPostMuted());
        post.setPrivacyChanged(false);
        assertFalse(post.isPrivacyChanged());
        post.setTitle("new title");
        assertEquals("new title", post.getTitle());
        post.setUserId("u2");
        assertEquals("u2", post.getUserId());
        post.setType(1);
        assertEquals(1, post.getType());
        post.imageBase64 = "ghi";
        assertEquals("ghi", post.imageBase64);

        post.setProfileImage("one");
        assertEquals("one", post.getUserImage());
        post.setUserImage("two");
        assertEquals("two", post.getUserImage());
        post.setAnonImage("mask");
        assertEquals("two", post.getUserImage());
        post.setPostPrivacy(1);
        assertEquals("mask", post.getUserImage());
        post.setUserImage("three");
        assertEquals("mask", post.getUserImage());
        post.setPostPrivacy(0);
        assertEquals("three", post.getUserImage());

        post.setImage("");
        assertFalse(post.isImagePost());
        post.setImage(null);
        assertNull(post.getImage());
        assertFalse(post.isImagePost());
    }

    @Test
    public void theIdMakesItTheSamePost() throws Exception {
        Post post = new Post(json());
        assertEquals(post, new Post("p1"));
        assertEquals(post.hashCode(), new Post("p1").hashCode());
        assertEquals("p1".hashCode(), post.hashCode());
        assertNotEquals(post, new Post("p2"));
        assertNotEquals(post, new BaseFeedItem("p1"));
        assertNotEquals(post, null);
    }

    /** Oddity: a post without an id can't be compared, or kept in a set. */
    @Test
    public void withoutAnIdItCrashes() {
        assertThrows(NullPointerException.class, () -> new Post().hashCode());
        assertThrows(NullPointerException.class, () -> new Post().equals(new Post()));
        assertThrows(NullPointerException.class, () -> new Post("p1").equals(new Post()));
        assertFalse(new Post().equals(new Post("p1")));
        assertFalse(new Post().equals("p1"));
    }

    @Test
    public void saysWhatItIs() throws Exception {
        assertEquals("Content: Image - Hello", new Post(json()).toString());
        assertEquals("Hello", new Post(json().put("images", new JSONArray())).toString());
        assertEquals("null", "" + new Post("p1"));
        assertThrows(NullPointerException.class, () -> new Post(null, "p1", "u1", "Jo Doe").toString());
    }

    @Test
    public void survivesAParcel() throws Exception {
        Post post = new Post(json());
        Post copy = ParcelCopy.of(post);

        assertEquals("p1", copy.getId());
        assertEquals(2, copy.getType());
        assertEquals("Hello", copy.getTitle());
        assertEquals(post.getImage(), copy.getImage());
        assertEquals(post.getVideoUrl(), copy.getVideoUrl());
        assertEquals("3d", copy.getPostTime());
        assertEquals("u1", copy.getUserId());
        assertEquals("Jo Doe", copy.getUserName());
        assertEquals(post.getUserImage(), copy.getUserImage());
        assertEquals("Test College", copy.getCollegeName());
        assertEquals(post.getAnonImage(), copy.getAnonImage());
        assertEquals("3", copy.getNumLike());
        assertEquals(4, copy.getNumOfComments());
        assertTrue(copy.isPostLiked());
        assertEquals(30, copy.getImageSize().width);
        assertEquals(20, copy.getImageSize().height);
        assertTrue(copy.isDeleted());
        assertTrue(copy.isPrivacyChanged());
        assertEquals("abc", copy.imageBase64);
        assertEquals(2, Post.CREATOR.newArray(2).length);
    }

    @Test
    public void eachSwitchHasItsOwnPlaceInTheParcel() throws Exception {
        Post liked = ParcelCopy.of(new Post(without("isDeleted", "isPrivacyChanged")));
        assertTrue(liked.isPostLiked());
        assertFalse(liked.isDeleted());
        assertFalse(liked.isPrivacyChanged());

        Post deleted = ParcelCopy.of(new Post(without("isPrivacyChanged").put("isLiked", false)));
        assertFalse(deleted.isPostLiked());
        assertTrue(deleted.isDeleted());
        assertFalse(deleted.isPrivacyChanged());
    }

    /** Oddity: these are forgotten when Android restores a screen. */
    @Test
    public void whatAParcelLoses() throws Exception {
        Post copy = ParcelCopy.of(new Post(json()));
        assertFalse(copy.isPostHidden());
        assertFalse(copy.isPostMuted());
        assertFalse(copy.isCommentAnonDisabled());
        assertTrue(copy.getComments().isEmpty());
    }

    @Test
    public void myAnonymousPostSurvivesAParcel() throws Exception {
        Post copy = ParcelCopy.of(new Post(json().put("privacy", 1)));
        assertEquals("Anonymous", copy.getUserName());
        assertEquals(Utils.getAnonImageUrl("mask.jpg"), copy.getUserImage());
        copy.setPostPrivacy(0);
        assertEquals("Jo Doe", copy.getUserName());
        assertEquals(Utils.getImageUrlOfUser("jo.jpg"), copy.getUserImage());
    }

    @Test
    public void anEmptyPostSurvivesAParcel() {
        Post copy = ParcelCopy.of(new Post());
        assertNull(copy.getId());
        assertHasNothing(copy);
    }

    @Test
    public void typeNumbersStayTheSame() {
        assertEquals(0, Post.POST_TYPE_STATUS);
        assertEquals(1, Post.POST_TYPE_IMAGE);
        assertEquals(2, Post.POST_TYPE_VIDEO);
    }
}
