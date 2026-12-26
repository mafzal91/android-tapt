package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Runs with Android's own org.json, because the one from Maven reads some values differently. */
@RunWith(AndroidJUnit4.class)
public class JsonHelpersTest {

    private static boolean read(String value) throws Exception {
        return JsonHelpers.getBoolean(new JSONObject("{\"key\": " + value + "}"), "key");
    }

    @Test
    public void readsABoolean() throws Exception {
        assertTrue(read("true"));
        assertFalse(read("false"));
    }

    @Test
    public void readsTheWordsTrueAndFalse() throws Exception {
        assertTrue(read("\"true\""));
        assertTrue(read("\"TRUE\""));
        assertFalse(read("\"false\""));
    }

    @Test
    public void anythingElseIsFalse() throws Exception {
        assertFalse(read("null"));
        assertFalse(read("1"));
        assertFalse(read("\"yes\""));
        assertFalse(read("{}"));
        assertFalse(JsonHelpers.getBoolean(new JSONObject(), "key"));
    }
}
