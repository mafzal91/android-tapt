package com.linute.linute.MainContent.FeedDetailFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.ParcelCopy;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Date;

/** Runs with Android's own org.json, because the one from Maven reads some values differently. */
@RunWith(AndroidJUnit4.class)
public class CommentTest {

    private static final long DAY = 24 * 60 * 60 * 1000L;

    private static JSONObject json() throws JSONException {
        return new JSONObject()
                .put("id", "c1").put("text", "hi @JoDoe").put("privacy", 0).put("anonymousImage", "mask.jpg")
                .put("isPrivacyChanged", true).put("numberOfLikes", 3).put("isLiked", true)
                .put("date", Utils.getDateFormat().format(new Date(System.currentTimeMillis() - 3 * DAY - DAY / 2)))
                .put("images", new JSONArray().put("one.jpg").put("two.jpg"))
                .put("userMentions", new JSONArray()
                        .put(new JSONObject().put("fullName", "Jo Doe").put("id", "u1"))
                        .put(new JSONObject().put("fullName", "Sam O'Neil").put("id", "u2")))
                .put("owner", new JSONObject().put("id", "u3").put("fullName", "Kim Poe").put("profileImage", "kim.jpg"));
    }

    private static Comment without(String key) throws JSONException {
        JSONObject json = json();
        json.remove(key);
        return new Comment(json);
    }

    @Test
    public void readsAServerAnswer() throws Exception {
        Comment comment = new Comment(json());

        assertEquals("c1", comment.getCommentPostId());
        assertEquals("hi @JoDoe", comment.getCommentPostText());
        assertFalse(comment.isAnon());
        assertEquals("mask.jpg", comment.getAnonImage());
        assertTrue(comment.hasPrivacyChanged);
        assertEquals(3, comment.getNumberOfLikes());
        assertTrue(comment.isLiked());
        assertEquals("3d", comment.getDateString());
        assertEquals("u3", comment.getCommentUserId());
        assertEquals("Kim Poe", comment.getCommentUserName());
        assertEquals("kim.jpg", comment.getCommentUserProfileImage());

        assertEquals(2, comment.getMentionedPeople().size());
        assertEquals("u1", comment.getMentionedPeople().get(0).getId());
        assertEquals("Sam O'Neil", comment.getMentionedPeople().get(1).getFullName());
    }

    @Test
    public void onlyPrivacyOneIsAnonymous() throws Exception {
        assertTrue(new Comment(json().put("privacy", 1)).isAnon());
        assertFalse(new Comment(json().put("privacy", 2)).isAnon());
    }

    @Test
    public void theFirstPictureMakesItAPictureComment() throws Exception {
        Comment picture = new Comment(json());
        assertEquals("one.jpg", picture.getImageUrl());
        assertEquals(Comment.COMMENT_IMAGE, picture.getType());

        Comment text = new Comment(json().put("images", new JSONArray()));
        assertNull(text.getImageUrl());
        assertEquals(Comment.COMMENT_TEXT, text.getType());

        assertEquals(0, Comment.COMMENT_TEXT);
        assertEquals(1, Comment.COMMENT_IMAGE);
    }

    /** The server leaves the owner of an anonymous comment empty. A partly filled one counts as empty. */
    @Test
    public void withoutACompleteOwnerThereIsNoOwner() throws Exception {
        assertNoOwner(without("owner"));
        assertNoOwner(new Comment(json().put("owner", JSONObject.NULL)));
        for (String key : new String[]{"id", "fullName", "profileImage"}) {
            JSONObject json = json();
            json.getJSONObject("owner").remove(key);
            assertNoOwner(new Comment(json));
        }
    }

    private static void assertNoOwner(Comment comment) {
        assertNull(comment.getCommentUserId());
        assertEquals("", comment.getCommentUserName());
        assertEquals("", comment.getCommentUserProfileImage());
    }

    @Test
    public void likesCountOnlyTogether() throws Exception {
        for (String key : new String[]{"numberOfLikes", "isLiked"}) {
            Comment comment = without(key);
            assertEquals(key, 0, comment.getNumberOfLikes());
            assertFalse(key, comment.isLiked());
        }
    }

    @Test
    public void anUnreadableDateShowsNothing() throws Exception {
        assertEquals("", without("date").getDateString());
        assertEquals("", new Comment(json().put("date", "yesterday")).getDateString());
    }

    @Test
    public void thePrivacyChangeIsOptional() throws Exception {
        assertFalse(without("isPrivacyChanged").hasPrivacyChanged);
        assertFalse(new Comment(json().put("isPrivacyChanged", false)).hasPrivacyChanged);
    }

