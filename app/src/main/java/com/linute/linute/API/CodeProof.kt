package com.linute.linute.API

import android.content.Context
import android.widget.Toast
import com.linute.linute.R
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/**
 * The confirmation that comes back with a right code. It goes along with the sign-up, or with the
 * change of email or phone number. Null when the server sends none; then nothing goes along.
 *
 * Keep it out of the log. That includes a JSONException about the answer, which can quote it.
 */
object CodeProof {

    @JvmStatic
    fun from(answer: JSONObject): String? =
        if (answer.isNull("proof")) null else answer.optString("proof").ifEmpty { null }

    /** Reads the whole answer. An unreadable one has no proof. */
    @JvmStatic
    fun from(response: Response): String? = try {
        from(JSONObject(response.body.string()))
    } catch (e: IOException) {
        null
    } catch (e: JSONException) {
        null
    }

    /** Says so when the server no longer takes this proof. False when that is not what happened. */
    @JvmStatic
    fun showIfStale(context: Context?, proof: String?, status: Int): Boolean {
        if (context == null || proof == null || status != 412) return false
        Toast.makeText(context, R.string.confirmation_stale, Toast.LENGTH_LONG).show()
        return true
    }
}
