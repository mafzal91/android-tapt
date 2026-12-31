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

import androidx.fragment.app.Fragment;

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

/** Someone whose account has no college can log out, or write to support. Only staff can also pick a college. */
@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class)
public class CollegePickerWayOutTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    /** What someone without a college sees, unless they are staff. */
    private static Activity locked() {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true).putBoolean("isStaff", false).commit();
        return Robolectric.buildActivity(CollegePickerActivity.class).setup().get();
    }

    private static Activity picker() {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true).putBoolean("isStaff", true).commit();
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

    private static PreferenceFragment settings() {
        Activity settings = Robolectric.buildActivity(SettingActivity.class).setup().get();
        PreferenceFragment list = new SettingActivity.LinutePreferenceFragment();
        settings.getFragmentManager().beginTransaction().add(list, "under test").commit();
        settings.getFragmentManager().executePendingTransactions();
        return list;
    }

    private static void assertOpensMail(Activity activity, TextView text) {
        Spanned words = (Spanned) text.getText();
        URLSpan[] links = words.getSpans(0, words.length(), URLSpan.class);
        assertEquals(1, links.length);
        assertEquals(LinuteConstants.SUPPORT_EMAIL,
                words.subSequence(words.getSpanStart(links[0]), words.getSpanEnd(links[0])).toString());
        links[0].onClick(text);
        assertEquals(Uri.parse("mailto:" + LinuteConstants.SUPPORT_EMAIL),
                shadowOf(activity).getNextStartedActivity().getData());
    }

    @Test
    public void withoutACollegeThereIsNoSearch() {
        Activity locked = locked();
        assertNull(locked.findViewById(R.id.collegePicker_search_view));
        assertNull(locked.findViewById(R.id.collegePicker_recycler_view));

        TextView title = locked.findViewById(R.id.noCollege_title);
        assertTrue(title.isShown());
        assertEquals(locked.getString(R.string.no_college_title), title.getText().toString());
        TextView text = locked.findViewById(R.id.noCollege_text);
        assertTrue(text.isShown());
        assertEquals(locked.getString(R.string.no_college_text, LinuteConstants.SUPPORT_EMAIL), text.getText().toString());
        assertOpensMail(locked, text);
    }

    @Test
    public void withoutACollegeTheyCanLogOut() throws Exception {
        keepATempPhone();
        Activity locked = locked();
        View button = locked.findViewById(R.id.noCollege_log_out);
        assertTrue(button.isShown());
        button.performClick();
        assertLoggedOut(locked);
    }

    @Test
    public void staffCanSearch() {
        Activity picker = picker();
        assertTrue(picker.findViewById(R.id.collegePicker_search_view).isShown());
        assertNull(picker.findViewById(R.id.noCollege_text));
    }

    @Test
    public void onlyStaffChangeTheCollegeInTheSettings() {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true).commit();
        assertNull("an account from before this was saved", settings().findPreference("change_college"));
        FakeServer.preferences().edit().putBoolean("isStaff", false).commit();
        assertNull(settings().findPreference("change_college"));

        FakeServer.preferences().edit().putBoolean("isStaff", true).commit();
        PreferenceFragment list = settings();
        Preference change = list.findPreference("change_college");
        change.getOnPreferenceClickListener().onPreferenceClick(change);
        assertEquals(CollegePickerActivity.class.getName(),
                shadowOf(list.getActivity()).getNextStartedActivity().getComponent().getClassName());
    }

    /** Signs in with this answer, and gives the screen that comes next. */
    private String signIn(String answer) throws Exception {
        PreLoginActivity activity = Robolectric.buildActivity(PreLoginActivity.class).setup().get();
        activity.selectSignIn();
        activity.getSupportFragmentManager().executePendingTransactions();
        Fragment signIn = activity.getSupportFragmentManager().findFragmentById(R.id.login_activity_fragment_frame);
        mServer.answer(200, answer);
        ReflectionHelpers.callInstanceMethod(signIn, "checkCredentialsWithDB",
                ClassParameter.from(String.class, "someone@example.com"), ClassParameter.from(String.class, "password"));
        for (int i = 0; i < 500; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            Intent next = shadowOf(activity).getNextStartedActivity();
            if (next != null) return next.getComponent().getClassName();
            Thread.sleep(10);
        }
        throw new AssertionError("nothing opened");
    }

    @Test
    public void signingInSaysWhoIsStaff() throws Exception {
        String picker = CollegePickerActivity.class.getName();
        assertEquals(picker, signIn("{\"college\":null,\"isAdmin\":false,\"isModerator\":true}"));
        assertTrue(FakeServer.preferences().getBoolean("isStaff", false));
        assertEquals(picker, signIn("{\"college\":null,\"isAdmin\":true,\"isModerator\":false}"));
        assertTrue(FakeServer.preferences().getBoolean("isStaff", false));
        assertEquals(picker, signIn("{\"college\":null,\"isAdmin\":false,\"isModerator\":false}"));
        assertFalse(FakeServer.preferences().getBoolean("isStaff", true));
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
        PreferenceFragment list = settings();
        Preference logOut = list.findPreference("logout");
        logOut.getOnPreferenceClickListener().onPreferenceClick(logOut);
        assertLoggedOut(list.getActivity());
    }

    @Test
    public void theAddressOpensTheMailApp() {
        Activity picker = picker();
        TextView help = picker.findViewById(R.id.collegePicker_help);
        assertTrue(help.isShown());
        assertEquals("Stuck here? Write to us at " + LinuteConstants.SUPPORT_EMAIL + " and we'll sort it out.",
                help.getText().toString());

        assertOpensMail(picker, help);
    }

    /** From the settings. */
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
