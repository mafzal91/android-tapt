package com.linute.linute.MainContent

import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.linute.linute.API.API_Methods
import com.linute.linute.MainContent.Chat.RoomsActivityFragment
import com.linute.linute.MainContent.Global.GlobalFragment
import com.linute.linute.MainContent.UpdateFragment.UpdatesFragment
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers

/** Updates, messages and Global are kept while the main screen is there, and no longer. */
@RunWith(AndroidJUnit4::class)
class FreshListsTest {

    @Before
    fun signIn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("isLoggedIn", true)
            .putString("userToken", "token").putString("userID", "me")
            .putString("collegeId", "college").putString("collegeName", "College").commit()
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ANDROID_ID, "device")
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        TaptSocket.clear()
        API_Methods.HOST = "127.0.0.1"
    }

    private fun kept() = listOf(UpdatesFragment.getInstance(), RoomsActivityFragment.getInstance(), GlobalFragment.getInstance())

    @Test
    fun theMainScreenKeepsItsLists() {
        val main = Robolectric.buildActivity(MainActivity::class.java).setup()
        val before = kept()
        main.pause().stop().restart().start().resume()
        before.zip(kept()).forEach { (old, new) -> assertSame(old, new) }
    }

    @Test
    fun aNewMainScreenStartsWithNewLists() {
        val first = Robolectric.buildActivity(MainActivity::class.java).setup()
        val before = kept()
        first.pause().stop().destroy()
        Robolectric.buildActivity(MainActivity::class.java).setup()
        before.zip(kept()).forEach { (old, new) -> assertNotSame(old, new) }
    }

    /** What is tapped opens in the activity that the list was made with. */
    @Test
    fun updatesBelongToTheNewMainScreen() {
        val first = Robolectric.buildActivity(MainActivity::class.java).setup()
        showUpdates(first.get())
        first.pause().stop().destroy()
        val second = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        showUpdates(second)
        val adapter = ReflectionHelpers.getField<Any>(UpdatesFragment.getInstance(), "mUpdatesAdapter")
        assertSame(second, ReflectionHelpers.getField(adapter, "mContext"))
    }

    private fun showUpdates(main: MainActivity) {
        main.addActivityFragment()
        shadowOf(Looper.getMainLooper()).idle()
    }
}
