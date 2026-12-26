package com.linute.linute.MainContent.SendTo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class SendToItemTest {

    private static SendToItem person(String id, String name) {
        return new SendToItem(SendToItem.TYPE_PERSON, name, id, "picture.jpg");
    }

    @Test
    public void keepsItsValues() {
        SendToItem item = new SendToItem(SendToItem.TYPE_TREND, "Finals", "9", "finals.jpg");

        assertEquals(SendToItem.TYPE_TREND, item.getType());
        assertEquals("Finals", item.getName());
        assertEquals("9", item.getId());
        assertEquals("finals.jpg", item.getImage());
    }

    @Test
    public void startsUnchecked() {
        SendToItem item = person("1", "Jo");
        assertFalse(item.isChecked());

        item.setChecked(true);
        assertTrue(item.isChecked());

        item.setChecked(false);
        assertFalse(item.isChecked());
    }

    @Test
    public void onlyTheIdCountsWhenComparing() {
        SendToItem checked = person("1", "Jo");
        checked.setChecked(true);
        Set<SendToItem> items = new HashSet<>();
        items.add(checked);

        assertTrue(items.contains(person("1", "Other name")));
        assertTrue(items.contains(new SendToItem(SendToItem.TYPE_CAMPUS, "Campus", "1", "")));
        assertFalse(items.contains(person("2", "Jo")));
        assertNotEquals(checked, "1");
        assertNotEquals(checked, null);
        assertEquals("1".hashCode(), checked.hashCode());
    }

    @Test
    public void typeNumbersStayTheSame() {
        assertEquals(0, SendToItem.TYPE_PERSON);
        assertEquals(1, SendToItem.TYPE_TREND);
        assertEquals(2, SendToItem.TYPE_CAMPUS);
    }
}
