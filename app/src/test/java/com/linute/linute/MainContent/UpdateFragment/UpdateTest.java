package com.linute.linute.MainContent.UpdateFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.MainContent.UpdateFragment.Update.UpdateType;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.LinkedHashMap;
import java.util.Map;

/** Runs with Android's own org.json, because the one from Maven reads some values differently. */
@RunWith(AndroidJUnit4.class)
public class UpdateTest {

    private static final String DATE = "2026-11-29T03:14:55.054Z";

    private static final Map<String, UpdateType> ACTIONS = new LinkedHashMap<>();

    static {
        ACTIONS.put("liked status", UpdateType.LIKED_STATUS);
        ACTIONS.put("liked photo", UpdateType.LIKED_PHOTO);
        ACTIONS.put("liked video", UpdateType.LIKED_VIDEO);
        ACTIONS.put("commented status", UpdateType.COMMENTED_STATUS);
        ACTIONS.put("commented photo", UpdateType.COMMENTED_PHOTO);
        ACTIONS.put("commented video", UpdateType.COMMENTED_VIDEO);
        ACTIONS.put("follower", UpdateType.FOLLOWER);
        ACTIONS.put("mentioned", UpdateType.MENTIONED);
        ACTIONS.put("friend joined", UpdateType.FRIEND_JOINED);
        ACTIONS.put("friend posted status", UpdateType.FRIEND_POSTED_STATUS);
        ACTIONS.put("friend posted photo", UpdateType.FRIEND_POSTED_PHOTO);
        ACTIONS.put("friend posted video", UpdateType.FRIEND_POSTED_VIDEO);
        ACTIONS.put("also commented status", UpdateType.AlSO_COMMENTED_STATUS);
        ACTIONS.put("also commented photo", UpdateType.ALSO_COMMENTED_IMAGE);
        ACTIONS.put("also commented video", UpdateType.ALSO_COMMENTED_VIDEO);
        ACTIONS.put("liked comment", UpdateType.LIKED_COMMENT);
        ACTIONS.put("something new", UpdateType.UNDEFINED);
        ACTIONS.put("Liked Status", UpdateType.UNDEFINED);
        ACTIONS.put("", UpdateType.UNDEFINED);
    }

    private static JSONObject person(String id) throws JSONException {
        return new JSONObject().put("id", id).put("fullName", "Name of " + id).put("profileImage", id + ".jpg");
    }

    private static JSONObject json(String action) throws JSONException {
        return new JSONObject()
                .put("id", "action").put("action", action).put("date", DATE)
                .put("isRead", true).put("isViewed", true).put("privacy", 1).put("anonymousImage", "mask.png")
                .put("text", "did something")
                .put("user", person("user")).put("owner", person("owner"))
                .put("friend", new JSONObject().put("followedBack", false))
                .put("event", new JSONObject()
                        .put("id", "post").put("type", 1).put("title", "Post").put("date", DATE).put("privacy", 0)
                        .put("isAnonymousCommentsDisabled", false).put("anonymousImage", "")
                        .put("images", new JSONArray().put("post.png")).put("videos", new JSONArray())
                        .put("owner", person("writer")));
    }

    @Test
    public void readsAnUpdateAboutAPost() throws Exception {
        Update update = new Update(json("liked photo"));

        assertSame(UpdateType.LIKED_PHOTO, update.getUpdateType());
        assertEquals("action", update.getActionID());
        assertEquals("Oddity: the text starts with a space", " did something", update.getDescription());
        assertEquals(Utils.getDateFormat().parse(DATE).getTime(), update.getActionTime());
        assertTrue(update.isRead());
        assertTrue(update.isViewed());
        assertTrue(update.isAnon());
        assertEquals("mask.png", update.getAnonImage());

        assertEquals("user", update.getUserId());
        assertEquals("Name of user", update.getUserFullName());
        assertEquals("user.jpg", update.getUserProfileImageName());

        assertEquals("post", update.getPost().getId());
        assertEquals("post", update.getEventID());
        assertEquals("writer", update.getEventUserId());
        assertTrue(update.isPicturePost());
        assertEquals(update.getPost().getImage(), update.getEventImageName());
        assertTrue(update.getEventImageName().endsWith("post.png"));

        assertNull(update.getFriendshipID());
        assertFalse(update.getFollowedBack());
    }

