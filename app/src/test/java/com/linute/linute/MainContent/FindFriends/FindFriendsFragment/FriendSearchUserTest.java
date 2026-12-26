package com.linute.linute.MainContent.FindFriends.FindFriendsFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.ParcelCopy;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Locale;

/** Runs with Android's own org.json, because the one from Maven reads some values differently. */
@RunWith(AndroidJUnit4.class)
public class FriendSearchUserTest {

    private static final String JO = "'id': '1', 'firstName': 'Jo', 'lastName': 'Doe',"
            + " 'profileImage': 'jo.jpg', 'college': {'name': 'Tapt College'}";

    private final Locale mLocale = Locale.getDefault();

    @After
    public void tearDown() {
        Locale.setDefault(mLocale);
    }

    private static FriendSearchUser user(String json) throws JSONException {
        return new FriendSearchUser(new JSONObject("{" + json + "}"));
    }

    @Test
    public void readsAServerAnswer() throws Exception {
        FriendSearchUser user = user(JO);

        assertEquals("1", user.userId);
        assertEquals("Jo", user.firstName);
        assertEquals("Doe", user.lastName);
        assertEquals("Jo Doe", user.fullName);
        assertEquals("jo.jpg", user.profileImage);
        assertEquals("Tapt College", user.collegeName);
        assertFalse(user.isFollowing());
    }

    @Test
    public void onlyTheIdIsNeeded() throws Exception {
        FriendSearchUser user = user("'id': '1'");

        assertEquals("", user.firstName);
        assertEquals("", user.lastName);
        assertEquals(" ", user.fullName);
        assertEquals("", user.profileImage);
        assertEquals("", user.collegeName);
        assertThrows(JSONException.class, () -> user("'firstName': 'Jo'"));
    }

    @Test
    public void aNullBecomesTheWordNullExceptForTheCollege() throws Exception {
        FriendSearchUser user = user("'id': '1', 'firstName': null, 'profileImage': null, 'college': null");

        assertEquals("null ", user.fullName);
        assertEquals("null", user.profileImage);
        assertEquals("", user.collegeName);
    }

    @Test
    public void knowsIfWeFollowThem() throws Exception {
        assertTrue("the friendship points at them", user(JO + ", 'friend': {'user': '1'}").isFollowing());
        assertTrue("they were followed back",
                user(JO + ", 'friend': {'user': '9', 'followedBack': true}").isFollowing());
        assertFalse(user(JO + ", 'friend': {'user': '9', 'followedBack': false}").isFollowing());
        assertFalse(user(JO + ", 'friend': {'user': '9'}").isFollowing());
        assertFalse("without a user it doesn't count",
                user(JO + ", 'friend': {'followedBack': true}").isFollowing());
        assertFalse(user(JO + ", 'friend': null").isFollowing());
        assertFalse(user(JO + ", 'friend': '1'").isFollowing());
    }

    @Test
    public void theFriendshipCanComeSeparately() throws Exception {
        JSONObject owner = new JSONObject("{" + JO + "}");

        assertTrue(new FriendSearchUser(owner, new JSONObject("{'user': '1'}")).isFollowing());
        assertFalse(new FriendSearchUser(owner, new JSONObject("{}")).isFollowing());
        assertFalse(new FriendSearchUser(owner, null).isFollowing());
        assertEquals("Jo Doe", new FriendSearchUser(owner, null).fullName);
    }

    @Test
    public void followingCanChange() throws Exception {
        FriendSearchUser user = user(JO);
        user.setFollowing(true);
        assertTrue(user.isFollowing());

        user.setFollowing(new JSONObject("{'user': '9'}"));
        assertFalse(user.isFollowing());

        user.setFollowing(true);
        assertThrows(JSONException.class, () -> user.setFollowing(new JSONObject("{}")));
        assertTrue("a bad answer changes nothing", user.isFollowing());
    }

    @Test
    public void theNameSearchIgnoresCase() throws Exception {
        assertTrue(user(JO).nameContains("jO d"));
        assertFalse(user(JO).nameContains("sam"));
    }

    /** With a Turkish phone, a capital I and a small i are different letters. */
    @Test
    public void theNameSearchFollowsThePhonesLanguage() throws Exception {
        FriendSearchUser irene = user("'id': '1', 'firstName': 'IRENE'");
        Locale.setDefault(Locale.US);
        assertTrue(irene.nameContains("irene"));

        Locale.setDefault(new Locale("tr", "TR"));
        assertFalse(irene.nameContains("irene"));
    }

    @Test
    public void survivesAParcel() throws Exception {
        FriendSearchUser copy = ParcelCopy.of(user(JO + ", 'friend': {'user': '1'}"));

        assertEquals("1", copy.userId);
        assertEquals("Jo", copy.firstName);
        assertEquals("Doe", copy.lastName);
        assertEquals("Jo Doe", copy.fullName);
        assertEquals("jo.jpg", copy.profileImage);
        assertEquals("Tapt College", copy.collegeName);
        assertTrue(copy.isFollowing());
        assertFalse(ParcelCopy.<FriendSearchUser>of(user(JO)).isFollowing());
        assertEquals(2, FriendSearchUser.CREATOR.newArray(2).length);
    }

    @Test
    public void theHelpersFallBack() throws Exception {
        JSONObject json = new JSONObject("{'text': 'a', 'yes': true}");

        assertEquals("a", FriendSearchUser.getStringFromJson("text", json));
        assertEquals("", FriendSearchUser.getStringFromJson("missing", json));
        assertTrue(FriendSearchUser.getBooleanFromJson("yes", json));
        assertFalse(FriendSearchUser.getBooleanFromJson("text", json));
    }
}
