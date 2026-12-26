package com.linute.linute.MainContent.FeedDetailFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linkedin.android.spyglass.mentions.Mentionable;
import com.linute.linute.ParcelCopy;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class MentionedPersonTest {

    @Test
    public void theMentionHasOnlyTheLetters() {
        MentionedPerson person = new MentionedPerson("Jo-Ann O'Neil 2", "1", "jo.jpg");

        assertEquals("@JoAnnONeil ", person.getUserName());
        assertEquals("@JoAnnONeil ", person.getTextForDisplayMode(Mentionable.MentionDisplayMode.FULL));
        assertEquals("@JoAnnONeil ", person.getTextForDisplayMode(Mentionable.MentionDisplayMode.PARTIAL));
        assertEquals("@JoAnnONeil", person.getSuggestiblePrimaryText());
        assertEquals("Jo-Ann O'Neil 2", person.getFullname());
    }

    @Test
    public void lettersWithAccentsAreDropped() {
        assertEquals("@Jos ", new MentionedPerson("José", "1", "").getUserName());
        assertEquals("@ ", new MentionedPerson("", "1", "").getUserName());
    }

    @Test
    public void isDeletedAsAWhole() {
        MentionedPerson person = new MentionedPerson("Jo Doe", "1", "");

        assertEquals(Mentionable.MentionDeleteStyle.FULL_DELETE, person.getDeleteStyle());
        assertEquals("Jo Doe".hashCode(), person.getSuggestibleId());
    }

    @Test
    public void survivesAParcel() {
        MentionedPerson copy = ParcelCopy.of(new MentionedPerson("Jo Doe", "1", "jo.jpg"));

        assertEquals("Jo Doe", copy.getFullname());
        assertEquals("1", copy.getUserId());
        assertEquals("jo.jpg", copy.getProfileImage());
        assertEquals(2, MentionedPerson.CREATOR.newArray(2).length);
    }

    /** A reply to a comment whose owner the server left out. */
    @Test
    public void theIdCanBeMissing() {
        MentionedPerson person = new MentionedPerson("", null, "");

        assertNull(person.getUserId());
        assertNull(ParcelCopy.<MentionedPerson>of(person).getUserId());
    }
}
