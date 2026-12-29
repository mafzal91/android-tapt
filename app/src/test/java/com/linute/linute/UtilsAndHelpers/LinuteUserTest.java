package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.UtilsAndHelpers.LinuteUser.CollegeNameAndID;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * An answer is read in two ways: into a new user, and into one that is already there. The two are
 * not the same, so most tests do both. Runs with Android's own org.json, because the one from Maven
 * reads some values differently.
 */
@RunWith(AndroidJUnit4.class)
public class LinuteUserTest {

    private static final String[] TEXTS = {"id", "userName", "registrationType", "firstName", "lastName", "email",
            "phone", "status", "isDeleted", "isBanned", "profileImage", "registrationDate", "dob", "points", "token",
            "campus"};

    private static JSONObject friend() throws JSONException {
        return new JSONObject().put("id", "friendship").put("user", "friend").put("status", "active");
    }

    private static JSONObject json() throws JSONException {
        JSONObject json = new JSONObject();
        for (String key : TEXTS) json.put(key, "my " + key);
        return json
                .put("sex", 2).put("numberOfEvents", 3).put("numberOfFollowers", 4).put("numberOfFollowing", 5)
                .put("isSubscribed", true).put("isCompany", true).put("isBlocked", true).put("allowsAnonChat", true)
                .put("college", new JSONObject().put("id", "college id").put("name", "college name"))
                .put("friend", friend());
    }

    private static LinuteUser updated(JSONObject json) {
        LinuteUser user = new LinuteUser();
        user.updateUserInformation(json);
        return user;
    }

    private static List<LinuteUser> bothWays(JSONObject json) {
        return List.of(new LinuteUser(json), updated(json));
    }

    /** In the order of TEXTS. */
    private static String[] texts(LinuteUser user) {
        return new String[]{user.getUserID(), user.getUserName(), user.getRegistrationType(), user.getFirstName(),
                user.getLastName(), user.getEmail(), user.getPhone(), user.getStatus(), user.getIsDeleted(),
                user.getIsBanned(), user.getProfileImage(), user.getRegistrationDate(), user.getDob(), user.getPoints(),
                user.getUserToken(), user.getCampus()};
    }

    @Test
    public void readsAServerAnswer() throws Exception {
        for (LinuteUser user : bothWays(json())) {
            for (int i = 0; i < TEXTS.length; i++) assertEquals("my " + TEXTS[i], texts(user)[i]);
            assertEquals(2, user.getSex());
            assertEquals(3, user.getPosts());
            assertEquals(4, user.getFollowers());
            assertEquals(5, user.getFollowing());
            assertTrue(user.isSubscribed());
            assertTrue(user.getIsCompany());
            assertEquals("college name", user.getCollegeName());
            assertEquals("college id", user.getCollegeId());
            assertEquals("friend", user.getFriend());
            assertEquals("friendship", user.getFriendship());
            assertTrue(user.isInformationLoaded());
        }
    }

    /** Oddity: a new user does not say whether it is blocked. Only the profile screens need it, and they update. */
    @Test
    public void onlyAnUpdateReadsBlockedAndAnonymousChat() throws Exception {
        LinuteUser user = new LinuteUser(json());
        assertFalse(user.isBlocked());
        assertFalse(user.allowsAnonChat());

        user.updateUserInformation(json());
        assertTrue(user.isBlocked());
        assertTrue(user.allowsAnonChat());

        user.updateUserInformation(new JSONObject());
        assertFalse(user.isBlocked());
        assertFalse(user.allowsAnonChat());
    }

    /** Oddity: the two ways look for different names. */
    @Test
    public void facebookHasTwoNames() throws Exception {
        JSONObject small = new JSONObject().put("socialFacebook", "small b");
        assertEquals("small b", new LinuteUser(small).getSocialFacebook());
        assertNull(updated(small).getSocialFacebook());

        JSONObject large = new JSONObject().put("socialFaceBook", "large B");
        assertNull(new LinuteUser(large).getSocialFacebook());
        assertEquals("large B", updated(large).getSocialFacebook());
    }

    @Test
    public void everythingCanBeMissing() {
        for (LinuteUser user : bothWays(new JSONObject())) {
            for (String text : texts(user)) assertNull(text);
            assertNull(user.getSocialFacebook());
            assertNull(user.getCollegeName());
            assertNull(user.getCollegeId());
            assertEquals(0, user.getSex());
            assertEquals(0, user.getPosts());
            assertEquals(0, user.getFollowers());
            assertEquals(0, user.getFollowing());
            assertFalse(user.isSubscribed());
            assertFalse(user.isBlocked());
            assertFalse(user.allowsAnonChat());
            assertFalse(user.getIsCompany());
            assertEquals("", user.getFriend());
            assertEquals("", user.getFriendship());
            assertTrue(user.isInformationLoaded());
        }
    }

