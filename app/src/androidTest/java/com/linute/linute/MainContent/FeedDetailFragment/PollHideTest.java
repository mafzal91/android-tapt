package com.linute.linute.MainContent.FeedDetailFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.API.API_Methods;
import com.linute.linute.MainContent.DiscoverFragment.Poll;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Hiding a poll from its detail page has to hide the poll itself. A poll keeps its comments on a
 * post of its own, and hiding that post leaves the poll in the feed.
 */
@RunWith(AndroidJUnit4.class)
public class PollHideTest {

    private static final String POLL_ID = "5f0c1d2e3a4b5c6d7e8f9012";
    private static final String COMMENTS_POST_ID = "5f0c1d2e3a4b5c6d7e8f9013";

    @Test
    public void hidingAPollSendsPollsHideWithThePollId() throws Exception {
        PollFeedDetail detail = new PollFeedDetail(new Poll(pollJson()));
        JSONObject emit = new JSONObject();

        String event = FeedDetailPage.putHide(detail, true, emit);

        assertEquals(API_Methods.VERSION + ":polls:hide", event);
        assertEquals(POLL_ID, emit.getString("poll"));
        assertEquals(true, emit.getBoolean("hide"));
        assertFalse(emit.has("room"));
    }

    private static JSONObject pollJson() throws Exception {
        return new JSONObject()
                .put("id", POLL_ID)
                .put("title", "Poll title")
                .put("description", "")
                .put("position", 0)
                .put("trends", new JSONArray())
                .put("options", new JSONArray()
                        .put(new JSONObject().put("id", "o1").put("text", "Yes").put("votes", 0).put("color", "4CAF50"))
                        .put(new JSONObject().put("id", "o2").put("text", "No").put("votes", 0).put("color", "F44336")))
                .put("isHidden", false)
                .put("totalVotes", 0)
                .put("vote", JSONObject.NULL)
                .put("post", new JSONObject()
                        .put("id", COMMENTS_POST_ID)
                        .put("isAnonymousCommentsDisabled", false)
                        .put("numberOfComments", 0));
    }
}
