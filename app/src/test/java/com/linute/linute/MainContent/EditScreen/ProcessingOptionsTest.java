package com.linute.linute.MainContent.EditScreen;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ProcessingOptionsTest {

    @Test
    public void startsWithTheDefaults() {
        ProcessingOptions options = new ProcessingOptions();

        assertEquals(0, options.topInset);
        assertEquals(0, options.bottomInset);
        assertFalse(options.postAsAnon);
        assertTrue(options.isAnonCommentsDisabled);
        assertTrue(options.filters.isEmpty());
        assertTrue(options.stickers.isEmpty());
        assertEquals("", options.text);
    }

    @Test
    public void theDefaultsAreAlsoConstants() {
        assertFalse(ProcessingOptions.DEFAULT_POST_AS_ANON);
        assertTrue(ProcessingOptions.DEFAULT_ANON_COMMENTS_DISABLED);
        assertEquals("", ProcessingOptions.DEFAULT_TEXT);
    }

    @Test
    public void twoPostsDoNotShareTheirLists() {
        ProcessingOptions first = new ProcessingOptions();
        first.filters.add("warm");
        first.stickers.add("cat");
        ProcessingOptions second = new ProcessingOptions();

        assertNotSame(first.filters, second.filters);
        assertTrue(second.filters.isEmpty());
        assertTrue(second.stickers.isEmpty());
    }
}
