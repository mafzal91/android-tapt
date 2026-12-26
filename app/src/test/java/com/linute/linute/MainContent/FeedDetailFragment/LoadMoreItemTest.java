package com.linute.linute.MainContent.FeedDetailFragment;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LoadMoreItemTest {

    @Test
    public void isNotLoadingAtFirst() {
        LoadMoreItem item = new LoadMoreItem();
        assertFalse(item.isLoading());

        item.setLoading(true);
        assertTrue(item.isLoading());
    }
}
