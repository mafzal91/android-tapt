package com.linute.linute.MainContent.DiscoverFragment;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.net.Uri;
import android.os.Parcel;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.ParcelCopy;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/** Runs with Android's own org.json, because the one from Maven reads some values differently. */
@RunWith(AndroidJUnit4.class)
public class PollTest {

    private static JSONObject choice(String id, int votes) throws JSONException {
        return new JSONObject().put("id", id).put("text", "Choice " + id).put("votes", votes).put("color", "56bac5");
    }

    private static JSONObject json() throws JSONException {
        return new JSONObject()
                .put("id", "poll").put("title", "Lunch?").put("description", "Today").put("position", 4)
                .put("trends", new JSONArray().put(new JSONObject().put("id", "t1")).put(new JSONObject().put("id", "t2")))
                .put("options", new JSONArray().put(choice("a", 2)).put(choice("b", 5)))
                .put("isHidden", true).put("isMuted", true).put("totalVotes", 7).put("vote", "b")
                .put("post", new JSONObject()
                        .put("id", "post").put("isAnonymousCommentsDisabled", true).put("numberOfComments", 3));
    }

    /** An answer with other values everywhere. */
    private static JSONObject news() throws JSONException {
        return new JSONObject()
                .put("id", "poll").put("title", "Dinner?").put("description", "Tonight").put("position", 9)
                .put("trends", new JSONArray())
                .put("options", new JSONArray().put(choice("c", 8)))
                .put("isHidden", false).put("isMuted", false).put("totalVotes", 8).put("vote", "c")
                .put("post", new JSONObject()
                        .put("id", "other").put("isAnonymousCommentsDisabled", false).put("numberOfComments", 6));
    }

    private static void assertChoices(Poll poll, String... ids) {
        List<String> found = new ArrayList<>();
        for (PollChoiceItem item : poll.getPollChoiceItems()) found.add(item.id);
        assertEquals(List.of(ids), found);
    }

    private static void assertFirstValues(Poll poll) {
        assertEquals("poll", poll.getId());
        assertEquals("Lunch?", poll.getTitle());
        assertArrayEquals(new String[]{"t1", "t2"}, poll.getTrendIds());
        assertChoices(poll, "a", "b");
        assertTrue(poll.isHidden());
        assertTrue(poll.isMuted());
        assertEquals(7, poll.getTotalCount());
        assertEquals("b", poll.getVotedFor());
        assertEquals("post", poll.getPostId());
        assertTrue(poll.isAnonymousCommentsDisabled());
        assertEquals(3, poll.getNumberOfComments());
    }

    @Test
    public void readsAServerAnswer() throws Exception {
        assertFirstValues(new Poll(json()));
    }

    @Test
    public void noVoteYet() throws Exception {
        JSONObject json = json();
        json.remove("vote");
        assertNull(new Poll(json).getVotedFor());
        assertNull(new Poll(json().put("vote", JSONObject.NULL)).getVotedFor());
    }

    @Test
    public void theMuteIsOptional() throws Exception {
        JSONObject json = json();
        json.remove("isMuted");
        assertFalse(new Poll(json).isMuted());
    }

    @Test
    public void needsTheRest() throws Exception {
        for (String key : new String[]{"id", "title", "description", "position", "trends", "options", "isHidden",
                "totalVotes", "post"}) {
            JSONObject json = json();
            json.remove(key);
            assertThrows(key, JSONException.class, () -> new Poll(json));
        }
        for (String key : new String[]{"id", "isAnonymousCommentsDisabled", "numberOfComments"}) {
            JSONObject json = json();
            json.getJSONObject("post").remove(key);
            assertThrows(key, JSONException.class, () -> new Poll(json));
        }
    }

    @Test
    public void canChange() throws Exception {
        Poll poll = new Poll(json());

        poll.setHidden(false);
        poll.setMuted(false);
        poll.setNumberOfComments(4);
        poll.setTitle("Dinner?");
        poll.setVotedFor("a");
        poll.incrementTotalCount();

        assertFalse(poll.isHidden());
        assertFalse(poll.isMuted());
        assertEquals(4, poll.getNumberOfComments());
        assertEquals("Dinner?", poll.getTitle());
        assertEquals("a", poll.getVotedFor());
        assertEquals(8, poll.getTotalCount());
    }

    /** The comment page refreshes the poll this way. Whether it is hidden is not taken over. */
    @Test
    public void anAnswerUpdatesVotesMuteAndComments() throws Exception {
        Poll poll = new Poll(json());
        ArrayList<PollChoiceItem> choices = poll.getPollChoiceItems();

        poll.update(news());

        assertEquals(8, poll.getTotalCount());
        assertEquals("c", poll.getVotedFor());
        assertFalse(poll.isMuted());
        assertEquals(6, poll.getNumberOfComments());
        assertChoices(poll, "c");
        assertSame("the list is filled again, not replaced", choices, poll.getPollChoiceItems());

        assertTrue(poll.isHidden());
        assertEquals("Lunch?", poll.getTitle());
        assertEquals("post", poll.getPostId());
        assertTrue(poll.isAnonymousCommentsDisabled());
        assertEquals(2, poll.getTrendIds().length);
    }