    @Test
    public void knowsTheseActions() throws Exception {
        for (Map.Entry<String, UpdateType> action : ACTIONS.entrySet()) {
            UpdateType type = action.getValue();
            Update update = new Update(json(action.getKey()));
            boolean isFriend = type == UpdateType.FOLLOWER || type == UpdateType.FRIEND_JOINED;
            boolean isEvent = !isFriend && type != UpdateType.UNDEFINED;

            assertSame(action.getKey(), type, update.getUpdateType());
            assertEquals(action.getKey(), isFriend, update.hasFriendShipInformation());
            assertEquals(action.getKey(), isEvent, update.hasEventInformation());
            assertEquals(action.getKey(), isEvent, update.getPost() != null);
            assertEquals(action.getKey(), isFriend ? "action" : null, update.getFriendshipID());
        }
        assertEquals("every type is in the table", UpdateType.values().length, ACTIONS.size() - 2);
    }

    /** Oddity: without a post these crash. The screens ask hasEventInformation() first. */
    @Test
    public void anUpdateAboutAPersonHasNoPost() throws Exception {
        Update update = new Update(json("follower"));

        assertNull(update.getPost());
        assertThrows(NullPointerException.class, update::getEventID);
        assertThrows(NullPointerException.class, update::getEventUserId);
        assertThrows(NullPointerException.class, update::getEventImageName);
        assertThrows(NullPointerException.class, update::isPicturePost);
    }

    @Test
    public void followingBack() throws Exception {
        Update update = new Update(json("follower"));
        assertFalse(update.getFollowedBack());
        assertEquals("the id of the update, not of the friendship", "action", update.getFriendshipID());

        update.setFollowedBack(true);
        assertTrue(update.getFollowedBack());

        JSONObject json = json("friend joined");
        json.getJSONObject("friend").put("followedBack", true);
        assertTrue(new Update(json).getFollowedBack());
    }

    /** Then the button to follow back stays hidden. */
    @Test
    public void withoutTheFriendshipItCountsAsFollowedBack() throws Exception {
        JSONObject noFriend = json("follower");
        noFriend.remove("friend");
        JSONObject noAnswer = json("follower").put("friend", new JSONObject());
        JSONObject noId = json("follower");
        noId.remove("id");

        for (JSONObject json : new JSONObject[]{noFriend, noAnswer, noId}) {
            Update update = new Update(json);
            assertTrue(update.getFollowedBack());
            assertEquals("", update.getFriendshipID());
        }
    }

    @Test
    public void theOwnerStandsInForAMissingUser() throws Exception {
        JSONObject json = json("follower");
        for (Object user : new Object[]{null, JSONObject.NULL, "an id"}) {
            json.put("user", user);
            Update update = new Update(json);
            assertEquals("owner", update.getUserId());
            assertEquals("Name of owner", update.getUserFullName());
            assertEquals("owner.jpg", update.getUserProfileImageName());
        }
        json.remove("owner");
        assertThrows(JSONException.class, () -> new Update(json));
    }

    @Test
    public void onlyAPersonWithAnIdAndTheRightPostAreNeeded() throws Exception {
        Update update = new Update(new JSONObject().put("user", new JSONObject().put("id", "user")));

        assertSame(UpdateType.UNDEFINED, update.getUpdateType());
        assertEquals("user", update.getUserId());
        assertEquals("", update.getUserFullName());
        assertEquals("", update.getUserProfileImageName());
        assertEquals("", update.getActionID());
        assertEquals("", update.getAnonImage());
        assertEquals(" ", update.getDescription());
        assertEquals(0, update.getActionTime());
        assertFalse(update.isRead());
        assertFalse(update.isViewed());
        assertFalse(update.isAnon());

        JSONObject noUserId = json("follower").put("user", new JSONObject().put("fullName", "Name"));
        assertThrows("the owner does not stand in", JSONException.class, () -> new Update(noUserId));

        JSONObject noPost = json("liked status");
        noPost.remove("event");
        assertThrows(JSONException.class, () -> new Update(noPost));
        assertThrows(JSONException.class, () -> new Update(noPost.put("event", new JSONObject().put("id", "post"))));
    }

