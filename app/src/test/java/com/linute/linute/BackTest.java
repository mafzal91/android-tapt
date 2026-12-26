package com.linute.linute;

import static android.app.Activity.RESULT_CANCELED;
import static android.app.Activity.RESULT_OK;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.window.OnBackInvokedCallback;

import androidx.activity.ComponentActivity;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.API.API_Methods;
import com.linute.linute.LoginAndSignup.PreLoginActivity;
import com.linute.linute.LoginAndSignup.SignUpFragments.SignUpParentFragment;
import com.linute.linute.MainContent.CreateContent.CreateStatusActivity;
import com.linute.linute.MainContent.MainActivity;
import com.linute.linute.MainContent.Settings.ChangePhoneActivity;
import com.linute.linute.MainContent.Settings.EditNameFragment;
import com.linute.linute.MainContent.Settings.EditProfileInfoActivity;
import com.linute.linute.ProfileCamera.ProfileCameraActivity;
import com.linute.linute.Socket.TaptSocket;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import androidx.work.testing.WorkManagerTestInitHelper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.util.ReflectionHelpers;

/** What back does on the screens that don't just close. Android 16 no longer calls onBackPressed. */
@RunWith(AndroidJUnit4.class)
public class BackTest {

    @Before
    public void signIn() {
        ApplicationProvider.getApplicationContext()
                .getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean("isLoggedIn", true)
                .putString("userToken", "token")
                .putString("userID", "user")
                .putString("collegeId", "college")
                .putString("collegeName", "College")
                .commit();
        // Sent as a header, and not set on the JVM
        Settings.Secure.putString(ApplicationProvider.getApplicationContext().getContentResolver(),
                Settings.Secure.ANDROID_ID, "device");
        API_Methods.HOST = "127.0.0.1";
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext());
        TaptSocket.clear();
    }

    @Test
    public void mainClosesTheDrawerThenPopsThenFinishes() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        FragmentManager fragments = activity.getSupportFragmentManager();
        fragments.executePendingTransactions();
        activity.addFragmentToContainer(new Fragment());
        fragments.executePendingTransactions();
        assertEquals(2, fragments.getBackStackEntryCount());

        DrawerLayout drawer = activity.findViewById(R.id.mainActivity_drawerLayout);
        View menu = activity.findViewById(R.id.mainActivity_navigation_view);
        drawer.openDrawer(menu, false);
        back(activity);
        assertEquals(2, fragments.getBackStackEntryCount());
        drawer.closeDrawer(menu, false);

        back(activity);
        assertEquals(1, fragments.getBackStackEntryCount());
        assertFalse(activity.isFinishing());

        // The feed itself stays on the stack, or the last thing seen would be an empty screen
        back(activity);
        assertEquals(1, fragments.getBackStackEntryCount());
        assertTrue(activity.isFinishing());
    }

    @Test
    public void mainStillDecidesAfterComingBackFromAnotherScreen() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        controller.pause().stop().restart().start().resume();
        MainActivity activity = controller.get();

        back(activity);

        assertEquals(1, activity.getSupportFragmentManager().getBackStackEntryCount());
        assertTrue(activity.isFinishing());
    }

    @Test
    public void signUpGoesBackOneStepAtATime() {
        PreLoginActivity activity = Robolectric.buildActivity(PreLoginActivity.class).setup().get();
        activity.selectedSignup();
        activity.getSupportFragmentManager().executePendingTransactions();
        SignUpParentFragment signUp = (SignUpParentFragment) activity.getSupportFragmentManager()
                .findFragmentById(R.id.login_activity_fragment_frame);
        signUp.addFragment(new Fragment(), "step");
        signUp.getChildFragmentManager().executePendingTransactions();

        back(activity);
        assertEquals(0, signUp.getChildFragmentManager().getBackStackEntryCount());
        assertEquals(1, activity.getSupportFragmentManager().getBackStackEntryCount());

        back(activity);
        assertEquals(0, activity.getSupportFragmentManager().getBackStackEntryCount());
        assertFalse(activity.isFinishing());

        back(activity);
        assertTrue(activity.isFinishing());
    }

    @Test
    public void editProfileReportsAChange() {
        EditProfileInfoActivity activity = Robolectric.buildActivity(EditProfileInfoActivity.class).setup().get();
        activity.addFragmentToStack(new EditNameFragment());
        activity.getFragmentManager().executePendingTransactions();
        assertEquals(RESULT_CANCELED, shadowOf(activity).getResultCode());

        activity.setMainActivityNeedsToUpdate(true);
        back(activity);
        assertEquals(0, activity.getFragmentManager().getBackStackEntryCount());
        assertFalse(activity.isFinishing());

        back(activity);
        assertTrue(activity.isFinishing());
        assertEquals(RESULT_OK, shadowOf(activity).getResultCode());
    }

    @Test
    public void changePhoneStaysWhileARequestRuns() {
        ChangePhoneActivity activity = Robolectric.buildActivity(ChangePhoneActivity.class).setup().get();
        View progress = activity.findViewById(R.id.changePhone_progressbar1);

        progress.setVisibility(View.VISIBLE);
        back(activity);
        assertFalse(activity.isFinishing());

        progress.setVisibility(View.GONE);
        back(activity);
        assertTrue(activity.isFinishing());
    }

    @Test
    public void profileGalleryLeavesFromTheConfirmStepToo() {
        ProfileCameraActivity activity = Robolectric.buildActivity(ProfileCameraActivity.class,
                new Intent().putExtra(ProfileCameraActivity.TYPE_KEY, ProfileCameraActivity.TYPE_GALLERY))
                .setup().get();
        activity.replaceFragment(new Fragment());
        activity.getSupportFragmentManager().executePendingTransactions();

        back(activity);

        assertTrue(activity.isFinishing());
    }

    /** Back while typing goes to the text box first, which used to see it as a key. */
    @Test
    public void statusShowsItsTextWhenBackClosesTheKeyboard() {
        CreateStatusActivity activity = Robolectric.buildActivity(CreateStatusActivity.class).setup().get();
        EditText box = activity.findViewById(R.id.post_create_text);
        box.requestFocus();
        box.setText("Hello");

        Object dispatcher = box.findOnBackInvokedDispatcher();
        ReflectionHelpers.<OnBackInvokedCallback>callInstanceMethod(dispatcher, "getTopCallback").onBackInvoked();

        assertEquals(View.VISIBLE, activity.findViewById(R.id.textView).getVisibility());
        // Hidden, so the next back is no longer its own
        assertFalse(box.hasFocus());
    }

    private static void back(Activity activity) {
        ((ComponentActivity) activity).getOnBackPressedDispatcher().onBackPressed();
        shadowOf(android.os.Looper.getMainLooper()).idle();
    }
}
