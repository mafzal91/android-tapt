package com.linute.linute.LoginAndSignup.SignUpFragments.CollegeSearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;

/**
 * The public college list may leave out includedEmails and excludedEmails. A college without
 * them must still parse; before, getJSONArray threw and the college was skipped.
 */
@RunWith(AndroidJUnit4.class)
public class CollegeEmailListTest {

    @Test
    public void missingListIsEmpty() throws Exception {
        JSONObject college = new JSONObject().put("name", "Some College");

        assertTrue(SignUpCollegeSearch.emailList(college, "includedEmails").isEmpty());
        assertTrue(SignUpCollegeSearch.emailList(college, "excludedEmails").isEmpty());
    }

    @Test
    public void listIsRead() throws Exception {
        JSONObject college = new JSONObject()
                .put("includedEmails", new JSONArray().put("@example.edu").put("@mail.example.edu"));

        assertEquals(Arrays.asList("@example.edu", "@mail.example.edu"),
                SignUpCollegeSearch.emailList(college, "includedEmails"));
    }
}
