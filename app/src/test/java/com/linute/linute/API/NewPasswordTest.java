package com.linute.linute.API;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.ViewFlipper;

import com.linute.linute.LoginAndSignup.LinuteLoginFragment;
import com.linute.linute.LoginAndSignup.PreLoginActivity;
import com.linute.linute.MainContent.Settings.ChangePasswordActivity;
import com.linute.linute.R;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;

import java.util.concurrent.Callable;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;

/** What the app says after a new password, and where. */
@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class)
public class NewPasswordTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    private volatile int mStatus = 200;

    /** The fake server always says 200 and "{}". */
    @Before
    public void chooseTheAnswers() {
        OkHttpClient.Builder client = API_Methods.CLIENT.newBuilder();
        client.interceptors().add(0, chain -> chain.proceed(chain.request()).newBuilder().code(mStatus)
                .body(ResponseBody.create("{\"reset\":true}", MediaType.get("application/json"))).build());
        API_Methods.CLIENT = client.build();
    }

    private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
        for (int i = 0; i < 1000; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            if (condition.call()) return;
            Thread.sleep(10);
        }
        throw new AssertionError("never happened: " + what);
    }

    private static String error() {
        return FakeServer.context().getString(R.string.error_communicating_server);
    }

    /** Up to the answer to the new password. */
    private Activity change(int status) throws Exception {
        FakeServer.preferences().edit().putString("email", "me@tapt.test").commit();
        Activity activity = Robolectric.buildActivity(ChangePasswordActivity.class).setup().get();
        EditText field = activity.findViewById(R.id.edit_text);
        TextView button = activity.findViewById(R.id.button);

        button.performClick();
        waitFor("the code step", () -> "Check pin".contentEquals(button.getText()));
        field.setText("1234");
        button.performClick();
        waitFor("the password step", () -> "Change password".contentEquals(button.getText()));
        assertNull("nothing yet", ShadowToast.getTextOfLatestToast());

        field.setText("secret2");
        mStatus = status;
        button.performClick();
        waitFor("a message", () -> ShadowToast.getTextOfLatestToast() != null);
        return activity;
    }

    @Test
    public void afterTheChangeInTheSettings() throws Exception {
        Activity activity = change(200);
        assertEquals("Fresh password, who dis? You're signed out everywhere else.",
                ShadowToast.getTextOfLatestToast());
        assertTrue(activity.isFinishing());
        assertTrue("still signed in here", FakeServer.preferences().contains("userToken"));
    }

    @Test
    public void afterAFailedChangeItSaysOnlyThat() throws Exception {
        change(500);
        assertEquals(error(), ShadowToast.getTextOfLatestToast());
    }

    private PreLoginActivity reset(int status) throws Exception {
        FakeServer.preferences().edit().clear().commit();
        PreLoginActivity activity = Robolectric.buildActivity(PreLoginActivity.class).setup().get();
        activity.selectSignIn();
        shadowOf(Looper.getMainLooper()).idle();
        activity.selectForgotPassword();
        shadowOf(Looper.getMainLooper()).idle();

        ViewFlipper steps = activity.findViewById(R.id.forgotPass_view_flipper);
        ((EditText) activity.findViewById(R.id.forgot_password_email_text)).setText("me@tapt.test");
        activity.findViewById(R.id.forgot_password_verify_email_button).performClick();
        waitFor("the code step", () -> steps.getDisplayedChild() == 1);
        ((EditText) activity.findViewById(R.id.forgotPass_verify_code)).setText("1234");
        activity.findViewById(R.id.forgotPass_verify_code_button).performClick();
        waitFor("the password step", () -> steps.getDisplayedChild() == 2);
        assertNull("nothing yet", ShadowToast.getTextOfLatestToast());

        ((EditText) activity.findViewById(R.id.forgotPas_password_text)).setText("secret2");
        mStatus = status;
        activity.findViewById(R.id.forgotPass_change_password).performClick();
        waitFor("a message", () -> ShadowToast.getTextOfLatestToast() != null);
        return activity;
    }

    private static boolean isOnSignIn(PreLoginActivity activity) {
        shadowOf(Looper.getMainLooper()).idle();
        return activity.getSupportFragmentManager().findFragmentById(R.id.login_activity_fragment_frame)
                instanceof LinuteLoginFragment;
    }

    @Test
    public void afterAResetOnTheSignInScreen() throws Exception {
        PreLoginActivity activity = reset(200);
        assertEquals("New password, clean slate. You're signed out everywhere, so hop back in.",
                ShadowToast.getTextOfLatestToast());
        assertTrue(isOnSignIn(activity));
    }

    @Test
    public void afterAFailedResetItSaysOnlyThat() throws Exception {
        PreLoginActivity activity = reset(500);
        assertEquals(error(), ShadowToast.getTextOfLatestToast());
        assertEquals(false, isOnSignIn(activity));
    }
}
