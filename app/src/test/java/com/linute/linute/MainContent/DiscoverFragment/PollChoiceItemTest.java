package com.linute.linute.MainContent.DiscoverFragment;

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
public class PollChoiceItemTest {

    private static PollChoiceItem choice(String color) throws JSONException {
        return new PollChoiceItem(new JSONObject(
                "{'id': '1', 'text': 'Pizza', 'votes': 4, 'color': " + color + "}"));
    }

    @Test
    public void readsAServerAnswer() throws Exception {
        PollChoiceItem choice = choice("'56bac5'");

        assertEquals("1", choice.id);
        assertEquals("Pizza", choice.mOptionText);
        assertEquals(4, choice.getVotes());
        assertEquals(0xFF56BAC5, choice.mColor);
    }

    @Test
    public void aColorOfAnotherLengthIsNoColor() throws Exception {
        assertEquals(0, choice("''").mColor);
        assertEquals(0, choice("'#56bac5'").mColor);
        assertEquals(0, choice("null").mColor);
    }

    /** This is a crash today, not a JSON error. */
    @Test
    public void sixLettersThatAreNoColorFail() {
        assertThrows(IllegalArgumentException.class, () -> choice("'orange'"));
    }

    @Test
    public void everyValueIsNeeded() {
        for (String json : new String[]{
                "{'text': 'Pizza', 'votes': 4, 'color': ''}",
                "{'id': '1', 'votes': 4, 'color': ''}",
                "{'id': '1', 'text': 'Pizza', 'color': ''}",
                "{'id': '1', 'text': 'Pizza', 'votes': 4}"}) {
            assertThrows(json, JSONException.class, () -> new PollChoiceItem(new JSONObject(json)));
        }
    }

    @Test
    public void countsAVote() throws Exception {
        PollChoiceItem choice = choice("''");
        choice.incrementVotes();
        assertEquals(5, choice.getVotes());
    }

    @Test
    public void survivesAParcel() throws Exception {
        PollChoiceItem copy = ParcelCopy.of(choice("'56bac5'"));

        assertEquals("1", copy.id);
        assertEquals("Pizza", copy.mOptionText);
        assertEquals(4, copy.getVotes());
        assertEquals(0xFF56BAC5, copy.mColor);
        assertEquals(2, PollChoiceItem.CREATOR.newArray(2).length);
    }
}
