package com.linute.linute.MainContent.Chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.ParcelCopy;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class UserTest {

    private static final User JO = new User("1", "Jo", "Doe", "jo.jpg", "Tapt College");
    private static final User SAM = new User("2", "Sam", "", "", null);

    @Test
    public void joinsTheName() {
        assertEquals("Jo Doe", JO.getFullName());
        assertEquals("Sam ", SAM.getFullName());
        assertEquals("1 Jo Doe", JO.toString());
    }

    @Test
    public void theCollegeIsOptional() {
        assertEquals("Tapt College", JO.collegeName);
        assertNull(new User("1", "Jo", "Doe", "jo.jpg").collegeName);
    }

    /** The support chat in settings starts with a user without a picture. */
    @Test
    public void thePictureIsOptionalAndCanChange() {
        User support = new User("1", "Support", "", null);
        assertNull(support.userImage);

        support.userImage = "new.jpg";
        assertEquals("new.jpg", support.userImage);
    }

    @Test
    public void survivesAParcel() {
        User copy = ParcelCopy.of(JO);

        assertEquals("1", copy.userId);
        assertEquals("Jo", copy.firstName);
        assertEquals("Doe", copy.lastName);
        assertEquals("jo.jpg", copy.userImage);
        assertEquals("Tapt College", copy.collegeName);
        assertEquals(2, User.CREATOR.newArray(2).length);
    }

    @Test
    public void survivesAParcelWithoutPictureAndCollege() {
        User copy = ParcelCopy.of(new User("1", "Support", "", null));

        assertEquals("", copy.lastName);
        assertNull(copy.userImage);
        assertNull(copy.collegeName);
    }

    @Test
    public void findsAUserById() {
        List<User> users = Arrays.asList(JO, SAM);

        assertEquals(1, User.findUser(users, "2"));
        assertEquals(0, User.findUser(users, new User("1", "Other", "Name", "")));
        assertEquals(-1, User.findUser(users, "3"));
        assertEquals(-1, User.findUser(users, (String) null));
        assertEquals(-1, User.findUser(Collections.emptyList(), "1"));
        assertEquals(-1, User.findUser(null, "1"));
    }

    /** Two users with the same id are equal only when both are known to be users. Lists see them as different. */
    @Test
    public void onlyTheUserEqualsComparesIds() {
        User sameId = new User("1", "Other", "Name", "");

        assertTrue(JO.equals(sameId));
        assertFalse(JO.equals(SAM));
        assertFalse(JO.equals((User) null));
        assertFalse(JO.equals((Object) sameId));
        assertFalse(Collections.singletonList(JO).contains(sameId));
    }
}
