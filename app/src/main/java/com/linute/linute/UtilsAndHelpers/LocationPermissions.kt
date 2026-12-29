package com.linute.linute.UtilsAndHelpers

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * From Android 12 a request for ACCESS_FINE_LOCATION alone is ignored; it
 * must come with ACCESS_COARSE_LOCATION, and the user may grant only the
 * coarse one. The app only reads NETWORK_PROVIDER locations, so either is
 * enough.
 */
object LocationPermissions {

    @JvmField
    val REQUEST: Array<String> = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    @JvmStatic
    fun granted(context: Context): Boolean =
        REQUEST.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    /** True if a permission result granted either location permission. */
    @JvmStatic
    fun granted(permissions: Array<String>, grantResults: IntArray): Boolean =
        permissions.zip(grantResults.asIterable())
            .any { (permission, result) -> permission in REQUEST && result == PackageManager.PERMISSION_GRANTED }
}
