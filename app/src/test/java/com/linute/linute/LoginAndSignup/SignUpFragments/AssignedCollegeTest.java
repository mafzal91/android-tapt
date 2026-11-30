package com.linute.linute.LoginAndSignup.SignUpFragments;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.linute.linute.LoginAndSignup.College;

import org.json.JSONObject;
import org.junit.Test;

// Reading assignedCollege from a correct sign-up code's confirm-pincode response.
public class AssignedCollegeTest {

    @Test
    public void readsTheInvitesCollege() throws Exception {
        JSONObject response = new JSONObject(
                "{\"confirm\": true, \"assignedCollege\": {\"id\": \"c1\", \"name\": \"Some College\"}}");

        College college = SignUpPinFragment.assignedCollege(response);

        assertEquals("c1", college.getCollegeId());
        assertEquals("Some College", college.getCollegeName());
    }

    @Test
    public void nullMeansTheInviteHasNoCollege() throws Exception {
        assertNull(SignUpPinFragment.assignedCollege(
                new JSONObject("{\"confirm\": true, \"assignedCollege\": null}")));
    }

    // A server without the field: show the college step as before.
    @Test
    public void missingMeansNoCollege() throws Exception {
        assertNull(SignUpPinFragment.assignedCollege(new JSONObject("{\"confirm\": true}")));
    }

    @Test
    public void aCollegeWithoutAnIdIsNone() throws Exception {
        assertNull(SignUpPinFragment.assignedCollege(
                new JSONObject("{\"confirm\": true, \"assignedCollege\": {\"name\": \"Some College\"}}")));
        assertNull(SignUpPinFragment.assignedCollege(
                new JSONObject("{\"confirm\": true, \"assignedCollege\": {\"id\": null, \"name\": \"Some College\"}}")));
        assertNull(SignUpPinFragment.assignedCollege(
                new JSONObject("{\"confirm\": true, \"assignedCollege\": {\"id\": \"\"}}")));
    }

    @Test
    public void aMissingNameIsEmpty() throws Exception {
        College college = SignUpPinFragment.assignedCollege(
                new JSONObject("{\"confirm\": true, \"assignedCollege\": {\"id\": \"c1\", \"name\": null}}"));

        assertEquals("c1", college.getCollegeId());
        assertEquals("", college.getCollegeName());
    }
}
