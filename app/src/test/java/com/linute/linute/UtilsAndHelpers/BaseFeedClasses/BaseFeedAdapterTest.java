package com.linute.linute.UtilsAndHelpers.BaseFeedClasses;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BaseFeedAdapterTest {

    // A feed with posts shows them plus a footer; one without shows nothing. So going
    // from 1 post (2 rows) to none (0 rows) removes two rows, not one.
    @Test
    public void removingTheLastPostAlsoRemovesTheFooter() {
        assertEquals(2, BaseFeedAdapter.removedRowCount(0));
    }

    @Test
    public void removingAnyOtherPostRemovesOneRow() {
        assertEquals(1, BaseFeedAdapter.removedRowCount(1));
        assertEquals(1, BaseFeedAdapter.removedRowCount(7));
    }
}
