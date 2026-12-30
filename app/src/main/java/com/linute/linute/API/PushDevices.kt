package com.linute.linute.API

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Tells the server which push token this phone has, over REST. The socket
 * handshake also sends it, but FCM usually rotates the token while the app is
 * in the background with no socket, and pushes would go to the old one until
 * the app was next opened.
 */
object PushDevices {

    private const val TAG = "PushDevices"

    const val REGISTER_WORK = "register-push-device"

    /**
     * When PUT /devices last succeeded. The server drops devices it hasn't
     * heard from in a while, so a logged-in phone repeats it once a day.
     */
    const val LAST_SENT = "pushDeviceSentAt"

    @JvmField
    val REFRESH_INTERVAL: Long = TimeUnit.HOURS.toMillis(24)

    /**
     * Sends the saved push token with PUT /devices once there is a network.
     * Only the latest call runs, and repeating it is safe.
     */
    @JvmStatic
    fun register(context: Context) {
        val request = OneTimeWorkRequest.Builder(RegisterWorker::class.java)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(REGISTER_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * Sends the current push token again if it hasn't been sent in the last
     * day. Call it whenever the main screen opens, which covers app start and
     * login.
     */
    @JvmStatic
    fun refreshIfStale(context: Context) {
        val appContext = context.applicationContext
        val prefs = prefs(appContext)
        if (!prefs.getBoolean("isLoggedIn", false)) return
        if (System.currentTimeMillis() - prefs.getLong(LAST_SENT, 0) < REFRESH_INTERVAL) return

        if (!isFirebaseConfigured(appContext)) {
            // nothing new to fetch; the job does nothing without a saved token
            register(appContext)
            return
        }
        // after a log out deleted the old token, this makes a new one
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful) saveToken(appContext, task.result)
            register(appContext)
        }
    }

    /** Keeps a new push token for the next PUT /devices and the next socket handshake. */
    @JvmStatic
    fun saveToken(context: Context, token: String?) {
        prefs(context).edit().putString(QuickstartPreferences.OUR_TOKEN, token).apply()
        DeviceInfoSingleton.getInstance(context).deviceToken = token
        TaptSocket.getInstance()?.updateDeviceToken(token)
    }

    // Built without google-services.json there is no Firebase, and its calls would throw.
    private fun isFirebaseConfigured(context: Context) = FirebaseApp.getApps(context).isNotEmpty()

    /**
     * Removes this phone's push token from the account with DELETE /devices.
     * Call it before clearing the login, which the request needs. It doesn't
     * wait for the answer. If the request fails, the server drops the token
     * when anyone next logs in on this phone. Then the push token itself is
     * deleted, so it stops working even if the request never arrived, and the
     * next login sends a new one.
     */
    @JvmStatic
    fun unregister(context: Context) {
        val prefs = prefs(context)
        val token = prefs.getString("userToken", null)
        if (!token.isNullOrEmpty()) delete(context, token)

        prefs.edit().remove(LAST_SENT).apply()
        if (isFirebaseConfigured(context)) {
            FirebaseMessaging.getInstance().deleteToken()
            saveToken(context, "")
        }
    }

    private fun delete(context: Context, token: String) {
        val body = mapOf("udid" to DeviceInfoSingleton.getInstance(context).udid)
        API_Methods.delete("devices", API_Methods.getMainHeader(token), body, object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.w(TAG, "DELETE devices failed", e)
            }

            override fun onResponse(call: Call, response: Response) {
                Log.i(TAG, "DELETE devices: ${response.code}")
                response.close()
            }
        })
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)

    /** WorkManager saves the name of this class on the phone, so it must not change. */
    class RegisterWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

        override fun doWork(): Result {
            val context = applicationContext
            // read when it runs, so the login token isn't stored with the work
            val prefs = prefs(context)
            val token = prefs.getString("userToken", null)
            val deviceToken = prefs.getString(QuickstartPreferences.OUR_TOKEN, null)
            if (!prefs.getBoolean("isLoggedIn", false) || token.isNullOrEmpty() || deviceToken.isNullOrEmpty()) {
                // the handshake after the next login sends it
                return Result.success()
            }

            val device = DeviceInfoSingleton.getInstance(context)
            val body = mapOf("deviceToken" to deviceToken, "udid" to device.udid, "platform" to device.type)
            val request = Request.Builder().url(API_Methods.getURL("devices"))
            for ((name, value) in API_Methods.getMainHeader(token)) request.header(name, value!!)
            request.put(JSONObject(body).toString().toRequestBody(API_Methods.JSON))

            return try {
                API_Methods.CLIENT.newCall(request.build()).execute().use { response ->
                    if (response.isSuccessful) {
                        prefs.edit().putLong(LAST_SENT, System.currentTimeMillis()).apply()
                        return Result.success()
                    }
                    Log.w(TAG, "PUT devices: ${response.code}")
                    // A 401 has already ended the session. Other 4xx won't change on a retry.
                    if (response.code >= 500) Result.retry() else Result.failure()
                }
            } catch (e: IOException) {
                Result.retry()
            }
        }
    }
}
