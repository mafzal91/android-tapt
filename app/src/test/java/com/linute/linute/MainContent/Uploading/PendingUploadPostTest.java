package com.linute.linute.MainContent.Uploading;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.os.Parcel;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** A post that waits for its upload is kept in a file, and in the notification that offers a retry. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class PendingUploadPostTest {

    /** What the app writes today. A post can wait in such a file while the app is updated. */
    private static final String SAVED = "{\"id\":\"1\",\"collegeId\":\"2\",\"privacy\":3,"
            + "\"isAnonymousCommentsDisabled\":4,\"title\":\"5\",\"type\":6,\"imagePath\":\"7\",\"videoPath\":\"8\","
            + "\"owner\":\"9\",\"userToken\":\"10\",\"trendId\":\"11\",\"stickers\":[\"12\",\"13\"],\"filters\":[\"14\"],"
            + "\"people\":[\"15\",\"16\"],\"trends\":[\"17\"]}";

    private static ArrayList<String> list(String... values) {
        return new ArrayList<>(List.of(values));
    }

    private static PendingUploadPost full() {
        PendingUploadPost post = new PendingUploadPost("1", "2", 3, 4, "5", 6, "7", "8",
                list("12", "13"), list("14"), "9", "10", "11");
        post.setShareParams(list("15", "16"), list("17"));
        return post;
    }

    private static PendingUploadPost empty() {
        return new PendingUploadPost(null, null, 0, 0, null, 0, null, null, null, null, null, null, null);
    }

    private static void assertFull(PendingUploadPost post) {
        assertEquals("1", post.getId());
        assertEquals("2", post.getCollegeId());
        assertEquals(3, post.getPrivacy());
        assertEquals(4, post.getIsAnonymousCommentsDisabled());
        assertEquals("5", post.getTitle());
        assertEquals(6, post.getType());
        assertEquals("7", post.getImagePath());
        assertEquals("8", post.getVideoPath());
        assertEquals("9", post.getOwner());
        assertEquals("10", post.getUserToken());
        assertEquals("11", post.getTrendId());
        assertEquals(list("12", "13"), post.getStickers());
        assertEquals(list("14"), post.getFilters());
        assertEquals(list("15", "16"), post.getPeople());
        assertEquals(list("17"), post.getTrends());
        // The app doesn't say where a post was made
        assertEquals(0, post.getLatitude());
        assertEquals(0, post.getLongitude());
    }

    private static void assertNoTexts(PendingUploadPost post) {
        assertNull(post.getId());
        assertNull(post.getCollegeId());
        assertEquals(0, post.getPrivacy());
        assertEquals(0, post.getIsAnonymousCommentsDisabled());
        assertNull(post.getTitle());
        assertEquals(0, post.getType());
        assertNull(post.getImagePath());
        assertNull(post.getVideoPath());
        assertNull(post.getOwner());
        assertNull(post.getUserToken());
        assertNull(post.getTrendId());
    }

    private static void assertEmptyLists(PendingUploadPost post) {
        assertEquals(list(), post.getStickers());
        assertEquals(list(), post.getFilters());
        assertEquals(list(), post.getPeople());
        assertEquals(list(), post.getTrends());
    }

    @Test
    public void keepsItsValues() {
        assertFull(full());
        assertNoTexts(empty());
        assertNull(empty().getStickers());
        assertNull(empty().getFilters());
        assertNull(empty().getPeople());
        assertNull(empty().getTrends());
    }

    private static TreeMap<String, String> fields(String json) throws Exception {
        JSONObject object = new JSONObject(json);
        TreeMap<String, String> fields = new TreeMap<>();
        object.keys().forEachRemaining(key -> fields.put(key, String.valueOf(object.opt(key))));
        return fields;
    }

    @Test
    public void theFileKeepsItsNames() throws Exception {
        assertEquals(fields(SAVED), fields(full().toJson()));
        assertFull(PendingUploadPost.fromJson(SAVED));
    }

    @Test
    public void whatIsMissingIsLeftOutOfTheFile() throws Exception {
        assertEquals(fields("{\"privacy\":0,\"isAnonymousCommentsDisabled\":0,\"type\":0,"
                + "\"stickers\":[],\"filters\":[],\"people\":[],\"trends\":[]}"), fields(empty().toJson()));
        for (String json : new String[]{empty().toJson(), "{}"}) {
            PendingUploadPost post = PendingUploadPost.fromJson(json);
            assertNoTexts(post);
            assertEmptyLists(post);
        }
    }

    private static PendingUploadPost parceled(PendingUploadPost post) {
        Parcel parcel = Parcel.obtain();
        try {
            post.writeToParcel(parcel, 0);
            int end = parcel.dataPosition();
            parcel.setDataPosition(0);
            PendingUploadPost copy = PendingUploadPost.CREATOR.createFromParcel(parcel);
            assertEquals("everything is read", end, parcel.dataPosition());
            return copy;
        } finally {
            parcel.recycle();
        }
    }

    @Test
    public void goesThroughAParcel() {
        assertFull(parceled(full()));
        PendingUploadPost post = parceled(empty());
        assertNoTexts(post);
        assertEmptyLists(post);
        assertEquals(0, post.describeContents());
        assertEquals(3, PendingUploadPost.CREATOR.newArray(3).length);
    }

    /** A notification keeps the parcel. */
    @Test
    public void theParcelKeepsItsOrder() {
        Parcel parcel = Parcel.obtain();
        full().writeToParcel(parcel, 0);
        parcel.setDataPosition(0);
        assertEquals("1", parcel.readString());
        assertEquals("2", parcel.readString());
        assertEquals(3, parcel.readInt());
        assertEquals(4, parcel.readInt());
        assertEquals("5", parcel.readString());
        assertEquals(0, parcel.readInt());
        assertEquals(0, parcel.readInt());
        assertEquals(6, parcel.readInt());
        for (String text : new String[]{"7", "8", "9", "10"}) assertEquals(text, parcel.readString());
        assertEquals(list("15", "16"), parcel.createStringArrayList());
        assertEquals(list("17"), parcel.createStringArrayList());
        assertEquals(list("12", "13"), parcel.createStringArrayList());
        assertEquals(list("14"), parcel.createStringArrayList());
        assertEquals("11", parcel.readString());
        parcel.recycle();
    }
}
