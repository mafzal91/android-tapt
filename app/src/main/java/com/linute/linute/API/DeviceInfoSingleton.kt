package com.linute.linute.API

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.linute.linute.UtilsAndHelpers.LinuteConstants

/**
 * Created by QiFeng on 2/24/16.
 */
class DeviceInfoSingleton private constructor(context: Context) {

    val versionName: String?
    val versionCode: String

    init {
        var name: String? = ""
        var code = ""
        try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            name = info.versionName
            @Suppress("DEPRECATION")
            code = info.versionCode.toString()
        } catch (e: PackageManager.NameNotFoundException) {
            e.printStackTrace()
        }
        versionName = name
        versionCode = code
    }

    /** The push token. Empty until Firebase has made one. */
    var deviceToken: String? =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString(QuickstartPreferences.OUR_TOKEN, "")

    @get:JvmName("getOS")
    val os: String = Build.VERSION.SDK_INT.toString()

    val type: String = "android"

    /** Android's id for this app on this phone. It can be null. */
    val udid: String? = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)

    val model: String? = Build.MODEL

    companion object {

        private var mDeviceInfoSingleton: DeviceInfoSingleton? = null

        /** The context can only be null when an earlier call has made it. */
        @JvmStatic
        fun getInstance(context: Context?): DeviceInfoSingleton =
            mDeviceInfoSingleton ?: DeviceInfoSingleton(context!!).also { mDeviceInfoSingleton = it }
    }
}
