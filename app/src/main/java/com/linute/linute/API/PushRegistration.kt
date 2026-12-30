package com.linute.linute.API

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.linute.linute.UtilsAndHelpers.LinuteConstants

object PushRegistration {

    private const val TAG = "Registration"

    /** Gets the FCM token and saves it. [onDone] runs on the main thread, even if that failed. */
    @JvmStatic
    fun register(context: Context, onDone: Runnable) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)

        if (FirebaseApp.getApps(appContext).isEmpty()) {
            // Built without google-services.json: no push, but don't block launch.
            Log.w(TAG, "Firebase is not configured; push notifications are disabled")
            if (prefs.getString(QuickstartPreferences.OUR_TOKEN, null) == null) {
                prefs.edit().putString(QuickstartPreferences.OUR_TOKEN, "").apply()
            }
            onDone.run()
            return
        }

        // Network on first call, cached afterwards. Rotations arrive in
        // MyFirebaseMessagingService.onNewToken.
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val token = task.result
                prefs.edit().putString(QuickstartPreferences.OUR_TOKEN, token).apply()
                DeviceInfoSingleton.getInstance(appContext).deviceToken = token
            } else {
                Log.d(TAG, "Failed to get FCM token", task.exception)
            }
            onDone.run()
        }
    }
}