    @Test
    public void needsTheRest() throws Exception {
        for (String key : new String[]{"id", "text", "privacy", "anonymousImage", "images", "userMentions"}) {
            assertThrows(key, JSONException.class, () -> without(key));
        }
        for (String key : new String[]{"id", "fullName"}) {
            JSONObject json = json();
            json.getJSONArray("userMentions").getJSONObject(0).remove(key);
            assertThrows(key, JSONException.class, () -> new Comment(json));
        }
    }

    @Test
    public void likeAndUnlike() throws Exception {
        Comment comment = new Comment(json());

        assertFalse(comment.toggleLiked());
        assertFalse(comment.isLiked());
        assertEquals(2, comment.decrementLikes());
        assertEquals(2, comment.getNumberOfLikes());

        assertTrue(comment.toggleLiked());
        assertTrue(comment.isLiked());
        assertEquals(3, comment.incrementLikes());
        assertEquals(3, comment.getNumberOfLikes());
    }

    /** What the screen does when somebody hides or shows their name. */
    @Test
    public void theMaskCanChange() throws Exception {
        Comment comment = new Comment(json());

        comment.setIsAnon(true);
        comment.setAnonImage("new.jpg");
        comment.hasPrivacyChanged = false;

        assertTrue(comment.isAnon());
        assertEquals("new.jpg", comment.getAnonImage());
        assertFalse(comment.hasPrivacyChanged);
    }

    @Test
    public void anEmptyOne() {
        Comment comment = new Comment();

        assertEquals("", comment.getCommentUserId());
        assertEquals("", comment.getCommentUserProfileImage());
        assertEquals("", comment.getCommentUserName());
        assertEquals("", comment.getCommentPostText());
        assertEquals("", comment.getCommentPostId());
        assertEquals("", comment.getAnonImage());
        assertEquals("", comment.getDateString());
        assertNull(comment.getImageUrl());
        assertEquals(Comment.COMMENT_TEXT, comment.getType());
        assertEquals(0, comment.getNumberOfLikes());
        assertFalse(comment.isLiked());
        assertFalse(comment.isAnon());
        assertFalse(comment.hasPrivacyChanged);
        assertTrue(comment.getMentionedPeople().isEmpty());
    }

    @Test
    public void survivesAParcel() throws Exception {
        Comment copy = ParcelCopy.of(new Comment(json()));

        assertEquals("u3", copy.getCommentUserId());
        assertEquals("kim.jpg", copy.getCommentUserProfileImage());
        assertEquals("Kim Poe", copy.getCommentUserName());
        assertEquals("hi @JoDoe", copy.getCommentPostText());
        assertEquals("c1", copy.getCommentPostId());
        assertEquals("3d", copy.getDateString());
        assertFalse(copy.isAnon());
        assertTrue(copy.isLiked());
        assertEquals("mask.jpg", copy.getAnonImage());
        assertEquals(3, copy.getNumberOfLikes());
        assertEquals("one.jpg", copy.getImageUrl());
        assertEquals(Comment.COMMENT_IMAGE, copy.getType());
        assertTrue(copy.hasPrivacyChanged);
        assertEquals(2, Comment.CREATOR.newArray(2).length);
    }

    @Test
    public void anAnonymousTextSurvivesAParcel() throws Exception {
        JSONObject json = json().put("privacy", 1).put("isLiked", false).put("isPrivacyChanged", false)
                .put("images", new JSONArray());
        json.remove("owner");

        Comment copy = ParcelCopy.of(new Comment(json));

        assertNull(copy.getCommentUserId());
        assertTrue(copy.isAnon());
        assertFalse(copy.isLiked());
        assertFalse(copy.hasPrivacyChanged);
        assertNull(copy.getImageUrl());
        assertEquals(Comment.COMMENT_TEXT, copy.getType());
    }

    /** Oddity: the mentioned people are not written, so a copy has no list at all, not an empty one. */
    @Test
    public void aParcelLosesTheMentionedPeople() throws Exception {
        Comment comment = new Comment(json());
        assertNotNull(comment.getMentionedPeople());
        assertNull(ParcelCopy.<Comment>of(comment).getMentionedPeople());
    }

    /** The comment text holds the name this way. Other letters than a to z are left out there, too. */
    @Test
    public void aMentionIsTheNameWithoutSpacesAndSigns() {
        assertEquals("@SamONeil", mention("Sam O'Neil"));
        assertEquals("@JosMller", mention("José Müller 2"));
        assertEquals("@", mention("李"));
    }

    private static String mention(String fullName) {
        return new Comment.MentionedPersonLight(fullName, "id").getFormattedFullName();
    }
}
