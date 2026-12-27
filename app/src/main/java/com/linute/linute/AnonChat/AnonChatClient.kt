package com.linute.linute.AnonChat

import android.content.Context
import com.linute.linute.API.API_Methods
import com.linute.linute.API.DeviceInfoSingleton
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import kotlin.coroutines.resume

/**
 * The anonymous chat routes. It uses the app's own OkHttp client, so a 401 signs out as anywhere
 * else. It logs nothing and keeps nothing.
 */
class AnonChatClient(context: Context) {

    private val context = context.applicationContext

    suspend fun settings(): AnonAnswer<AnonChatSettings> =
        send("GET", listOf(CHATS, "settings"), parse = AnonChatSettings::from)

    /** Changes only the switches that are given. */
    suspend fun saveSettings(direct: Boolean? = null, random: Boolean? = null): AnonAnswer<AnonChatSettings> =
        send(
            "PUT", listOf(CHATS, "settings"),
            // put() leaves out a null
            body = JSONObject().put("direct", direct).put("random", random),
            parse = AnonChatSettings::from,
        )

    suspend fun ask(user: String, message: AnonOutgoing): AnonAnswer<AnonChat> =
        start(JSONObject().put("user", user), message)

    suspend fun askRandom(message: AnonOutgoing): AnonAnswer<AnonChat> =
        start(JSONObject().put("random", true), message)

    /** A request always starts behind the mask. */
    private suspend fun start(body: JSONObject, message: AnonOutgoing) =
        send("POST", listOf(CHATS), body = body.with(message, revealed = false), parse = ::chat)

    private fun JSONObject.with(message: AnonOutgoing, revealed: Boolean) =
        put("text", message.text).put("revealed", revealed).put("sendId", message.sendId)

    suspend fun chats(skip: Int = 0, limit: Int = 20): AnonAnswer<AnonChatPage> =
        send("GET", listOf(CHATS), mapOf("limit" to "$limit", "skip" to "$skip"), parse = AnonChatPage::from)

    suspend fun chat(id: String): AnonAnswer<AnonChat> = send("GET", listOf(CHATS, id), parse = ::chat)

    suspend fun accept(id: String): AnonAnswer<AnonChat> = change(id, "accept")

    suspend fun decline(id: String): AnonAnswer<AnonChat> = change(id, "decline")

    /** Only for a chat that is open and on the screen: the other person sees it. */
    suspend fun read(id: String): AnonAnswer<AnonChat> = change(id, "read")

    suspend fun reveal(id: String): AnonAnswer<AnonChat> = change(id, "reveal")

    /** Offers to reveal together. It never says yes to an offer of theirs. */
    suspend fun offerReveal(id: String): AnonAnswer<AnonChat> = change(id, "reveal-offer")

    /** Says yes to exactly this [offer] of theirs. */
    suspend fun acceptReveal(id: String, offer: String): AnonAnswer<AnonChat> =
        send("POST", listOf(CHATS, id, "reveal-offer", "accept"), body = JSONObject().put("offer", offer), parse = ::chat)

    /** Takes my offer back, or says no to theirs. */
    suspend fun endRevealOffer(id: String): AnonAnswer<AnonChat> = change(id, "reveal-offer", "DELETE")

    private suspend fun change(id: String, action: String, method: String = "POST") =
        send(method, listOf(CHATS, id, action), parse = ::chat)

    /** The newest messages, or the ones before the message [before]. */
    suspend fun messages(id: String, before: String? = null, limit: Int = 50): AnonAnswer<AnonMessagePage> {
        val query = mutableMapOf("limit" to "$limit")
        if (before != null) query["before"] = before
        return send("GET", listOf(CHATS, id, "messages"), query, parse = AnonMessagePage::from)
    }

    /** @param revealed whether the screen says that they can see me. If that is wrong, nothing is sent. */
    suspend fun say(id: String, message: AnonOutgoing, revealed: Boolean): AnonAnswer<AnonMessage> =
        send("POST", listOf(CHATS, id, "messages"), body = JSONObject().with(message, revealed)) {
            AnonMessage.from(it) ?: throw JSONException("kind")
        }

    /** The answer is whether they are blocked now. */
    suspend fun block(id: String): AnonAnswer<Boolean> = block(id, "POST")

    suspend fun unblock(id: String): AnonAnswer<Boolean> = block(id, "DELETE")

    private suspend fun block(id: String, method: String) =
        send(method, listOf(CHATS, id, "block")) { it.getBoolean("blocked") }

    /** Leaves the chat, or clears one that ended. */
    suspend fun leave(id: String): AnonAnswer<Unit> = send("DELETE", listOf(CHATS, id)) {}

    suspend fun report(id: String, reason: Int): AnonAnswer<Unit> =
        send("POST", listOf("reports"), body = JSONObject().put("anonChat", id).put("reason", reason)) {}

    suspend fun terms(): AnonAnswer<AnonChatTerms> = send("GET", listOf("terms"), parse = AnonChatTerms::from)

    suspend fun acceptTerms(version: String): AnonAnswer<Unit> =
        send("POST", listOf("terms", "accept"), body = JSONObject().put("version", version)) {}

    private fun chat(json: JSONObject) = AnonChat.from(json) ?: throw JSONException("chat")

    private suspend fun <T> send(
        method: String,
        path: List<String>,
        query: Map<String, String> = emptyMap(),
        body: JSONObject? = null,
        parse: (JSONObject) -> T,
    ): AnonAnswer<T> {
        val url = HttpUrl.Builder().scheme(API_Methods.SCHEME).host(API_Methods.HOST).addPathSegment(API_Methods.VERSION)
        path.forEach(url::addPathSegment)
        query.forEach(url::addQueryParameter)

        // OkHttp wants a body with a POST and a PUT
        val json = body ?: if (method == "GET" || method == "DELETE") null else JSONObject()
        val request = Request.Builder()
            .url(url.build())
            .headers(headers())
            .cacheControl(CacheControl.Builder().noStore().build())
            .method(method, json?.toString()?.toByteArray()?.toRequestBody(API_Methods.JSON))
            .build()

        return suspendCancellableCoroutine { waiting ->
            val call = API_Methods.CLIENT.newCall(request)
            waiting.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = waiting.resume(AnonAnswer.Lost)

                override fun onResponse(call: Call, response: Response) {
                    val text = try {
                        response.use { it.body.string() }
                    } catch (e: IOException) {
                        return waiting.resume(AnonAnswer.Lost)
                    }
                    waiting.resume(AnonAnswer.read(response.code, text, path.first() == CHATS, parse))
                }
            })
        }
    }

    private fun headers(): Headers {
        // getMainHeader reads the device from here, and has no context to make it itself
        DeviceInfoSingleton.getInstance(context)
        val token = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", null).orEmpty()
        val headers = Headers.Builder()
        // The phone may not know a value, such as its device id
        for ((name, value) in API_Methods.getMainHeader(token)) headers.add(name, value.orEmpty())
        return headers.build()
    }

    private companion object {
        const val CHATS = "anon-chats"
    }
}
