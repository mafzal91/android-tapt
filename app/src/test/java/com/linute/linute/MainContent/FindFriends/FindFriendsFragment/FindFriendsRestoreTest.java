package com.linute.linute.MainContent.FindFriends.FindFriendsFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.os.Bundle;
import android.os.Parcel;

import androidx.fragment.app.FragmentActivity;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.util.ReflectionHelpers;

/** Find friends when Android closed the app in the background and the user comes back to it. */
@RunWith(AndroidJUnit4.class)
public class FindFriendsRestoreTest {

    private static final String TAG = "find_friends";

    @Test
    public void nameTabComesBack() {
        assertEquals(0, restore().length);
    }

    @Test
    public void campusTabComesBackWithItsFilter() {
        SearchFilter[] filters = restore(new SearchFilter("college", "1234"));

        assertEquals(1, filters.length);
        assertEquals("college", filters[0].key);
        assertEquals("1234", filters[0].value);
    }

    /** Opens the page, closes the app and starts it again. Returns the filters the new page has. */
    private static SearchFilter[] restore(SearchFilter... filters) {
        ActivityController<FragmentActivity> before =
                Robolectric.buildActivity(FragmentActivity.class).create();
        before.get().getSupportFragmentManager().beginTransaction()
                .add(FindFriendsFragment.newInstance(filters), TAG)
                .commitNow();
        Bundle state = new Bundle();
        before.saveInstanceState(state);
        before.destroy();

        FragmentActivity after = Robolectric.buildActivity(FragmentActivity.class)
                .create(throughParcel(state))
                .get();
        FindFriendsFragment page = (FindFriendsFragment)
                after.getSupportFragmentManager().findFragmentByTag(TAG);
        assertNotNull(page);
        return ReflectionHelpers.getField(page, "mSearchFilters");
    }

    /** Android keeps the state as bytes while the app is closed. */
    private static Bundle throughParcel(Bundle state) {
        Parcel out = Parcel.obtain();
        out.writeBundle(state);
        byte[] bytes = out.marshall();
        out.recycle();

        Parcel in = Parcel.obtain();
        in.unmarshall(bytes, 0, bytes.length);
        in.setDataPosition(0);
        Bundle restored = in.readBundle(FindFriendsRestoreTest.class.getClassLoader());
        in.recycle();
        return restored;
    }
}
