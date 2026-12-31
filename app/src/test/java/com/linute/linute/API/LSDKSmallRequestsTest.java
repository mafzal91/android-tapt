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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the small API classes send: colleges, stickers, friends, notifications, trends and updates. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class LSDKSmallRequestsTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    private static Map<String, Object> params() {
        Map<String, Object> params = new HashMap<>();
        params.put("limit", "40");
        params.put("name", "St. John's & co");
        return params;
    }

    private static final String PARAMS = "{\"limit\":\"40\",\"name\":\"St. John's & co\"}";

    @Test
    public void colleges() throws Exception {
        new LSDKCollege(context()).getColleges(params(), IGNORE);
        mServer.assertGet("colleges", "limit=40", "name=St. John's & co");
    }

    @Test
    public void stickersAndFilters() throws Exception {
        new LSDKMisc(context()).getStickers(IGNORE);
        mServer.assertGet("memes");

        new LSDKMisc(context()).getFilters(IGNORE);
        mServer.assertGet("filters");
    }

    @Test
    public void friendSearch() throws Exception {
        LSDKFriendSearch search = new LSDKFriendSearch(context());

        search.searchFriendByName("Jo", IGNORE);
        mServer.assertSent("POST", "friends/search/", "{\"filters\":{\"fullName\":\"Jo\"}}");

        search.searchFriendByName(params(), IGNORE);
        mServer.assertSent("POST", "friends/search/", PARAMS);

        search.searchFriendByFacebook(params(), IGNORE);
        mServer.assertSent("POST", "friends/facebook/", PARAMS);
    }

    @Test
    public void friendSearch_withoutAName() throws Exception {
        new LSDKFriendSearch(context()).searchFriendByName((String) null, IGNORE);
        mServer.assertSent("POST", "friends/search/", "{\"filters\":{\"fullName\":null}}");
    }

    @Test
    public void follow() throws Exception {
        LSDKPeople people = new LSDKPeople(context());

        people.postFollow(params(), IGNORE);
        mServer.assertSent("POST", "friends/", PARAMS);

        people.putUnfollow(Collections.singletonMap("isDeleted", true), "f1", IGNORE);
        mServer.assertSent("PUT", "friends/f1/", "{\"isDeleted\":true}");

        people.getPeople(params(), IGNORE);
        mServer.assertGet("people", "limit=40", "name=St. John's & co");
    }

    @Test
    public void unfollow_withoutAFriendship() throws Exception {
        // a profile the viewer doesn't follow has an empty friendship id
        new LSDKPeople(context()).putUnfollow(Collections.singletonMap("isDeleted", true), "", IGNORE);
        mServer.assertSent("PUT", "friends//", "{\"isDeleted\":true}");

        new LSDKPeople(context()).putUnfollow(Collections.singletonMap("isDeleted", true), null, IGNORE);
        mServer.assertSent("PUT", "friends/null/", "{\"isDeleted\":true}");
    }

    @Test
    public void notifications() throws Exception {
        LSDKAnalytics analytics = new LSDKAnalytics(context());

        analytics.postOpenedNotification("n1", IGNORE);
        mServer.assertSent("POST", "analytics/notification-global/",
                "{\"notification\":\"n1\",\"action\":\"opened\",\"user\":\"me\"}");

        analytics.postRecievedNotification("n1", IGNORE);
        mServer.assertSent("POST", "analytics/notification-global/",
                "{\"notification\":\"n1\",\"action\":\"delivered\",\"user\":\"me\"}");
    }

    @Test
    public void notifications_withoutAnId() throws Exception {
        // the push had no "nid"
        new LSDKAnalytics(context()).postOpenedNotification(null, IGNORE);
        mServer.assertSent("POST", "analytics/notification-global/",
                "{\"notification\":null,\"action\":\"opened\",\"user\":\"me\"}");

        new LSDKAnalytics(context()).postRecievedNotification(null, IGNORE);
        mServer.assertSent("POST", "analytics/notification-global/",
                "{\"notification\":null,\"action\":\"delivered\",\"user\":\"me\"}");
    }

    @Test
    public void trendsAndArticles() throws Exception {
        LSDKGlobal global = new LSDKGlobal(context());

        global.getTrending(IGNORE);
        mServer.assertGet("trends");

        global.getPosts(params(), IGNORE);
        mServer.assertGet("events/trend", "limit=40", "name=St. John's & co");

        global.getArticles(IGNORE);
        mServer.assertGet("articles");

        global.getArticle("a1", IGNORE);
        mServer.assertGet("articles/a1");
    }

    @Test
    public void article_withoutAnId() throws Exception {
        new LSDKGlobal(context()).getArticle(null, IGNORE);
        mServer.assertGet("articles");
    }

    @Test
    public void updates() throws Exception {
        new LSDKActivity(context()).getActivities(-1, 50, IGNORE);
        mServer.assertGet("activities", updates("limit=50"));

        new LSDKActivity(context()).getActivities(0, 20, IGNORE);
        mServer.assertGet("activities", updates("limit=20", "skip=0"));
    }

    @Test
    public void markingUpdatesAsRead() throws Exception {
        new LSDKActivity(context()).markActivityRead("update", IGNORE);
        mServer.assertSent("POST", "activities/update/read/", "{}");

        new LSDKActivity(context()).markAllActivitiesRead(IGNORE);
        mServer.assertSent("POST", "activities/read/", "{}");
    }

    private static String[] updates(String... more) {
        List<String> query = new ArrayList<>(Arrays.asList(
                "owner=me",
                "action[0]=commented photo", "action[1]=commented status", "action[2]=commented video",
                "action[3]=liked status", "action[4]=liked photo", "action[5]=liked video",
                "action[6]=also commented status", "action[7]=also commented photo", "action[8]=also commented video",
                "action[9]=mentioned", "action[10]=follower", "action[11]=friend joined",
                "action[12]=friend posted status", "action[13]=friend posted photo", "action[14]=friend posted video",
                "action[15]=liked comment"));
        query.addAll(Arrays.asList(more));
        return query.toArray(new String[0]);
    }

    @Test
    public void friends() throws Exception {
        LSDKFriends friends = new LSDKFriends(context());

        friends.getFriends("them", true, "0", IGNORE);
        mServer.assertGet("activities", "action[0]=following", "owner=them", "limit=25", "skip=0");

        friends.getFriends("them", false, "25", IGNORE);
        mServer.assertGet("activities", "action[0]=follower", "owner=them", "limit=25", "skip=25");

        friends.getFriendsForMention("me", "Jo", "p1", "0", IGNORE);
        mServer.assertSent("POST", "friends/mentions/",
                "{\"owner\":\"me\",\"limit\":\"25\",\"skip\":\"0\",\"event\":\"p1\",\"fullName\":\"Jo\"}");

        friends.getSendToList(params(), IGNORE);
        mServer.assertSent("POST", "friends/shared/", PARAMS);
    }

    @Test
    public void friends_withoutIds() throws Exception {
        LSDKFriends friends = new LSDKFriends(context());

        friends.getFriendsForMention(null, "Jo", null, "0", IGNORE);
        mServer.assertSent("POST", "friends/mentions/",
                "{\"owner\":null,\"limit\":\"25\",\"skip\":\"0\",\"event\":null,\"fullName\":\"Jo\"}");

        // a GET can't carry the null
        assertThrows(NullPointerException.class, () -> friends.getFriends(null, true, "0", IGNORE));
        mServer.assertNothingMore();
    }

    @Test
    public void loggedOut_theTokenIsEmpty() throws Exception {
        FakeServer.preferences().edit().clear().commit();

        new LSDKAnalytics(context()).postOpenedNotification("n1", IGNORE);
        mServer.assertSentAs("", "POST", "analytics/notification-global/",
                "{\"notification\":\"n1\",\"action\":\"opened\",\"user\":\"\"}");

        new LSDKPeople(context()).postFollow(params(), IGNORE);
        mServer.assertSentAs("", "POST", "friends/", PARAMS);
    }

    @Test
    public void returnsTheCall_soItCanBeCancelled() throws Exception {
        assertEquals(FakeServer.ROOT + "trends",
                new LSDKGlobal(context()).getTrending(IGNORE).request().url().toString());
        mServer.next();
    }
}
