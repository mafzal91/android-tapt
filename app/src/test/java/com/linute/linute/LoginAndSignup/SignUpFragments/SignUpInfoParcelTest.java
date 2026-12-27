package com.linute.linute.LoginAndSignup.SignUpFragments;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.net.Uri;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.LoginAndSignup.College;
import com.linute.linute.ParcelCopy;

import org.junit.Test;
import org.junit.runner.RunWith;

/** What sign-up remembers when Android closes the app in the middle of it. */
@RunWith(AndroidJUnit4.class)
public class SignUpInfoParcelTest {

    @Test
    public void startsEmpty() {
        SignUpInfo info = new SignUpInfo();

        assertEquals("", info.getFirstName());
        assertEquals("", info.getLastName());
        assertEquals("", info.getEmail());
        assertEquals("", info.getPassword());
        assertNull(info.getImage());
        assertNull(info.getCollege());
        assertNull(info.getAssignedCollege());
        assertNull(info.getProof());
    }

    @Test
    public void survivesAParcel() {
        SignUpInfo info = new SignUpInfo();
        info.setFirstName("Jo");
        info.setLastName("Doe");
        info.setEmail("jo@example.com");
        info.setPassword("secret");
        info.setProof("proof");
        info.setImage(Uri.parse("file:///picture.jpg"));
        info.setCollege(new College("Picked", "1", ""));
        info.setAssignedCollege(new College("Assigned", "2", ""));

        SignUpInfo copy = ParcelCopy.of(info);

        assertEquals("Jo", copy.getFirstName());
        assertEquals("Doe", copy.getLastName());
        assertEquals("jo@example.com", copy.getEmail());
        assertEquals("secret", copy.getPassword());
        assertEquals("proof", copy.getProof());
        assertEquals(Uri.parse("file:///picture.jpg"), copy.getImage());
        assertEquals("1", copy.getCollege().getCollegeId());
        assertEquals("2", copy.getAssignedCollege().getCollegeId());
    }

    @Test
    public void survivesAParcelWithNothingFilledIn() {
        SignUpInfo copy = ParcelCopy.of(new SignUpInfo());

        assertEquals("", copy.getEmail());
        assertNull(copy.getProof());
        assertNull(copy.getImage());
        assertNull(copy.getCollege());
        assertNull(copy.getAssignedCollege());
        assertEquals(2, SignUpInfo.CREATOR.newArray(2).length);
    }

    @Test
    public void theCollegesAndThePictureCanBeTakenBack() {
        SignUpInfo info = new SignUpInfo();
        info.setCollege(new College("Picked", "1", ""));
        info.setImage(Uri.parse("file:///picture.jpg"));

        info.setCollege(null);
        info.setAssignedCollege(null);
        info.setImage(null);

        assertNull(info.getCollege());
        assertNull(info.getAssignedCollege());
        assertNull(info.getImage());
    }
}
