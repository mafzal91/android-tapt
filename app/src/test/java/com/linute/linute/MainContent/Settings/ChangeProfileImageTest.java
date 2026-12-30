package com.linute.linute.MainContent.Settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.API.API_Methods;
import com.linute.linute.API.DeviceInfoSingleton;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Saving a new profile picture in the settings, and leaving while it is busy. */
@RunWith(AndroidJUnit4.class)
public class ChangeProfileImageTest {

    private final Context mContext = ApplicationProvider.getApplicationContext();
    private final OkHttpClient mRealClient = API_Methods.CLIENT;
    private final CountDownLatch mAsked = new CountDownLatch(1);
    private final CountDownLatch mAnswer = new CountDownLatch(1);
    private volatile int mCode = 200;

    private ActivityController<EditProfileInfoActivity> mController;
    private EditProfileInfoActivity mActivity;
    private ChangeProfileImageFragment mFragment;

    @Before
    public void setUp() {
        mContext.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
                .putString("userToken", "token").putString("userID", "me").commit();
        Settings.Secure.putString(mContext.getContentResolver(), Settings.Secure.ANDROID_ID, "device");
        // A test before this one can have left a phone without an id, and then nothing can be sent
        ReflectionHelpers.setStaticField(DeviceInfoSingleton.class, "mDeviceInfoSingleton", null);
        API_Methods.HOST = "127.0.0.1";
        API_Methods.CLIENT = new OkHttpClient.Builder().addInterceptor(chain -> {
            mAsked.countDown();
            try {
                mAnswer.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
            }
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(mCode).message("")
                    .body(ResponseBody.create("{\"id\":\"me\"}", MediaType.get("application/json"))).build();
        }).build();

        mController = Robolectric.buildActivity(EditProfileInfoActivity.class).setup();
        mActivity = mController.get();
        mFragment = new ChangeProfileImageFragment();
        mActivity.addFragmentToStack(mFragment);
        mActivity.getFragmentManager().executePendingTransactions();
    }

    @After
    public void tearDown() {
        mAnswer.countDown();
        API_Methods.CLIENT.dispatcher().executorService().shutdown();
        API_Methods.CLIENT = mRealClient;
    }

    private Uri picture() throws Exception {
        File file = new File(mContext.getCacheDir(), "picture.png");
        try (FileOutputStream out = new FileOutputStream(file)) {
            Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        return Uri.fromFile(file);
    }

    private void save(Uri picture) {
        mFragment.onActivityResult(1, Activity.RESULT_OK, new Intent().setData(picture));
        mActivity.findViewById(R.id.changeprofileimage_save_button).performClick();
    }

    private void leave() {
        mActivity.getFragmentManager().popBackStackImmediate();
        assertNull(mFragment.getActivity());
    }

    private static boolean waitFor(BooleanSupplier condition) throws Exception {
        for (int i = 0; i < 500; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            if (condition.getAsBoolean()) return true;
            Thread.sleep(10);
        }
        return false;
    }

    @Test
    public void savingGoesBackToTheList() throws Exception {
        save(picture());
        mAnswer.countDown();
        assertTrue(waitFor(() -> mFragment.getActivity() == null));
        assertEquals(mContext.getString(R.string.data_saved), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void leavingBeforeTheUploadCancelsIt() throws Exception {
        save(picture());
        leave();
        for (int i = 0; i < 50; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(10);
        }
        assertEquals(1, mAsked.getCount());
    }

    @Test
    public void leavingDuringTheUploadStillSaves() throws Exception {
        save(picture());
        assertTrue(waitFor(() -> mAsked.getCount() == 0));
        leave();
        mAnswer.countDown();
        assertTrue(waitFor(() -> mContext.getString(R.string.data_saved).equals(ShadowToast.getTextOfLatestToast())));
    }

    @Test
    public void savingInTheBackgroundGoesBackToTheListOnReturn() throws Exception {
        save(picture());
        assertTrue(waitFor(() -> mAsked.getCount() == 0));
        mController.pause().stop().saveInstanceState(new Bundle());
        mAnswer.countDown();
        assertTrue(waitFor(() -> mContext.getString(R.string.data_saved).equals(ShadowToast.getTextOfLatestToast())));
        assertSame(mActivity, mFragment.getActivity());

        mController.restart().start().resume();
        assertTrue(waitFor(() -> mFragment.getActivity() == null));
    }

    @Test
    public void leavingDuringAFailingUploadDoesNotCrash() throws Exception {
        mCode = 500;
        save(picture());
        assertTrue(waitFor(() -> mAsked.getCount() == 0));
        leave();
        mAnswer.countDown();
        assertTrue(waitFor(() -> ShadowToast.shownToastCount() > 0));
    }

    // Robolectric's own version of this reads anything
    @Implements(MediaStore.Images.Media.class)
    public static class UnreadablePictures {
        @Implementation
        protected static Bitmap getBitmap(ContentResolver resolver, Uri uri) throws IOException {
            throw new IOException("unreadable");
        }
    }

    @Test
    @Config(shadows = UnreadablePictures.class)
    public void aPictureThatCantBeReadSaysSo() throws Exception {
        save(picture());
        assertTrue(waitFor(() -> ShadowToast.shownToastCount() > 0));
        assertEquals(mContext.getString(R.string.crop_open_failed), ShadowToast.getTextOfLatestToast());
        assertTrue(waitFor(() -> mActivity.findViewById(R.id.changeprofileimage_buttons).getVisibility() == View.VISIBLE));
        assertEquals(1, mAsked.getCount());
    }
}