    /** Oddity: Android reads a JSON null as the text "null". */
    @Test
    public void aNullIsReadAsText() throws Exception {
        JSONObject json = json();
        for (String key : TEXTS) json.put(key, JSONObject.NULL);
        for (String key : new String[]{"sex", "numberOfEvents", "numberOfFollowers", "numberOfFollowing", "isSubscribed",
                "isCompany", "isBlocked", "allowsAnonChat", "college", "friend"}) json.put(key, JSONObject.NULL);

        for (LinuteUser user : bothWays(json)) {
            for (String text : texts(user)) assertEquals("null", text);
            assertEquals(0, user.getSex() + user.getPosts() + user.getFollowers() + user.getFollowing());
            assertFalse(user.isSubscribed() || user.getIsCompany() || user.isBlocked() || user.allowsAnonChat());
            assertNull(user.getCollegeName());
            assertNull(user.getCollegeId());
            assertEquals("", user.getFriend());
            assertEquals("", user.getFriendship());
        }
    }

    private static void assertFriend(LinuteUser user, String friend, String friendship) {
        assertEquals(friend, user.getFriend());
        assertEquals(friendship, user.getFriendship());
    }

    /** Oddity: a new user keeps a friend that was removed, an updated one does not. */
    @Test
    public void aRemovedFriend() throws Exception {
        JSONObject json = new JSONObject().put("friend", friend().put("status", "removed"));
        assertFriend(new LinuteUser(json), "friend", "friendship");
        assertFriend(updated(json), "", "");
    }

    /** Oddity: a new user does not look at the status, an update needs one. */
    @Test
    public void aFriendWithoutAStatus() throws Exception {
        JSONObject friend = friend();
        friend.remove("status");
        JSONObject json = new JSONObject().put("friend", friend);
        assertFriend(new LinuteUser(json), "friend", "friendship");
        assertFriend(updated(json), "", "");
    }

    @Test
    public void aFriendThatCannotBeRead() throws Exception {
        for (Object friend : new Object[]{"", "an id", 5}) {
            for (LinuteUser user : bothWays(new JSONObject().put("friend", friend))) assertFriend(user, "", "");
        }

        JSONObject noUser = friend();
        noUser.remove("user");
        for (LinuteUser user : bothWays(new JSONObject().put("friend", noUser))) assertFriend(user, "", "");

        JSONObject noId = friend();
        noId.remove("id");
        for (LinuteUser user : bothWays(new JSONObject().put("friend", noId))) assertFriend(user, "friend", "");
    }

    /** Oddity: everything else is emptied when the answer leaves it out. */
    @Test
    public void anUpdateKeepsOnlyTheCollege() throws Exception {
        LinuteUser user = new LinuteUser(json());

        user.updateUserInformation(new JSONObject());

        assertEquals("college name", user.getCollegeName());
        assertEquals("college id", user.getCollegeId());
        for (String text : texts(user)) assertNull(text);
        assertEquals(0, user.getSex() + user.getPosts() + user.getFollowers() + user.getFollowing());
        assertFalse(user.isSubscribed());
        assertFalse(user.getIsCompany());
        assertFriend(user, "", "");

        user.updateUserInformation(new JSONObject().put("college", new JSONObject().put("name", "other")));
        assertEquals("other", user.getCollegeName());
        assertNull(user.getCollegeId());
    }

    @Test
    public void anEmptyUserHasNoIdAndIsNotLoaded() {
        LinuteUser user = new LinuteUser();

        assertNull(user.getUserID());
        assertEquals("", user.getFirstName());
        assertNull(user.getLastName());
        assertNull(user.getStatus());
        assertNull(user.getProfileImage());
        assertNull(user.getPoints());
        assertNull(user.getCollegeName());
        assertFriend(user, "", "");
        assertEquals(0, user.getPosts());
        assertFalse(user.isSubscribed());
        assertFalse(user.isBlocked());
        assertFalse(user.isInformationLoaded());
    }

