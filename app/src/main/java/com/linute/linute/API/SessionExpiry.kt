package com.linute.linute.API

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.linute.linute.LoginAndSignup.PreLoginActivity
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import okhttp3.Interceptor
import okhttp3.Request
import org.json.JSONObject

/**
 * Login tokens expire after 7 days. The server then answers REST calls with
 * 401 and rejects the socket handshake with a TOKEN_EXPIRED or TOKEN_INVALID
 * code. Either one logs the user out and returns to the login screen, unless a
 * REST call was still for an earlier login.
 */
object SessionExpiry {

    /** The message socket.js sends when the handshake token is invalid or expired. */
    const val SOCKET_AUTH_ERROR = "Authentication error"

    // the codes it puts in the error's data: a correctly signed token past its
    // expiry, or anything else (missing, malformed, deleted user)
    const val TOKEN_EXPIRED = "TOKEN_EXPIRED"
    const val TOKEN_INVALID = "TOKEN_INVALID"

    private var sAppContext: Context? = null

    @JvmStatic
    fun init(context: Context) {
        sAppContext = context.applicationContext
    }

    @JvmField
    val INTERCEPTOR = Interceptor { chain ->
        val response = chain.proceed(chain.request())
        if (response.code == 401 && isForThisLogin(chain.request())) expire()
        response
    }

    /**
     * An answer can come long after someone signed out and into another account, for example to a
     * post that waited for a connection. The new login has nothing to do with it.
     */
    private fun isForThisLogin(request: Request): Boolean {
        val context = sAppContext ?: return false
        val token = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", null)
        // OkHttp drops the space at the end when there is no token
        return API_Methods.authorization(token ?: "").trim { it <= ' ' } == request.header("authorization")
    }

    /**
     * Whether a socket connect_error argument is the server refusing the login
     * token. Servers without the codes only send the message. Transport
     * failures arrive as exceptions instead, and the socket retries those.
     */
    @JvmStatic
    fun isSocketAuthError(error: Any?): Boolean {
        if (error !is JSONObject) return false
        val code = error.optJSONObject("data")?.optString("code")
        return code == TOKEN_EXPIRED || code == TOKEN_INVALID || error.optString("message") == SOCKET_AUTH_ERROR
    }

    @JvmStatic
    fun expire() {
        val context = sAppContext ?: return

        val pref = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
        synchronized(this) {
            // only once, and only when there is a session to end
            if (!pref.getBoolean("isLoggedIn", false)) return
            Utils.resetUserInformation(pref)
        }
        Utils.deleteTempSharedPreference(context.getSharedPreferences(LinuteConstants.SHARED_TEMP_NAME, Context.MODE_PRIVATE))

        Handler(Looper.getMainLooper()).post {
            TaptSocket.getInstance()?.let {
                it.forceDisconnect()
                TaptSocket.clear()
            }

            Toast.makeText(context, "Your session has expired. Please log in again.", Toast.LENGTH_LONG).show()

            context.startActivity(
                Intent(context, PreLoginActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
