package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertArrayEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;

import java.io.File;
import java.nio.file.Files;
import java.util.Base64;
import java.util.Random;

@RunWith(AndroidJUnit4.class)
public class EncodeFileTest {

    @Rule
    public TemporaryFolder mFolder = new TemporaryFolder();

    @Test
    public void wholeFileIsEncoded() throws Exception {
        byte[] bytes = new byte[300_000];
        new Random(1).nextBytes(bytes);
        File file = mFolder.newFile();
        Files.write(file.toPath(), bytes);

        assertArrayEquals(bytes, Base64.getDecoder().decode(Utils.encodeFileBase64(file)));
    }
}
