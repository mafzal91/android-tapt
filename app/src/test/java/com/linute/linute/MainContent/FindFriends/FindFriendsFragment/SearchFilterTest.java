package com.linute.linute.MainContent.FindFriends.FindFriendsFragment;

import static org.junit.Assert.assertEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.ParcelCopy;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class SearchFilterTest {

    @Test
    public void survivesAParcel() {
        SearchFilter copy = ParcelCopy.of(new SearchFilter("college", "42"));

        assertEquals("college", copy.key);
        assertEquals("42", copy.value);
        assertEquals(2, SearchFilter.CREATOR.newArray(2).length);
    }

    /** Before a college is known, the filter's value is empty. */
    @Test
    public void keepsAnEmptyValue() {
        assertEquals("", ParcelCopy.<SearchFilter>of(new SearchFilter("college", "")).value);
    }
}
