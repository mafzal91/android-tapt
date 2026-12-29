package com.linute.linute.MainContent.CreateContent.Share

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.StringRes
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Media shared into Tapt from another app: reading the share intent, copying the item into app
 * storage (the composer works on file paths, like the in-app gallery), and holding it until the
 * composer opens, which can be after sign-in.
 */
object SharedMedia {

    private const val DIR = "shared"
    private const val PREF_PATH = "sharedMediaPath"
    private const val PREF_KIND = "sharedMediaKind"
    private const val PREF_AT = "sharedMediaAt"

    /** A copied item waiting for the composer. */
    class Pending internal constructor(@JvmField val path: String, @JvmField val kind: ShareRules.Kind)

    /** Thrown when a shared item can't be used; carries the message to show. */
    class ShareException internal constructor(@field:StringRes @JvmField val messageRes: Int) : Exception()

    /** Every content URI in an ACTION_SEND / ACTION_SEND_MULTIPLE intent, in order. */
    @JvmStatic
    @Suppress("DEPRECATION")
    fun streams(intent: Intent): List<Uri> {
        val uris = ArrayList<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.add(it) }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list: List<Uri?>? = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                for (uri in list.orEmpty()) if (uri != null) uris.add(uri)
            }
        }
        // Some apps only fill ClipData.
        val clip = intent.clipData
        if (uris.isEmpty() && clip != null) {
            for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let { uris.add(it) }
        }
        return uris
    }

    /** The provider's MIME type for [uri], or null if it won't say. */
    @JvmStatic
    fun typeOf(context: Context, uri: Uri): String? = try {
        context.contentResolver.getType(uri)
    } catch (e: RuntimeException) {
        null
    }

    /**
     * Checks a shared item against the in-app posting limits and copies it into app storage.
     * Runs off the main thread. Videos are checked before copying so a long one isn't copied.
     */
    @JvmStatic
    @Throws(ShareException::class)
    fun importMedia(context: Context, uri: Uri, kind: ShareRules.Kind, mime: String?): File {
        if (kind == ShareRules.Kind.VIDEO) checkVideoLength(context, uri)

        val dir = File(context.filesDir, DIR)
        dir.listFiles()?.forEach { it.delete() }
        if (!dir.isDirectory && !dir.mkdirs()) throw unreadable()

        val out = File(dir, "share-${System.currentTimeMillis()}${ShareRules.extensionFor(kind, mime)}")
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw unreadable()
            input.use { FileOutputStream(out).use { os -> it.copyTo(os, 64 * 1024) } }
        } catch (e: IOException) {
            out.delete()
            throw unreadable()
        } catch (e: RuntimeException) {
            // SecurityException when the grant is missing, and similar.
            out.delete()
            throw unreadable()
        }

        if (kind == ShareRules.Kind.IMAGE) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(out.path, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) {
                out.delete()
                throw unreadable()
            }
        }
        return out
    }

    private fun unreadable() = ShareException(R.string.share_unreadable)

    private fun checkVideoLength(context: Context, uri: Uri) {
        val retriever = MediaMetadataRetriever()
        val duration = try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong()
        } catch (e: RuntimeException) {
            null
        } finally {
            try {
                retriever.release()
            } catch (ignored: IOException) {
            } catch (ignored: RuntimeException) {
            }
        }
        if (duration == null) throw unreadable()
        if (!ShareRules.isVideoLengthOk(duration)) throw ShareException(R.string.share_video_length)
    }

    @JvmStatic
    fun savePending(context: Context, file: File, kind: ShareRules.Kind) {
        prefs(context).edit()
            .putString(PREF_PATH, file.path)
            .putString(PREF_KIND, kind.name)
            .putLong(PREF_AT, System.currentTimeMillis())
            .apply()
    }

    /** The waiting share, if any; it is cleared either way. */
    @JvmStatic
    fun takePending(context: Context): Pending? {
        val prefs = prefs(context)
        val path = prefs.getString(PREF_PATH, null) ?: return null
        val kindName = prefs.getString(PREF_KIND, null)
        val at = prefs.getLong(PREF_AT, 0)
        prefs.edit().remove(PREF_PATH).remove(PREF_KIND).remove(PREF_AT).apply()

        if (!ShareRules.isPendingFresh(at, System.currentTimeMillis()) || !File(path).isFile) return null
        val kind = ShareRules.Kind.entries.find { it.name == kindName }
        if (kind == null || kind == ShareRules.Kind.UNSUPPORTED) return null
        return Pending(path, kind)
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
}
