package com.linute.linute.MainContent.Global;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Collections;
import java.util.List;

public class GlobalChoiceItemTest {

    @Test
    public void theHottestAndFriendsTilesShowNoCountUntilOneArrives() {
        List<GlobalChoiceItem> items = GlobalSections.build(
                Collections.<GlobalChoiceItem>emptyList(), Collections.<GlobalChoiceItem>emptyList());

        assertNull(items.get(0).newPostsText());
        assertNull(items.get(1).newPostsText());
    }

    @Test
    public void aKnownCountIsShownWithTheRightNoun() {
        GlobalChoiceItem hot = new GlobalChoiceItem("Hottest", null, GlobalChoiceItem.TYPE_HEADER_HOT);

        hot.setUnread(1);
        assertEquals("1 new post", hot.newPostsText());

        hot.setUnread(5);
        assertEquals("5 new posts", hot.newPostsText());
    }

    @Test
    public void nothingNewShowsNoCount() {
        GlobalChoiceItem friends = new GlobalChoiceItem("Friends", null, GlobalChoiceItem.TYPE_HEADER_FRIEND);

        friends.setUnread(0);
        assertNull(friends.newPostsText());

        friends.setUnread(-1);
        assertNull(friends.newPostsText());
    }
}
