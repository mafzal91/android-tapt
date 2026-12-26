package com.linute.linute.MainContent.DiscoverFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Constructor;

/** Every screen shows the same poll object, so a vote on one shows on the others. */
@RunWith(AndroidJUnit4.class)
public class PollsSingletonTest {

    private PollsSingleton mPolls;

    /** A fresh one each time, so that the tests don't share polls. */
    @Before
    public void setUp() throws Exception {
        Constructor<PollsSingleton> constructor = PollsSingleton.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        mPolls = constructor.newInstance();
    }

    private static Poll poll(String id, String title, int votes) throws JSONException {
        return new Poll(new JSONObject()
                .put("id", id).put("title", title).put("description", "").put("position", 0)
                .put("trends", new JSONArray()).put("options", new JSONArray())
                .put("isHidden", false).put("totalVotes", votes)
                .put("post", new JSONObject().put("id", "post").put("isAnonymousCommentsDisabled", false)
                        .put("numberOfComments", 0)));
    }

    @Test
    public void aNewPollIsKept() throws Exception {
        Poll poll = poll("1", "Lunch?", 2);
        assertFalse(mPolls.contains(poll));

        assertSame(poll, mPolls.updateOrAddPoll(poll));

        assertTrue(mPolls.contains(poll));
        assertTrue("the id counts, not the object", mPolls.contains(poll("1", "Other", 0)));
        assertFalse(mPolls.contains(poll("2", "Lunch?", 2)));
    }

    @Test
    public void aKnownPollIsUpdatedAndReturned() throws Exception {
        Poll first = mPolls.updateOrAddPoll(poll("1", "Lunch?", 2));

        Poll second = mPolls.updateOrAddPoll(poll("1", "Dinner?", 3));

        assertSame(first, second);
        assertEquals(3, first.getTotalCount());
        assertEquals("the title is not part of an update", "Lunch?", first.getTitle());
    }

    @Test
    public void theAppSharesOne() {
        PollsSingleton.init();
        PollsSingleton shared = PollsSingleton.getInstance();
        assertNotNull(shared);

        PollsSingleton.init();
        assertSame("a second start keeps the polls", shared, PollsSingleton.getInstance());
    }
}
