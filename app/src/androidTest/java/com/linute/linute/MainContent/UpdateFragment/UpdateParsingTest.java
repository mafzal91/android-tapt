package com.linute.linute.MainContent.UpdateFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.MainContent.DiscoverFragment.Post;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class UpdateParsingTest {

    // GET /activities populates the event without the "comments" the feeds send
    @Test
    public void likedPostUpdateWithoutCommentsParses() throws Exception {
        JSONObject activity = new JSONObject()
                .put("id", "aaaaaaaaaaaaaaaaaaaaaaaa")
                .put("action", "liked status")
                .put("date", "2026-11-29T03:14:55.054Z")
                .put("isRead", false)
                .put("isViewed", false)
                .put("privacy", 0)
                .put("anonymousImage", "")
                .put("text", "liked your status")
                .put("user", user("bbbbbbbbbbbbbbbbbbbbbbbb", "Liker Name"))
                .put("owner", user("cccccccccccccccccccccccc", "Post Owner"))
                .put("event", event());

        Update update = new Update(activity);

        assertEquals(Update.UpdateType.LIKED_STATUS, update.getUpdateType());
        assertEquals("Liker Name", update.getUserFullName());
        assertEquals("post title", update.getPost().getTitle());
        assertTrue(update.getPost().getComments().isEmpty());
    }

    @Test
    public void postWithCommentsStillReadsThem() throws Exception {
        JSONObject comment = new JSONObject()
                .put("id", "eeeeeeeeeeeeeeeeeeeeeeee")
                .put("text", "first")
                .put("privacy", 0)
                .put("anonymousImage", "")
                .put("userMentions", new JSONArray())
                .put("images", new JSONArray())
                .put("date", "2026-11-29T03:15:03.347Z")
                .put("owner", user("bbbbbbbbbbbbbbbbbbbbbbbb", "Comment Writer"));
        JSONObject json = event().put("comments", new JSONArray().put(comment));

        Post post = new Post(json);

        assertEquals(1, post.getComments().size());
    }

    private static JSONObject event() throws Exception {
        return new JSONObject()
                .put("id", "dddddddddddddddddddddddd")
                .put("type", 0)
                .put("title", "post title")
                .put("date", "2026-11-29T03:04:03.000Z")
                .put("privacy", 0)
                .put("isAnonymousCommentsDisabled", false)
                .put("anonymousImage", "")
                .put("images", new JSONArray().put("dddddddddddddddddddddddd-1.png"))
                .put("videos", new JSONArray())
                .put("imageSizes", new JSONObject().put("height", 100).put("width", 100))
                .put("college", "ffffffffffffffffffffffff")
                .put("owner", user("cccccccccccccccccccccccc", "Post Owner"))
                .put("likeID", "")
                .put("numberOfLikes", 1);
    }

    private static JSONObject user(String id, String name) throws Exception {
        return new JSONObject()
                .put("id", id)
                .put("fullName", name)
                .put("firstName", name.split(" ")[0])
                .put("lastName", name.split(" ")[1])
                .put("userName", "user")
                .put("profileImage", id + ".jpg")
                .put("isOnline", false);
    }
}
