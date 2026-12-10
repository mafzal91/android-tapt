package com.linute.linute.MainContent.CreateContent.Share;

import java.util.Locale;

/**
 * Plain rules for media shared into Tapt from other apps (no Android types, so JVM tests can
 * cover them). The in-app gallery picker uses the same video length check.
 */
public final class ShareRules {

    public enum Kind { IMAGE, VIDEO, UNSUPPORTED }

    /** Videos must be longer than about 2 seconds and at most 30 seconds. */
    public static final long MIN_VIDEO_MS = 1750;
    public static final long MAX_VIDEO_MS = 30500;

    /** A share left waiting through sign-in is dropped after this long. */
    public static final long PENDING_TTL_MS = 60L * 60 * 1000;

    private ShareRules() {
    }

    public static boolean isVideoLengthOk(long durationMs) {
        return durationMs > MIN_VIDEO_MS && durationMs < MAX_VIDEO_MS;
    }

    /**
     * What a shared item is. {@code itemType} is what the content provider reports for the item,
     * {@code intentType} the share intent's type; the item's own type wins when it is specific.
     */
    public static Kind kindOf(String itemType, String intentType) {
        Kind kind = kindOfMime(itemType);
        if (kind != Kind.UNSUPPORTED) return kind;
        return kindOfMime(intentType);
    }

    static Kind kindOfMime(String mime) {
        if (mime == null) return Kind.UNSUPPORTED;
        String m = mime.trim().toLowerCase(Locale.US);
        if (m.startsWith("image/")) return Kind.IMAGE;
        if (m.startsWith("video/")) return Kind.VIDEO;
        return Kind.UNSUPPORTED;
    }

    /** File extension for the app's copy, so decoders that sniff names behave. */
    public static String extensionFor(Kind kind, String mime) {
        String m = mime == null ? "" : mime.toLowerCase(Locale.US);
        if (kind == Kind.VIDEO) {
            if (m.equals("video/3gpp")) return ".3gp";
            if (m.equals("video/webm")) return ".webm";
            return ".mp4";
        }
        if (m.equals("image/png")) return ".png";
        if (m.equals("image/gif")) return ".gif";
        if (m.equals("image/webp")) return ".webp";
        if (m.equals("image/heic") || m.equals("image/heif")) return ".heic";
        return ".jpg";
    }

    /** Whether a share saved before sign-in at {@code savedAt} should still open the composer. */
    public static boolean isPendingFresh(long savedAt, long now) {
        return savedAt > 0 && now >= savedAt && now - savedAt <= PENDING_TTL_MS;
    }
}
