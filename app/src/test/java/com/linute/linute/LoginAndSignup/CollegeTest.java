package com.linute.linute.LoginAndSignup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.ParcelCopy;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Runs with Android's own org.json, because the one from Maven reads some values differently. */
@RunWith(AndroidJUnit4.class)
public class CollegeTest {

    private static College college(String more) throws JSONException {
        return new College(new JSONObject("{'id': '1', 'name': 'Tapt College'" + more + "}"));
    }

    @Test
    public void readsAServerAnswer() throws Exception {
        College college = college(", 'address': '1 Main St', 'city': 'Boston', 'state': 'MA', 'zip': '02115'");

        assertEquals("1", college.getCollegeId());
        assertEquals("Tapt College", college.getCollegeName());
        assertEquals("1 Main St, Boston, MA 02115", college.getAddress());
    }

    @Test
    public void anIncompleteAddressIsLeftOut() throws Exception {
        assertEquals("", college("").getAddress());
        assertEquals("", college(", 'address': '1 Main St', 'city': 'Boston', 'state': 'MA'").getAddress());
    }

    @Test
    public void aNullInTheAddressShowsAsTheWordNull() throws Exception {
        assertEquals("null, Boston, MA 02115",
                college(", 'address': null, 'city': 'Boston', 'state': 'MA', 'zip': '02115'").getAddress());
    }

    @Test
    public void needsAnIdAndAName() {
        assertThrows(JSONException.class, () -> new College(new JSONObject("{'id': '1'}")));
        assertThrows(JSONException.class, () -> new College(new JSONObject("{'name': 'Tapt College'}")));
    }

    @Test
    public void survivesAParcel() {
        College copy = ParcelCopy.of(new College("Tapt College", "1", "1 Main St"));

        assertEquals("Tapt College", copy.getCollegeName());
        assertEquals("1", copy.getCollegeId());
        assertEquals("1 Main St", copy.getAddress());
        assertEquals(2, College.CREATOR.newArray(2).length);
    }
}
