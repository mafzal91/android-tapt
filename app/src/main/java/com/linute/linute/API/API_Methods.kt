package com.linute.linute.API

import android.os.Build
import androidx.annotation.VisibleForTesting
import com.linute.linute.BuildConfig
import com.linute.linute.MainContent.Uploading.CountingRequestBody
import com.linute.linute.UtilsAndHelpers.Utils
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Headers
import okhttp3.Headers.Companion.toHeaders
import okhttp3.HttpUrl
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException

/**
 * Created by QiFeng on 11/21/15.
 */
object API_Methods {

    const val TAG = "API_METHODS"

    //CHANGE ONLY THIS TO SWITCH TO PROD
    const val IS_DEV_BUILD = true //change this flag for dev
    const val ENABLE_CRASHLYTICS = false
    //CHANGE ONLY THIS TO SWITCH TO PROD

    // API ENDPOINT URL
    // Set in app/build.gradle; override per build type or from gradle.properties.
    const val SCHEME = BuildConfig.API_SCHEME

    const val HOST_DEV = BuildConfig.API_HOST_DEV
    const val HOST_LIVE = BuildConfig.API_HOST_LIVE

    const val VERSION_DEV = BuildConfig.API_VERSION
    const val VERSION_LIVE = BuildConfig.API_VERSION

    //set default to live, just in case
    @JvmField
    var HOST: String = HOST_LIVE

    @JvmField
    var VERSION: String = VERSION_LIVE

    // Shared so every call goes through the session-expiry check (and reuses connections).
    @JvmField
    @VisibleForTesting
    var CLIENT: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(SessionExpiry.INTERCEPTOR)
        .build()

    //JSON TYPE
    @JvmField
    val JSON: MediaType = "application/json; charset=utf-8".toMediaType()

    //PlainText Type
    @JvmField
    val EMPTY: MediaType = "text/plain; charset=utf-8".toMediaType()

    /** Null until someone is logged in. */
    @JvmField
    var USER_ID: String? = null

    @JvmStatic
    fun getURL(): String = "$SCHEME://$HOST/"

    @JvmStatic
    fun getURL(path: String): String = "$SCHEME://$HOST/$VERSION/$path/"

    /** Null parts of the path are left out. The values of the parameters can't be null. */
    @JvmStatic
    fun get(
        path: Array<String?>?,
        headers: Map<String, String?>,
        parameters: Map<String, Any?>?,
        callback: Callback,
    ): Call {
        val requestHeaders = headersOf(headers)
        val url = HttpUrl.Builder()
            .scheme(SCHEME)
            .host(HOST)
            .addPathSegment(VERSION)
        path?.forEach { if (it != null) url.addPathSegment(it) }
        parameters?.forEach { (name, value) -> url.addQueryParameter(name, value!!.toString()) }

        return send(Request.Builder().url(url.build()).headers(requestHeaders).build(), callback)
    }

    @JvmStatic
    fun post(path: String, headers: Map<String, String?>, parameters: Map<String, Any?>, callback: Callback): Call =
        sendJson("POST", path, headers, parameters, callback)

    //NOTE: this function is synchronous
    @JvmStatic
    @Throws(IOException::class)
    fun postWithProgress(
        path: String,
        headers: Map<String, String?>,
        parameters: Map<String, Any?>,
        listener: CountingRequestBody.Listener,
    ): Response {
        val request = Request.Builder()
            .url(getURL(path))
            .headers(headersOf(headers))
            .post(CountingRequestBody(JSONObject(parameters).toString(), listener))
            .build()
        return CLIENT.newCall(request).execute()
    }

    @JvmStatic
    fun put(path: String, headers: Map<String, String?>, parameters: Map<String, Any?>, callback: Callback): Call =
        sendJson("PUT", path, headers, parameters, callback)

    @JvmStatic
    fun delete(path: String, headers: Map<String, String?>, params: Map<String, Any?>, callback: Callback): Call =
        sendJson("DELETE", path, headers, params, callback)

    private fun sendJson(
        method: String,
        path: String,
        headers: Map<String, String?>,
        parameters: Map<String, Any?>,
        callback: Callback,
    ): Call {
        val body: RequestBody = JSONObject(parameters).toString().toRequestBody(JSON)
        val request = Request.Builder()
            .url(getURL(path))
            .headers(headersOf(headers))
            .method(method, body)
            .build()
        return send(request, callback)
    }

    private fun send(request: Request, callback: Callback): Call {
        val call = CLIENT.newCall(request)
        call.enqueue(callback)
        return call
    }

    // A null value (the UUID of a phone without a device id) crashes here, as it did in Java.
    @Suppress("UNCHECKED_CAST")
    private fun headersOf(headers: Map<String, String?>): Headers = (headers as Map<String, String>).toHeaders()

    /** How a request says which login it is for. */
    @JvmStatic
    fun authorization(token: String): String = "Basic " + Utils.encode_base64(token)

    // returns main header containing: Content-Type and authorizationDevice
    @JvmStatic
    fun getMainHeader(token: String): HashMap<String, String?> {
        val header = HashMap<String, String?>()
        header["Content-Type"] = Utils.CONTENT_TYPE
        header["authorization"] = authorization(token)
        header["User-Agent"] = "Ver [$VERSION] UserID [$USER_ID] Android"
        header["UUID"] = try {
            DeviceInfoSingleton.getInstance(null).udid
        } catch (e: Exception) {
            // nothing has made it yet in this process
            e.printStackTrace()
            ""
        }
        return header
    }

    @JvmStatic
    fun sendErrorReport(throwable: Throwable, token: String, cb: Callback): Call {
        val trace = StringBuilder()
        for (element in throwable.stackTrace) trace.append(element.toString()).append(" \n ")

        val params = mapOf(
            "stackTrace" to trace.toString(),
            "name" to throwable.toString(),
            "userAgent" to Build.BRAND + " " + Build.DEVICE + " " + Build.MODEL + "; Android " +
                Build.VERSION.RELEASE + ")/ Ver [" + VERSION + "] UserID [" + USER_ID + "]",
            "os" to "android",
        )
        return post("errors", getMainHeader(token), params, cb)
    }
}