    /** Oddity: Android reads a JSON null as the text "null". */
    @Test
    public void aNullIsReadAsText() throws Exception {
        JSONObject json = json("follower");
        for (String key : new String[]{"id", "text", "anonymousImage"}) json.put(key, JSONObject.NULL);
        for (String key : new String[]{"id", "fullName", "profileImage"}) json.getJSONObject("user").put(key, JSONObject.NULL);
        for (String key : new String[]{"date", "isRead", "isViewed", "privacy"}) json.put(key, JSONObject.NULL);
        Update update = new Update(json);

        assertEquals("null", update.getActionID());
        assertEquals("null", update.getFriendshipID());
        assertEquals(" null", update.getDescription());
        assertEquals("null", update.getAnonImage());
        assertEquals("null", update.getUserId());
        assertEquals("null", update.getUserFullName());
        assertEquals("null", update.getUserProfileImageName());
        assertEquals(0, update.getActionTime());
        assertFalse(update.isRead());
        assertFalse(update.isViewed());
        assertFalse(update.isAnon());
    }

    @Test
    public void onlyPrivacyOneIsAnonymous() throws Exception {
        assertFalse(new Update(json("follower").put("privacy", 0)).isAnon());
        assertFalse(new Update(json("follower").put("privacy", 2)).isAnon());
    }

    @Test
    public void readAndViewedAreTwoThings() throws Exception {
        Update update = new Update(json("follower").put("isViewed", false));
        assertTrue(update.isRead());
        assertFalse(update.isViewed());

        update.markViewed();
        assertTrue(update.isViewed());

        update = new Update(json("follower").put("isRead", false));
        assertFalse(update.isRead());
        assertTrue(update.isViewed());
        update.markViewed();
        assertFalse(update.isRead());
        update.markRead();
        assertTrue(update.isRead());
    }

    /** The names are used in a switch, one of them with a typing error. */
    @Test
    public void theTypesKeepTheirNamesAndOrder() {
        StringBuilder names = new StringBuilder();
        for (UpdateType type : UpdateType.values()) names.append(type.name()).append(' ');

        assertEquals("UNDEFINED LIKED_STATUS LIKED_PHOTO LIKED_VIDEO COMMENTED_STATUS COMMENTED_PHOTO COMMENTED_VIDEO "
                + "FOLLOWER MENTIONED FRIEND_JOINED FRIEND_POSTED_STATUS FRIEND_POSTED_PHOTO FRIEND_POSTED_VIDEO "
                + "AlSO_COMMENTED_STATUS ALSO_COMMENTED_IMAGE ALSO_COMMENTED_VIDEO LIKED_COMMENT ", names.toString());
    }

    @Test
    public void helpersReadAValueOrGiveADefault() throws Exception {
        JSONObject json = new JSONObject()
                .put("text", "a").put("object", new JSONObject()).put("array", new JSONArray())
                .put("yes", true).put("number", 3);

        assertEquals("a", Update.getStringFromJson(json, "text"));
        assertEquals("", Update.getStringFromJson(json, "none"));
        assertSame(json.get("object"), Update.getJsonObjectFromJson(json, "object"));
        assertNull(Update.getJsonObjectFromJson(json, "none"));
        assertSame(json.get("array"), Update.getJsonArrayFromJson(json, "array"));
        assertNull(Update.getJsonArrayFromJson(json, "none"));
        assertTrue(Update.getBooleanFromJson(json, "yes"));
        assertFalse(Update.getBooleanFromJson(json, "none"));
        assertEquals(3, Update.getIntFromJson(json, "number"));
        assertEquals(0, Update.getIntFromJson(json, "none"));
    }
}
