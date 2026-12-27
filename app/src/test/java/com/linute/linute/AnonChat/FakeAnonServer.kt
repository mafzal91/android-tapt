package com.linute.linute.AnonChat

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.linute.linute.API.API_Methods
import com.linute.linute.API.DeviceInfoSingleton
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.rules.ExternalResource
import org.robolectric.util.ReflectionHelpers
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/** Answers the app's calls instead of the real server. */
class FakeAnonServer : ExternalResource() {

    class Reply(val status: Int, val body: String)

    val requests = CopyOnWriteArrayList<Request>()

    /** What to answer, or null when the connection breaks. It can block to keep a call waiting. */
    @Volatile
    var answer: (Request) -> Reply? = { OFF }

    /** The one the app uses outside of tests. */
    lateinit var realClient: OkHttpClient
        private set
    private lateinit var realHost: String
    private lateinit var realVersion: String

    val context: Context get() = ApplicationProvider.getApplicationContext()
    val preferences: SharedPreferences
        get() = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)

    override fun before() {
        realClient = API_Methods.CLIENT
        realHost = API_Methods.HOST
        realVersion = API_Methods.VERSION
        API_Methods.HOST = "tapt.test"
        API_Methods.VERSION = "v9"
        API_Methods.CLIENT = OkHttpClient.Builder().addInterceptor { chain ->
            requests += chain.request()
            val reply = answer(chain.request()) ?: throw IOException(SECRET_TEXT)
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(reply.status).message("")
                .body(reply.body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        preferences.edit().clear().putString("userToken", "token").putBoolean("isLoggedIn", true).commit()
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ANDROID_ID, "device")
        forgetDevice()
        AnonChats.store.clear()
        // Pictures are loaded without the client above. They must not leave this computer either.
        System.setProperty("https.proxyHost", "127.0.0.1")
        System.setProperty("https.proxyPort", "1")
    }

    override fun after() {
        System.clearProperty("https.proxyHost")
        System.clearProperty("https.proxyPort")
        forgetDevice()
        API_Methods.CLIENT.dispatcher.executorService.shutdown()
        API_Methods.CLIENT = realClient
        API_Methods.HOST = realHost
        API_Methods.VERSION = realVersion
        AnonChats.store.clear()
        AnonChats.onScreen = null
    }

    private fun forgetDevice() =
        ReflectionHelpers.setStaticField(DeviceInfoSingleton::class.java, "mDeviceInfoSingleton", null)

    fun reply(status: Int, body: Any) {
        answer = { Reply(status, body.toString()) }
    }

    companion object {
        /** What a server without the feature answers. */
        val OFF = Reply(404, "<!DOCTYPE html><pre>Cannot GET /v9/anon-chats/settings</pre>")

        fun bodyOf(request: Request): String = Buffer().also { request.body!!.writeTo(it) }.readUtf8()
    }
}
