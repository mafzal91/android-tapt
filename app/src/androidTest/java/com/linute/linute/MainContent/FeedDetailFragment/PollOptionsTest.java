package com.linute.linute.MainContent.FeedDetailFragment;

import static org.junit.Assert.assertArrayEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.MainContent.DiscoverFragment.Poll;
import com.linute.linute.MainContent.DiscoverFragment.Post;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * "Block User" cast the poll to a post and closed the app. A poll has no author, so its options
 * leave that item out. A post keeps it.
 */
@RunWith(AndroidJUnit4.class)
public class PollOptionsTest {

    @Test
    public void pollOptionsHaveNoBlockUser() throws Exception {
        PollFeedDetail detail = new PollFeedDetail(new Poll(pollJson()));

        assertArrayEquals(new String[]{"Mute post", "Hide post", "Report post"},
                FeedDetailPage.otherPeoplesPostOptions(detail));
    }

    @Test
    public void postOptionsKeepBlockUser() {
        PostFeedDetail detail = new PostFeedDetail(new Post("5f0c1d2e3a4b5c6d7e8f9014"));

        assertArrayEquals(new String[]{"Mute post", "Hide post", "Report post", "Block User"},
                FeedDetailPage.otherPeoplesPostOptions(detail));
    }

    private static JSONObject pollJson() throws Exception {
        return new JSONObject()
                .put("id", "5f0c1d2e3a4b5c6d7e8f9012")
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
                        .put("id", "5f0c1d2e3a4b5c6d7e8f9013")
                        .put("isAnonymousCommentsDisabled", false)
                        .put("numberOfComments", 0));
    }
}
