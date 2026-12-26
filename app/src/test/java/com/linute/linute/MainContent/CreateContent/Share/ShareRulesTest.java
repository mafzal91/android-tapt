package com.linute.linute.MainContent.CreateContent.Share;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class ShareRulesTest {

    @Test
    public void kindComesFromTheItemType() {
        assertEquals(ShareRules.Kind.IMAGE, ShareRules.kindOf("image/jpeg", "image/*"));
        assertEquals(ShareRules.Kind.VIDEO, ShareRules.kindOf("video/mp4", "video/*"));
        // A mixed share is typed */* but each item still knows what it is.
        assertEquals(ShareRules.Kind.VIDEO, ShareRules.kindOf("video/mp4", "*/*"));
        assertEquals(ShareRules.Kind.IMAGE, ShareRules.kindOf("IMAGE/PNG", null));
    }

    @Test
    public void intentTypeIsTheFallback() {
        assertEquals(ShareRules.Kind.IMAGE, ShareRules.kindOf(null, "image/*"));
        assertEquals(ShareRules.Kind.VIDEO, ShareRules.kindOf("application/octet-stream", "video/mp4"));
    }

    @Test
    public void otherTypesAreUnsupported() {
        assertEquals(ShareRules.Kind.UNSUPPORTED, ShareRules.kindOf(null, null));
        assertEquals(ShareRules.Kind.UNSUPPORTED, ShareRules.kindOf("application/pdf", "*/*"));
        assertEquals(ShareRules.Kind.UNSUPPORTED, ShareRules.kindOf("text/plain", "text/plain"));
        assertEquals(ShareRules.Kind.UNSUPPORTED, ShareRules.kindOf("audio/mpeg", "audio/*"));
    }

    @Test
    public void onlySpacesAndControlCharactersAroundTheTypeAreIgnored() {
        assertEquals(ShareRules.Kind.IMAGE, ShareRules.kindOf(" image/png\n", null));
        assertEquals(ShareRules.Kind.IMAGE, ShareRules.kindOf("\u0000image/png", null));
        // Java's trim keeps a no-break space; Kotlin's trim() would remove it
        assertEquals(ShareRules.Kind.UNSUPPORTED, ShareRules.kindOf("\u00a0image/png", null));
        assertEquals(ShareRules.Kind.UNSUPPORTED, ShareRules.kindOf("", ""));
    }

    @Test
    public void videosMatchTheInAppLimits() {
        assertFalse(ShareRules.isVideoLengthOk(0));
        assertFalse(ShareRules.isVideoLengthOk(1750));
        assertTrue(ShareRules.isVideoLengthOk(2000));
        assertTrue(ShareRules.isVideoLengthOk(30000));
        assertTrue(ShareRules.isVideoLengthOk(30499));
        assertFalse(ShareRules.isVideoLengthOk(30500));
        assertFalse(ShareRules.isVideoLengthOk(31000));
        assertFalse(ShareRules.isVideoLengthOk(60000));
    }

    @Test
    public void copiesKeepASensibleExtension() {
        assertEquals(".mp4", ShareRules.extensionFor(ShareRules.Kind.VIDEO, "video/mp4"));
        assertEquals(".mp4", ShareRules.extensionFor(ShareRules.Kind.VIDEO, null));
        assertEquals(".3gp", ShareRules.extensionFor(ShareRules.Kind.VIDEO, "video/3gpp"));
        assertEquals(".webm", ShareRules.extensionFor(ShareRules.Kind.VIDEO, "VIDEO/WEBM"));
        assertEquals(".mp4", ShareRules.extensionFor(ShareRules.Kind.VIDEO, "image/png"));
        assertEquals(".png", ShareRules.extensionFor(ShareRules.Kind.IMAGE, "image/png"));
        assertEquals(".gif", ShareRules.extensionFor(ShareRules.Kind.IMAGE, "image/gif"));
        assertEquals(".webp", ShareRules.extensionFor(ShareRules.Kind.IMAGE, "image/webp"));
        assertEquals(".heic", ShareRules.extensionFor(ShareRules.Kind.IMAGE, "image/heic"));
        assertEquals(".heic", ShareRules.extensionFor(ShareRules.Kind.IMAGE, "Image/HEIF"));
        assertEquals(".jpg", ShareRules.extensionFor(ShareRules.Kind.IMAGE, " image/png"));
        assertEquals(".jpg", ShareRules.extensionFor(ShareRules.Kind.UNSUPPORTED, "video/webm"));
        assertEquals(".jpg", ShareRules.extensionFor(ShareRules.Kind.IMAGE, "image/jpeg"));
        assertEquals(".jpg", ShareRules.extensionFor(ShareRules.Kind.IMAGE, null));
    }

    @Test
    public void aSavedShareKeepsItsKindByName() {
        assertEquals("[IMAGE, VIDEO, UNSUPPORTED]", Arrays.toString(ShareRules.Kind.values()));
    }

    @Test
    public void pendingSharesExpire() {
        long now = 10_000_000L;
        assertTrue(ShareRules.isPendingFresh(now, now));
        assertTrue(ShareRules.isPendingFresh(now - ShareRules.PENDING_TTL_MS, now));
        assertFalse(ShareRules.isPendingFresh(now - ShareRules.PENDING_TTL_MS - 1, now));
        assertFalse(ShareRules.isPendingFresh(0, now));
        // Clock moved backwards: don't trust it.
        assertFalse(ShareRules.isPendingFresh(now + 1000, now));
    }
}
