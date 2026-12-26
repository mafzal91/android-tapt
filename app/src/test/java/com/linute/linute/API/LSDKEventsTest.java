package com.linute.linute.API;

import static com.linute.linute.API.FakeServer.IGNORE;
import static com.linute.linute.API.FakeServer.context;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import okhttp3.OkHttpClient;
import okhttp3.Response;

/** What the requests for posts, polls and comments send. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class LSDKEventsTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    @Test
    public void reads() throws Exception {
        LSDKEvents events = new LSDKEvents(context());

        events.getEvents("hot", Collections.singletonMap("limit", "25"), IGNORE);
        mServer.assertGet("events/hot", "limit=25");

        events.getEventWithId("p1", IGNORE);
        mServer.assertGet("events/p1");

        events.getPollWithId("q1", IGNORE);
        mServer.assertGet("polls/q1");

        events.getComments(Collections.singletonMap("event", "p1"), IGNORE);
        mServer.assertGet("comments", "event=p1");

        events.getPolls(null, IGNORE);
        mServer.assertGet("polls");

        events.getPolls("t1", IGNORE);
        mServer.assertGet("polls", "trend=t1");
    }

    @Test
    public void reads_withoutAnId() throws Exception {
        LSDKEvents events = new LSDKEvents(context());

        events.getEventWithId(null, IGNORE);
        mServer.assertGet("events");

        events.getPollWithId(null, IGNORE);
        mServer.assertGet("polls");

        // someone's posts, when the screen has no user id
        assertThrows(NullPointerException.class,
                () -> events.getEvents("profile", Collections.singletonMap("owner", null), IGNORE));
        mServer.assertNothingMore();
    }

    @Test
    public void reports() throws Exception {
        LSDKEvents events = new LSDKEvents(context());

        events.reportEvent(2, "p1", IGNORE);
        mServer.assertSent("POST", "reports/", "{\"event\":\"p1\",\"reason\":2}");

        events.reportComment("c1", "me", IGNORE);
        mServer.assertSent("POST", "reports/", "{\"owner\":\"me\",\"comment\":\"c1\"}");
    }

    @Test
    public void deletes() throws Exception {
        LSDKEvents events = new LSDKEvents(context());

        events.deleteEvent("p1", IGNORE);
        mServer.assertSent("PUT", "events/p1/", "{\"id\":\"p1\",\"isDeleted\":1}");

        events.deleteComment("c1", IGNORE);
        mServer.assertSent("PUT", "comments/c1/", "{\"isDeleted\":1}");
    }

    @Test
    public void reveals() throws Exception {
        LSDKEvents events = new LSDKEvents(context());

        events.revealEvent("p1", true, false, IGNORE);
        mServer.assertSent("PUT", "events/p1/", "{\"privacy\":1,\"isPrivacyChanged\":true}");

        events.revealEvent("p1", false, true, IGNORE);
        mServer.assertSent("PUT", "events/p1/", "{\"privacy\":0,\"isPrivacyChanged\":false}");

        events.revealComment("c1", true, false, IGNORE);
        mServer.assertSent("PUT", "comments/c1/", "{\"privacy\":1,\"isPrivacyChanged\":true}");

        events.revealComment("c1", false, true, IGNORE);
        mServer.assertSent("PUT", "comments/c1/", "{\"privacy\":0,\"isPrivacyChanged\":false}");
    }

    @Test
    public void changes_withoutAnId() throws Exception {
        LSDKEvents events = new LSDKEvents(context());

        events.deleteEvent(null, IGNORE);
        mServer.assertSent("PUT", "events/null/", "{\"id\":null,\"isDeleted\":1}");

        events.revealEvent(null, true, false, IGNORE);
        mServer.assertSent("PUT", "events/null/", "{\"privacy\":1,\"isPrivacyChanged\":true}");

        events.reportEvent(0, null, IGNORE);
        mServer.assertSent("POST", "reports/", "{\"event\":null,\"reason\":0}");

        events.reportComment(null, null, IGNORE);
        mServer.assertSent("POST", "reports/", "{\"owner\":null,\"comment\":null}");

        events.deleteComment(null, IGNORE);
        mServer.assertSent("PUT", "comments/null/", "{\"isDeleted\":1}");

        events.revealComment(null, true, false, IGNORE);
        mServer.assertSent("PUT", "comments/null/", "{\"privacy\":1,\"isPrivacyChanged\":true}");
    }

    @Test
    public void newPost_usesTheTokenItWasSavedWith_andWaitsForTheAnswer() throws Exception {
        Map<String, Object> post = new HashMap<>();
        post.put("title", "Hi");
        post.put("trend", null);

        try (Response response = new LSDKEvents(context()).postEvent("other", post, (written, length) -> { })) {
            assertEquals(200, response.code());
        }
        mServer.assertSentAs("other", "POST", "events/", "{\"title\":\"Hi\",\"trend\":null}");
    }

    @Test
    public void newPost_withoutAToken() {
        assertThrows(NullPointerException.class,
                () -> new LSDKEvents(context()).postEvent(null, new HashMap<>(), (written, length) -> { }));
        mServer.assertNothingMore();
    }

    @Test
    public void newPost_withoutAConnection() {
        API_Methods.CLIENT = new OkHttpClient.Builder().addInterceptor(chain -> {
            throw new IOException("no connection");
        }).build();

        assertThrows(IOException.class,
                () -> new LSDKEvents(context()).postEvent("token", new HashMap<>(), (written, length) -> { }));
    }
}
