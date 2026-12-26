package com.linute.linute.MainContent.CreateContent.Share

import java.util.Locale

/**
 * Plain rules for media shared into Tapt from other apps (no Android types, so JVM tests can
 * cover them). The in-app gallery picker uses the same video length check.
 */
object ShareRules {

    enum class Kind { IMAGE, VIDEO, UNSUPPORTED }

    /** Videos must be longer than about 2 seconds and at most 30 seconds. */
    const val MIN_VIDEO_MS = 1750L
    const val MAX_VIDEO_MS = 30500L

    /** A share left waiting through sign-in is dropped after this long. */
    const val PENDING_TTL_MS = 60L * 60 * 1000

    @JvmStatic
    fun isVideoLengthOk(durationMs: Long): Boolean = durationMs > MIN_VIDEO_MS && durationMs < MAX_VIDEO_MS

    /**
     * What a shared item is. [itemType] is what the content provider reports for the item,
     * [intentType] the share intent's type; the item's own type wins when it is specific.
     */
    @JvmStatic
    fun kindOf(itemType: String?, intentType: String?): Kind {
        val kind = kindOfMime(itemType)
        return if (kind != Kind.UNSUPPORTED) kind else kindOfMime(intentType)
    }

    private fun kindOfMime(mime: String?): Kind {
        if (mime == null) return Kind.UNSUPPORTED
        // What Java's trim() removes. Kotlin's trim() goes by Unicode whitespace instead.
        val m = mime.trim { it <= ' ' }.lowercase(Locale.US)
        return when {
            m.startsWith("image/") -> Kind.IMAGE
            m.startsWith("video/") -> Kind.VIDEO
            else -> Kind.UNSUPPORTED
        }
    }

    /** File extension for the app's copy, so decoders that sniff names behave. */
    @JvmStatic
    fun extensionFor(kind: Kind, mime: String?): String {
        val m = mime?.lowercase(Locale.US) ?: ""
        if (kind == Kind.VIDEO) {
            return when (m) {
                "video/3gpp" -> ".3gp"
                "video/webm" -> ".webm"
                else -> ".mp4"
            }
        }
        return when (m) {
            "image/png" -> ".png"
            "image/gif" -> ".gif"
            "image/webp" -> ".webp"
            "image/heic", "image/heif" -> ".heic"
            else -> ".jpg"
        }
    }

    /** Whether a share saved before sign-in at [savedAt] should still open the composer. */
    @JvmStatic
    fun isPendingFresh(savedAt: Long, now: Long): Boolean =
        savedAt > 0 && now >= savedAt && now - savedAt <= PENDING_TTL_MS
}
