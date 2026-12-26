package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class ObjectIdsTest {

    @Test
    public void startsWithTheTimeAndIsTwelveBytesOfHex() {
        long before = System.currentTimeMillis() / 1000;
        String id = ObjectIds.next();
        long after = System.currentTimeMillis() / 1000;

        assertTrue(id, id.matches("[0-9a-f]{24}"));
        long time = Long.parseLong(id.substring(0, 8), 16);
        assertTrue(before <= time && time <= after);
    }

    @Test
    public void neverRepeats() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 10000; i++) ids.add(ObjectIds.next());
        assertEquals(10000, ids.size());
    }
}
