package com.linute.linute.MainContent.CreateContent.Gallery;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;

import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The folders in the gallery's drop-down list. */
@RunWith(AndroidJUnit4.class)
public class BucketItemTest {

    @Test
    public void sameIdIsTheSameFolder() {
        Set<BucketItem> folders = new HashSet<>(Arrays.asList(
                new BucketItem("1", "Camera"), new BucketItem("1", "Renamed"), new BucketItem("2", "Camera")));

        assertEquals(2, folders.size());
        assertNotEquals(new BucketItem("1", "Camera"), "1");
        assertNotEquals(new BucketItem("1", "Camera"), null);
    }

    @Test
    public void hashIsTheIdsHash() {
        assertEquals("42".hashCode(), new BucketItem("42", "Camera").hashCode());
    }

    /** As the gallery's list shows them. The phone can leave a folder's name empty. */
    @Test
    public void theListShowsTheNameOrNothing() {
        List<BucketItem> folders = Arrays.asList(new BucketItem("", "Gallery"), new BucketItem("1", null));
        ArrayAdapter<BucketItem> adapter = new ArrayAdapter<>(
                ApplicationProvider.getApplicationContext(), android.R.layout.simple_list_item_1, folders);

        assertEquals("Gallery", ((TextView) adapter.getView(0, null, null)).getText().toString());
        assertEquals("", ((TextView) adapter.getView(1, null, null)).getText().toString());
    }

    /** This is a crash today, when the gallery collects its folders. */
    @Test
    public void aFolderWithoutAnIdCannotBeCollected() {
        assertThrows(NullPointerException.class, () -> new HashSet<BucketItem>().add(new BucketItem(null, "Camera")));
    }
}
