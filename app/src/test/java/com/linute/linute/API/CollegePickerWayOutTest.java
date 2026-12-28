package com.linute.linute.API;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Looper;
import android.preference.Preference;
import android.preference.PreferenceFragment;
import android.text.Spanned;
import android.text.style.URLSpan;
import android.view.View;
import android.widget.TextView;

import com.linute.linute.LoginAndSignup.CollegePickerActivity;
import com.linute.linute.LoginAndSignup.PreLoginActivity;
import com.linute.linute.MainContent.MainActivity;
import com.linute.linute.MainContent.Settings.SettingActivity;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import java.util.concurrent.CountDownLatch;

import okhttp3.Request;

/** Someone whose account has no college can log out of the college picker, or write to support. */
@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class)
public class CollegePickerWayOutTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    private static Activity picker() {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true).commit();
        return Robolectric.buildActivity(CollegePickerActivity.class).setup().get();
    }

    private void assertLoggedOut(Activity activity) throws Exception {
        // A screen may have asked for something else first
        Request request = mServer.next();
        while (!request.method().equals("DELETE")) request = mServer.next();
        assertEquals(FakeServer.ROOT + "devices/", request.url().toString());
        assertEquals(FakeServer.sorted("{\"udid\":\"device\"}"), FakeServer.sorted(FakeServer.body(request)));
        assertEquals("with the login it had", API_Methods.authorization("token"), request.header("authorization"));

        SharedPreferences saved = FakeServer.preferences();
        assertFalse(saved.getBoolean("isLoggedIn", true));
        assertNull(saved.getString("userID", null));
        assertNull(saved.getString("userToken", null));
        assertNull(FakeServer.context().getSharedPreferences(LinuteConstants.SHARED_TEMP_NAME, Context.MODE_PRIVATE)
                .getString("tempPhone", null));

        Intent next = shadowOf(activity).getNextStartedActivity();
        assertEquals(PreLoginActivity.class.getName(), next.getComponent().getClassName());
        assertEquals("no way back", Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK, next.getFlags());
        assertTrue(activity.isFinishing());
    }

    private static void keepATempPhone() {
        FakeServer.context().getSharedPreferences(LinuteConstants.SHARED_TEMP_NAME, Context.MODE_PRIVATE).edit()
                .putString("tempPhone", "+15555550123").commit();
    }

    @Test
    public void thePickerLogsOut() throws Exception {
        keepATempPhone();
        Activity picker = picker();
        TextView button = picker.findViewById(R.id.collegePicker_log_out);
        assertTrue(button.isShown());
        assertEquals("Log out", button.getText().toString());

        button.performClick();
        assertLoggedOut(picker);
    }

    @Test
    public void theSettingsLogOutTheSameWay() throws Exception {
        keepATempPhone();
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true).commit();
        Activity settings = Robolectric.buildActivity(SettingActivity.class).setup().get();
        PreferenceFragment list = new SettingActivity.LinutePreferenceFragment();
        settings.getFragmentManager().beginTransaction().add(list, "under test").commit();
        settings.getFragmentManager().executePendingTransactions();

        Preference logOut = list.findPreference("logout");
        logOut.getOnPreferenceClickListener().onPreferenceClick(logOut);
        assertLoggedOut(settings);
    }

    @Test
    public void theAddressOpensTheMailApp() {
        Activity picker = picker();
        TextView help = picker.findViewById(R.id.collegePicker_help);
        assertTrue(help.isShown());
        assertEquals("Stuck here? Write to us at " + LinuteConstants.SUPPORT_EMAIL + " and we'll sort it out.",
                help.getText().toString());

        Spanned text = (Spanned) help.getText();
        URLSpan[] links = text.getSpans(0, text.length(), URLSpan.class);
        assertEquals(1, links.length);
        assertEquals(LinuteConstants.SUPPORT_EMAIL,
                text.subSequence(text.getSpanStart(links[0]), text.getSpanEnd(links[0])).toString());
        links[0].onClick(help);
        assertEquals(Uri.parse("mailto:" + LinuteConstants.SUPPORT_EMAIL),
                shadowOf(picker).getNextStartedActivity().getData());
    }

    /** From the settings of a development build. */
    @Test
    public void withACollegeThereIsNeither() {
        FakeServer.preferences().edit().putString("collegeName", "Some College").putString("collegeId", "c1").commit();
        assertFalse(picker().findViewById(R.id.collegePicker_way_out).isShown());
    }

    @Test
    public void nobodyLogsOutWhileTheCollegeIsBeingSaved() {
        Activity picker = picker();
        View button = picker.findViewById(R.id.collegePicker_log_out);
        for (boolean saving : new boolean[]{true, false}) {
            ReflectionHelpers.callInstanceMethod(picker, "showProgressBar", ClassParameter.from(boolean.class, saving));
            assertEquals(!saving, button.isEnabled());
        }
    }

    /** A slow save. Meanwhile Android makes the screen again, as after turning the phone. */
    private Activity saveWhile(boolean theyLogOut) throws Exception {
        CountDownLatch arrives = mServer.lateAnswer(200, "{\"college\":{\"id\":\"c1\",\"name\":\"Some College\"}}");
        Activity old = picker();
        ReflectionHelpers.callInstanceMethod(old, "updateCollege", ClassParameter.from(String.class, "c1"));
        assertEquals("PUT", mServer.next().method());
        Activity picker = picker();
        if (theyLogOut) {
            picker.findViewById(R.id.collegePicker_log_out).performClick();
            assertLoggedOut(picker);
        }

        arrives.countDown();
        for (int i = 0; i < 500 && !mServer.isDone(); i++) Thread.sleep(10);
        assertTrue(mServer.isDone());
        shadowOf(Looper.getMainLooper()).idle();
        return old;
    }

    @Test
    public void aLateAnswerOpensTheApp() throws Exception {
        Activity old = saveWhile(false);
        assertEquals("Some College", FakeServer.preferences().getString("collegeName", null));
        assertEquals("c1", FakeServer.preferences().getString("collegeId", null));
        assertEquals(MainActivity.class.getName(), shadowOf(old).getNextStartedActivity().getComponent().getClassName());
    }

    @Test
    public void afterLoggingOutALateAnswerDoesNothing() throws Exception {
        Activity old = saveWhile(true);
        assertNull(FakeServer.preferences().getString("collegeName", null));
        assertNull(FakeServer.preferences().getString("collegeId", null));
        assertNull(shadowOf(old).getNextStartedActivity());
    }
}
