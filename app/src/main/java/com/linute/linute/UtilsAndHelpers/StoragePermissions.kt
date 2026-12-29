package com.linute.linute.UtilsAndHelpers

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Storage permissions differ by Android version:
 * - Up to 10 (API 29), saving to Pictures/Tapt needs WRITE_EXTERNAL_STORAGE.
 *   On 10 that only works because the manifest sets requestLegacyExternalStorage.
 * - From 11, an app may create media files in shared storage without a
 *   permission, and WRITE_EXTERNAL_STORAGE is never granted.
 * - From 13 (API 33), READ_EXTERNAL_STORAGE is replaced by READ_MEDIA_IMAGES
 *   and READ_MEDIA_VIDEO.
 */
object StoragePermissions {

    /** Permissions to request before saving media. Empty from Android 11. */
    @JvmField
    val WRITE: Array<String> =
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.Q) emptyArray()
        else arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE)

    /** Permissions to request before reading the user's photos and videos. */
    @JvmField
    val READ: Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    /** @param context null once a screen is gone. From Android 11 the answer is yes all the same. */
    @JvmStatic
    fun canWrite(context: Context?): Boolean = WRITE.all { has(context!!, it) }

    @JvmStatic
    fun canRead(context: Context): Boolean = READ.all { has(context, it) }

    private fun has(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
