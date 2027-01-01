package com.linute.linute

import android.os.Build
import android.util.Log
import androidx.multidex.MultiDexApplication
import com.linute.linute.API.API_Methods
import com.linute.linute.API.SessionExpiry
import com.linute.linute.AnonChat.AnonChatNotifications
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.SystemBars
import com.linute.linute.UtilsAndHelpers.VideoClasses.SingleVideoPlaybackManager
import io.reactivex.rxjava3.exceptions.UndeliverableException
import io.reactivex.rxjava3.plugins.RxJavaPlugins

/** Runs before anything else in the app, also when a push or an upload starts it. The manifest has its name. Open for the tests. */
open class TaptApplication : MultiDexApplication() {

    override fun onCreate() {
        super.onCreate()

        val isLive = !API_Methods.IS_DEV_BUILD ||
            getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, MODE_PRIVATE).getBoolean("is_live", true)
        API_Methods.HOST = if (isLive) API_Methods.HOST_LIVE else API_Methods.HOST_DEV
        API_Methods.VERSION = if (isLive) API_Methods.VERSION_LIVE else API_Methods.VERSION_DEV

        SingleVideoPlaybackManager.initManager(this)
        SessionExpiry.init(this)
        AnonChatNotifications.init(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            registerActivityLifecycleCallbacks(SystemBars())
        }

        // An error after a dispose has nowhere to go, like the camera failing while the screen
        // closes. RxJava 1 dropped those, but RxJava 3 would crash the app.
        RxJavaPlugins.setErrorHandler { e ->
            if (e is UndeliverableException) {
                Log.w(TAG, "Error after dispose", e)
            } else {
                val thread = Thread.currentThread()
                thread.uncaughtExceptionHandler!!.uncaughtException(thread, e)
            }
        }
    }

    private companion object {
        const val TAG = "TaptApplication"
    }
}
