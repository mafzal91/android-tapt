package com.linute.linute.API;

import static com.linute.linute.API.FakeServer.IGNORE;
import static com.linute.linute.API.FakeServer.context;
import static org.junit.Assert.assertEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.util.Collections;

/** What the login, sign-up and account requests send. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class LSDKUserTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    @Test
    public void token() {
        assertEquals("token", new LSDKUser(context()).getToken());

        FakeServer.preferences().edit().clear().commit();
        assertEquals("", new LSDKUser(context()).getToken());
    }

    @Test
    public void beforeLogin_nothingIsSigned() throws Exception {
        LSDKUser user = new LSDKUser(context());

        user.isUniqueEmail("jo@tapt.test", IGNORE);
        mServer.assertSentUnsigned("POST", "users/is-unique-email/", "{\"email\":\"jo@tapt.test\"}");

        user.isUniquePhone("555", IGNORE);
        mServer.assertSentUnsigned("POST", "users/is-unique-phone/", "{\"phone\":\"555\"}");

        user.createUser(Collections.singletonMap("firstName", "Jo"), IGNORE);
        mServer.assertSentUnsigned("POST", "users/", "{\"firstName\":\"Jo\"}");

        user.loginUserWithEmail("jo@tapt.test", "pass word", IGNORE);
        mServer.assertSentUnsigned("POST", "users/authorization-email/",
                "{\"email\":\"jo@tapt.test\",\"password\":\"pass word\"}");

        user.getConfirmationCodeForPhone("555", IGNORE);
        mServer.assertSentUnsigned("POST", "users/confirm-phone/", "{\"phone\":\"555\"}");

        user.resetPassword("jo@tapt.test", IGNORE);
        mServer.assertSentUnsigned("POST", "users/reset-password-email/", "{\"email\":\"jo@tapt.test\"}");

        user.resetPassword("jo@tapt.test", "1234", "secret", IGNORE);
        mServer.assertSentUnsigned("POST", "users/reset-password/",
                "{\"email\":\"jo@tapt.test\",\"pinCode\":\"1234\",\"password\":\"secret\"}");
    }

    @Test
    public void pinCodes() throws Exception {
        LSDKUser user = new LSDKUser(context());

        user.getConfirmationCodeForEmail("jo@tapt.test", "Jo", "Doe", IGNORE);
        mServer.assertSent("POST", "users/confirm-email/",
                "{\"email\":\"jo@tapt.test\",\"firstName\":\"Jo\",\"lastName\":\"Doe\"}");

        user.checkPincode("jo@tapt.test", "1234", IGNORE);
        mServer.assertSent("POST", "users/confirm-pincode/", "{\"email\":\"jo@tapt.test\",\"pinCode\":\"1234\"}");

        user.checkSignUpPincode("jo@tapt.test", "1234", IGNORE);
        mServer.assertSent("POST", "users/confirm-pincode/",
                "{\"email\":\"jo@tapt.test\",\"pinCode\":\"1234\",\"signUp\":true}");

        user.checkPhonePincode("555", "1234", IGNORE);
        mServer.assertSent("POST", "users/confirm-pincode/", "{\"phone\":\"555\",\"pinCode\":\"1234\"}");
    }

    @Test
    public void missingValues_areSentAsNull() throws Exception {
        LSDKUser user = new LSDKUser(context());

        // the email is cleared when the user goes back to enter another one
        user.checkPincode(null, "1234", IGNORE);
        mServer.assertSent("POST", "users/confirm-pincode/", "{\"email\":null,\"pinCode\":\"1234\"}");

        user.checkSignUpPincode(null, "1234", IGNORE);
        mServer.assertSent("POST", "users/confirm-pincode/", "{\"email\":null,\"pinCode\":\"1234\",\"signUp\":true}");

        user.resetPassword(null, "1234", "secret", IGNORE);
        mServer.assertSentUnsigned("POST", "users/reset-password/",
                "{\"email\":null,\"pinCode\":\"1234\",\"password\":\"secret\"}");

        user.getConfirmationCodeForEmail(null, null, null, IGNORE);
        mServer.assertSent("POST", "users/confirm-email/", "{\"email\":null,\"firstName\":null,\"lastName\":null}");

        user.createUser(Collections.singletonMap("lastName", null), IGNORE);
        mServer.assertSentUnsigned("POST", "users/", "{\"lastName\":null}");

        user.reportUser(0, null, IGNORE);
        mServer.assertSent("POST", "reports/", "{\"user\":null,\"reason\":0}");
    }

    @Test
    public void profile() throws Exception {
        LSDKUser user = new LSDKUser(context());

        user.getProfileInfo("them", IGNORE);
        mServer.assertGet("users/them");

        user.getProfileInfo(null, IGNORE);
        mServer.assertGet("users");

        user.getUserActivities("them", -1, 20, IGNORE);
        mServer.assertGet("activities", "action[0]=posted status", "action[1]=posted photo", "action[2]=posted video",
                "limit=20", "owner=them");

        user.getUserActivities("them", 0, 20, IGNORE);
        mServer.assertGet("activities", "action[0]=posted status", "action[1]=posted photo", "action[2]=posted video",
                "limit=20", "owner=them", "skip=0");
    }

    @Test
    public void update() throws Exception {
        LSDKUser user = new LSDKUser(context());

        // every screen passes null for the second one, and it isn't used
        user.updateUserInfo(Collections.singletonMap("status", "hi"), null, IGNORE);
        mServer.assertSent("PUT", "users/me/", "{\"status\":\"hi\"}");

        user.updateUserInfo(Collections.singletonMap("status", "hi"), "jo@tapt.test", IGNORE);
        mServer.assertSent("PUT", "users/me/", "{\"status\":\"hi\"}");
    }

    @Test
    public void update_readsTheUserWhenSent_butTheTokenWhenMade() throws Exception {
        LSDKUser user = new LSDKUser(context());
        FakeServer.preferences().edit().putString("userID", "new me").putString("userToken", "new token").commit();

        user.updateUserInfo(Collections.singletonMap("status", "hi"), null, IGNORE);
        mServer.assertSentAs("token", "PUT", "users/new%20me/", "{\"status\":\"hi\"}");

        user.deactivateAccount(IGNORE);
        mServer.assertSentAs("token", "PUT", "users/new%20me/", "{\"isDeactivated\":\"true\"}");
    }

    @Test
    public void changePassword_usesTheGivenToken() throws Exception {
        new LSDKUser(context()).changePassword("other", "u1", "secret", IGNORE);
        mServer.assertSentAs("other", "PUT", "users/u1/", "{\"password\":\"secret\"}");
    }

    @Test
    public void account() throws Exception {
        LSDKUser user = new LSDKUser(context());

        user.updateLocation(Collections.singletonMap("lat", 1.5), IGNORE);
        mServer.assertSent("POST", "geo/", "{\"lat\":1.5}");

        user.reportUser(1, "them", IGNORE);
        mServer.assertSent("POST", "reports/", "{\"user\":\"them\",\"reason\":1}");

        user.getBlockedUsers(IGNORE);
        mServer.assertSent("POST", "users/blocked/", "{}");

        user.deactivateAccount(IGNORE);
        mServer.assertSent("PUT", "users/me/", "{\"isDeactivated\":\"true\"}");
    }

    @Test
    public void feedback() throws Exception {
        new LSDKUser(context()).sendFeedback("Nice", IGNORE);
        mServer.assertSent("POST", "feedbacks/",
                "{\"owner\":\"me\",\"fullName\":\" \",\"email\":\"\",\"text\":\"Nice\"}");

        FakeServer.preferences().edit().putString("firstName", "Jo").putString("lastName", "Doe")
                .putString("email", "jo@tapt.test").commit();
        new LSDKUser(context()).sendFeedback("Nice", IGNORE);
        mServer.assertSent("POST", "feedbacks/",
                "{\"owner\":\"me\",\"fullName\":\"Jo Doe\",\"email\":\"jo@tapt.test\",\"text\":\"Nice\"}");
    }
}