    @Test
    public void anAnswerCanLeaveOutVoteMuteAndComments() throws Exception {
        Poll poll = new Poll(json());

        poll.update(new JSONObject().put("totalVotes", 1).put("options", new JSONArray()));

        assertEquals(1, poll.getTotalCount());
        assertNull(poll.getVotedFor());
        assertFalse(poll.isMuted());
        assertEquals("the old number stays", 3, poll.getNumberOfComments());
        assertChoices(poll);
    }

    /** Oddity: a bad answer changes the poll up to the value that is missing. */
    @Test
    public void aBadAnswerIsTakenInPart() throws Exception {
        JSONObject noTotal = news();
        noTotal.remove("totalVotes");
        Poll untouched = new Poll(json());
        assertThrows(JSONException.class, () -> untouched.update(noTotal));
        assertFirstValues(untouched);

        JSONObject noOptions = news();
        noOptions.remove("options");
        Poll half = new Poll(json());
        assertThrows(JSONException.class, () -> half.update(noOptions));
        assertEquals(8, half.getTotalCount());
        assertEquals("c", half.getVotedFor());
        assertChoices(half, "a", "b");
    }

    /** The feed brings a poll that is already known. From then on both share one list of choices. */
    @Test
    public void anotherPollUpdatesTheHiddenStateToo() throws Exception {
        Poll poll = new Poll(json());
        Poll other = new Poll(news());

        poll.update(other);

        assertEquals(8, poll.getTotalCount());
        assertEquals("c", poll.getVotedFor());
        assertEquals(6, poll.getNumberOfComments());
        assertFalse(poll.isMuted());
        assertFalse(poll.isHidden());
        assertSame(other.getPollChoiceItems(), poll.getPollChoiceItems());

        assertEquals("Lunch?", poll.getTitle());
        assertEquals("post", poll.getPostId());
        assertTrue(poll.isAnonymousCommentsDisabled());
        assertEquals(2, poll.getTrendIds().length);
    }

    /** Oddity: equal polls have different hash codes, so a HashSet does not find them. */
    @Test
    public void equalByIdButNotByHashCode() throws Exception {
        Poll poll = new Poll(json());
        Poll sameId = new Poll(news());

        assertEquals(poll, sameId);
        assertNotEquals(poll, new Poll(news().put("id", "other")));
        assertNotEquals(poll, new BaseFeedItem("poll"));
        assertNotEquals(poll, null);
        assertEquals(System.identityHashCode(poll), poll.hashCode());
    }

    @Test
    public void survivesAParcel() throws Exception {
        Poll copy = ParcelCopy.of(new Poll(json()));

        assertFirstValues(copy);
        assertEquals(5, copy.getPollChoiceItems().get(1).getVotes());
        assertEquals(2, Poll.CREATOR.newArray(2).length);
    }

    @Test
    public void aPollWithoutAVoteSurvivesAParcel() throws Exception {
        JSONObject json = news();
        json.remove("vote");
        Poll copy = ParcelCopy.of(new Poll(json));

        assertNull(copy.getVotedFor());
        assertFalse(copy.isHidden());
        assertFalse(copy.isMuted());
        assertFalse(copy.isAnonymousCommentsDisabled());
        assertEquals(0, copy.getTrendIds().length);
    }

    /** Some values are written but have no getter. This also pins a "show trend" flag that nothing ever sets. */
    @Test
    public void writesEveryValueInThisOrder() throws Exception {
        Parcel parcel = Parcel.obtain();
        new Poll(json()).writeToParcel(parcel, 0);
        parcel.setDataPosition(0);

        assertEquals("poll", parcel.readString());
        assertEquals("Lunch?", parcel.readString());
        assertEquals("Today", parcel.readString());
        assertEquals(7, parcel.readInt());
        assertArrayEquals(new String[]{"t1", "t2"}, parcel.createStringArray());
        assertEquals("show trend", 0, parcel.readByte());
        assertEquals(2, parcel.readArrayList(PollChoiceItem.class.getClassLoader()).size());
        assertEquals(4, parcel.readInt());
        assertEquals("b", parcel.readString());
        assertEquals("post", parcel.readString());
        assertEquals(1, parcel.readByte());
        assertEquals(3, parcel.readInt());
        assertEquals(1, parcel.readByte());
        assertEquals(1, parcel.readByte());
        assertEquals(0, parcel.dataAvail());
        parcel.recycle();
    }

    @Test
    public void cannotBeShared() throws Exception {
        List<Exception> failures = new ArrayList<>();
        new Poll(json()).getShareUri(null, new BaseFeedItem.OnUriReadyListener() {
            @Override
            public void onUriReady(Uri uri) {
                throw new AssertionError();
            }

            @Override
            public void onUriProgress(int progress) {
                throw new AssertionError();
            }

            @Override
            public void onUriFail(Exception e) {
                failures.add(e);
            }
        });

        assertEquals(1, failures.size());
        assertTrue(failures.get(0) instanceof IllegalArgumentException);
        assertEquals("Polls cannot be shared", failures.get(0).getMessage());
    }
}
