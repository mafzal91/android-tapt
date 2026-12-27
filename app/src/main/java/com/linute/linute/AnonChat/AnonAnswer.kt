package com.linute.linute.AnonChat

import org.json.JSONException
import org.json.JSONObject

/**
 * What came of a call. It holds our own words for what went wrong and never the server's text, an
 * exception or a part of the answer, so none of them can end up on a screen or in a report.
 */
sealed interface AnonAnswer<out T> {

    class Ok<T>(val value: T) : AnonAnswer<T> {
        override fun toString() = "Ok"
    }

    /** The server said no, for a reason the app knows. */
    data class Refused(val code: AnonRefusal) : AnonAnswer<Nothing>

    /** Agree to the terms first, then send the same call again. */
    data object TermsNeeded : AnonAnswer<Nothing>

    /** The server doesn't have the feature. Hide it. */
    data object FeatureOff : AnonAnswer<Nothing>

    /** 401. SessionExpiry has already signed the person out. */
    data object SignedOut : AnonAnswer<Nothing>

    /** The account is banned or deleted. */
    data object Locked : AnonAnswer<Nothing>

    /** No answer came back. A message may still have been sent. */
    data object Lost : AnonAnswer<Nothing>

    /** Anything else. */
    data object Failed : AnonAnswer<Nothing>

    /** It didn't work, and trying again may help. The others have their own way out of the screen. */
    val isFailure: Boolean get() = this is Refused || this == Lost || this == Failed

    companion object {

        /** The code decides, not the status alone: a 403 or 404 without a code means something else. */
        fun <T> read(status: Int, body: String, anonRoute: Boolean, parse: (JSONObject) -> T): AnonAnswer<T> {
            if (status == 401) return SignedOut
            val json = try {
                JSONObject(body)
            } catch (e: JSONException) {
                null
            }
            if (status in 200..299) {
                return try {
                    if (json == null) Failed else Ok(parse(json))
                } catch (e: JSONException) {
                    Failed
                }
            }
            val code = json?.opt("code") as? String
            return when {
                code == "TERMS_NOT_ACCEPTED" -> TermsNeeded
                code != null -> AnonRefusal.entries.find { it.name == code }?.let(::Refused) ?: Failed
                status == 403 || status == 410 -> Locked
                status == 404 && anonRoute -> FeatureOff
                else -> Failed
            }
        }
    }
}

/** The server's codes. Any other code is just a failure. */
enum class AnonRefusal {
    NOT_AVAILABLE,
    NOT_IN_POOL,
    NO_ONE_AROUND,
    ALREADY_CHATTING,
    SLOW_DOWN,
    NOT_FOUND,
    NOT_A_REQUEST,
    NOT_ACCEPTED,
    CHAT_ENDED,
    ALREADY_REVEALED,
    TERMS_VERSION_MISMATCH,
}