    @Test
    public void theSignedInUserComesFromThePhone() {
        Context context = ApplicationProvider.getApplicationContext();
        SharedPreferences.Editor editor = context
                .getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit().clear();
        for (String key : new String[]{"profileImage", "firstName", "lastName", "status", "collegeName", "collegeId",
                "userID", "userToken", "points", "email", "dob"}) editor.putString(key, "my " + key);
        editor.putInt("posts", 1).putInt("followers", 2).putInt("following", 3).commit();

        LinuteUser user = LinuteUser.getDefaultUser(context);

        assertEquals("my profileImage", user.getProfileImage());
        assertEquals("my firstName", user.getFirstName());
        assertEquals("my lastName", user.getLastName());
        assertEquals("my status", user.getStatus());
        assertEquals("my collegeName", user.getCollegeName());
        assertEquals("my collegeId", user.getCollegeId());
        assertEquals("my userID", user.getUserID());
        assertEquals("my userToken", user.getUserToken());
        assertEquals("my points", user.getPoints());
        assertEquals(1, user.getPosts());
        assertEquals(2, user.getFollowers());
        assertEquals(3, user.getFollowing());
        assertTrue(user.isInformationLoaded());
        assertFalse(user.isSubscribed());
        assertFalse(user.isBlocked());
        assertNull("not taken over", user.getEmail());
        assertNull("not taken over", user.getDob());
    }

    @Test
    public void nobodySignedInIsAnEmptyUser() {
        Context context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit().clear().commit();

        LinuteUser user = LinuteUser.getDefaultUser(context);

        for (String text : new String[]{user.getProfileImage(), user.getFirstName(), user.getLastName(),
                user.getStatus(), user.getCollegeName(), user.getCollegeId(), user.getUserID(), user.getUserToken()}) {
            assertEquals("", text);
        }
        assertEquals("0", user.getPoints());
        assertEquals(0, user.getPosts() + user.getFollowers() + user.getFollowing());
        assertTrue(user.isInformationLoaded());
    }

    @Test
    public void everyTextCanChangeAndCanBeNull() {
        LinuteUser user = new LinuteUser();
        for (String value : new String[]{"a", null}) {
            user.setFirstName(value);
            user.setLastName(value);
            user.setPhone(value);
            user.setSocialFacebook(value);
            user.setStatus(value);
            user.setProfileImage(value);
            user.setDob(value);
            user.setRegistrationDate(value);
            user.setIsBanned(value);
            user.setIsDeleted(value);
            user.setEmail(value);
            user.setRegistrationType(value);
            user.setUserName(value);
            user.setUserID(value);
            user.setCollegeName(value);
            user.setCollegeId(value);
            user.setFriend(value);
            user.setFriendship(value);
            user.setUserToken(value);
            user.setPoints(value);

            for (String text : new String[]{user.getFirstName(), user.getLastName(), user.getPhone(),
                    user.getSocialFacebook(), user.getStatus(), user.getProfileImage(), user.getDob(),
                    user.getRegistrationDate(), user.getIsBanned(), user.getIsDeleted(), user.getEmail(),
                    user.getRegistrationType(), user.getUserName(), user.getUserID(), user.getCollegeName(),
                    user.getCollegeId(), user.getFriend(), user.getFriendship(), user.getUserToken(),
                    user.getPoints()}) {
                assertEquals(value, text);
            }
        }
    }

    @Test
    public void numbersAndSwitchesCanChange() {
        LinuteUser user = new LinuteUser();

        user.setSex(1);
        user.setPosts(2);
        user.setFollowers(3);
        user.setFollowing(4);
        assertEquals(1, user.getSex());
        assertEquals(2, user.getPosts());
        assertEquals(3, user.getFollowers());
        assertEquals(4, user.getFollowing());

        user.setSubscribed(true);
        assertTrue(user.isSubscribed());
        assertFalse(user.isBlocked());
        user.setBlocked(true);
        assertTrue(user.isBlocked());
        assertFalse(user.isInformationLoaded());
        user.setInformationLoaded(true);
        assertTrue(user.isInformationLoaded());
    }

    @Test
    public void theCollegeOfAnAnswer() throws Exception {
        CollegeNameAndID college = LinuteUser.getCollegeFromJson(json());
        assertEquals("college name", college.getCollegeName());
        assertEquals("college id", college.getCollegeId());

        assertNull(LinuteUser.getCollegeFromJson(new JSONObject()));
        assertNull(LinuteUser.getCollegeFromJson(new JSONObject().put("college", JSONObject.NULL)));
        assertNull(LinuteUser.getCollegeFromJson(new JSONObject().put("college", "an id")));
        for (String key : new String[]{"id", "name"}) {
            JSONObject json = json();
            json.getJSONObject("college").remove(key);
            assertNull(key, LinuteUser.getCollegeFromJson(json));
        }
    }
}
