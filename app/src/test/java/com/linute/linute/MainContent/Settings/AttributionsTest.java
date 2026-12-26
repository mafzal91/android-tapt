package com.linute.linute.MainContent.Settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The licenses of the libraries in the app. */
@RunWith(AndroidJUnit4.class)
public class AttributionsTest {

    private String shown() {
        ApplicationProvider.getApplicationContext()
                .getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
                .putString("userToken", "token").putString("userID", "me").commit();
        AttributionsActivity activity = Robolectric.buildActivity(AttributionsActivity.class).setup().get();
        return ((TextView) activity.findViewById(R.id.attributions_text_view)).getText().toString();
    }

    @Test
    public void showsTheWholeText() {
        String text = shown();
        assertTrue(text.startsWith("Tapt uses the following software."));
        assertTrue(text.contains("© 2015 LinkedIn Corp."));
        assertTrue(text.trim().endsWith("END OF TERMS AND CONDITIONS"));
    }

    @Test
    public void namesEveryLibraryInTheBuild() throws IOException {
        String build = new String(Files.readAllBytes(Paths.get("build.gradle")), StandardCharsets.UTF_8);
        Matcher library = Pattern.compile("(?m)^ +implementation\\b[^'\\n]*'([^:'\\n]+):").matcher(build);
        String text = shown();
        List<String> missing = new ArrayList<>();
        int found = 0;
        while (library.find()) {
            found++;
            String group = library.group(1).startsWith("androidx.") ? "androidx" : library.group(1);
            if (!Pattern.compile("[(, ]" + Pattern.quote(group) + "[),]").matcher(text).find()) missing.add(group);
        }
        assertFalse("no libraries found in build.gradle", found < 10);
        assertEquals(Collections.emptyList(), missing);
    }
}
