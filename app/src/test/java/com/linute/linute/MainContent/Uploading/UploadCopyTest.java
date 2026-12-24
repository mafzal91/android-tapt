package com.linute.linute.MainContent.Uploading;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;

public class UploadCopyTest {

    @Rule
    public final TemporaryFolder mFolder = new TemporaryFolder();

    @Test
    public void deletesOnlyThePrivateCopy() throws IOException {
        File filesDir = mFolder.newFolder("files");
        File uploads = UploadWorker.uploadDir(filesDir);
        assertTrue(uploads.mkdirs());
        File copy = new File(uploads, "image1.jpg");
        assertTrue(copy.createNewFile());
        File cameraPhoto = mFolder.newFile("IMG_1.jpg");

        UploadWorker.deleteUploadCopy(filesDir, copy);
        UploadWorker.deleteUploadCopy(filesDir, cameraPhoto);

        assertFalse(copy.exists());
        assertTrue(cameraPhoto.exists());
    }
}
