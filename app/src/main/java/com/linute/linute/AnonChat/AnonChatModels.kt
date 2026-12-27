package com.linute.linute.AnonChat

import com.linute.linute.UtilsAndHelpers.Utils
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.text.ParseException
import java.util.UUID

// What the server says about anonymous chats. docs/ANON_CHAT.md in the server repo has the rules.
//
// None of these classes writes its contents in toString(), so a log line, an exception or a crash
// report can't show a message or who someone is. For the same reason, an answer that can't be read
// throws an exception that names the field only.

/** Who may start a chat with me. */
data class AnonChatSettings(val direct: Boolean, val random: Boolean) {
    companion object {
        fun from(json: JSONObject) = AnonChatSettings(json.flag("direct"), json.flag("random"))
    }
}

enum class AnonChatKind { DIRECT, RANDOM }

/** In the order a chat goes through them. */
enum class AnonChatStatus { REQUESTED, OPEN, ENDED }

enum class AnonChatRole { STARTER, RECEIVER }

enum class AnonRevealOffer { NONE, MINE, THEIRS }

/** What a line in a chat is. All but [TEXT] have no text, and the app writes the words. */
enum class AnonMessageKind { TEXT, REVEALED, REVEAL_OFFER, REVEAL_DECLINED }

/** The other person, once they are revealed. */
data class AnonChatPerson(
    val id: String,
    val firstName: String?,
    val lastName: String?,
    val fullName: String?,
    val profileImage: String,
) {
    override fun toString() = "AnonChatPerson"

    companion object {
        fun from(json: JSONObject) = AnonChatPerson(
            id = json.text("id"),
            firstName = json.textOrNull("firstName"),
            lastName = json.textOrNull("lastName"),
            fullName = json.textOrNull("fullName"),
            profileImage = json.text("profileImage"),
        )
    }
}

/** One side of a chat. [user] is only ever there for the other person, after they are revealed. */
data class AnonChatSide(
    val alias: String,
    val image: String,
    val revealed: Boolean,
    val user: AnonChatPerson? = null,
) {
    override fun toString() = "AnonChatSide"

    companion object {
        fun from(json: JSONObject): AnonChatSide {
            val revealed = json.flag("revealed")
            return AnonChatSide(
                alias = json.text("alias"),
                image = json.text("image"),
                revealed = revealed,
                // The server sends no person while they are hidden. If it ever did, drop them here.
                user = if (revealed) json.optJSONObject("user")?.let(AnonChatPerson::from) else null,
            )
        }
    }
}

data class AnonMessage(
    val id: String,
    val mine: Boolean,
    val kind: AnonMessageKind,
    val text: String,
    val date: Long,
    val read: Boolean,
    /** Only on my own texts: the id that the app gave it in [AnonOutgoing]. */
    val sendId: String? = null,
) : Comparable<AnonMessage> {

    override fun toString() = "AnonMessage"

    /** Oldest first, as the server sorts them. */
    override fun compareTo(other: AnonMessage) = compareValuesBy(this, other, { it.date }, { it.id })

    companion object {
        /** Null for a kind this version of the app doesn't know, which is then left out. */
        fun from(json: JSONObject): AnonMessage? {
            val kind = json.oneOf<AnonMessageKind>("kind") ?: return null
            return AnonMessage(
                id = json.text("id"),
                mine = when (json.text("from")) {
                    "me" -> true
                    "them" -> false
                    else -> throw JSONException("from")
                },
                kind = kind,
                text = json.text("text"),
                date = json.date("date"),
                read = json.flag("read"),
                sendId = json.textOrNull("sendId"),
            )
        }
    }
}

data class AnonChat(
    val id: String,
    val kind: AnonChatKind,
    val status: AnonChatStatus,
    val role: AnonChatRole,
    val me: AnonChatSide,
    val them: AnonChatSide,
    val revealOffer: AnonRevealOffer,
    /** The offer that is open. Each new one has its own. */
    val offerId: String?,
    val lastMessage: AnonMessage?,
    val unread: Int,
    /** I blocked the other person here, and can unblock them. */
    val blocked: Boolean,
    val date: Long,
) {
    /** When something was last said, for the order of the list. */
    val lastActive: Long get() = maxOf(date, lastMessage?.date ?: 0)

    override fun toString() = "AnonChat"

    /**
     * Whether this copy was made before [other]. Answers and events have no number, but a chat only
     * moves forward: it never goes back to an earlier status, and nobody puts their mask back on
     * while it goes on.
     */
    fun isOlderThan(other: AnonChat): Boolean {
        if (status != other.status) return status < other.status
        if (me.revealed != other.me.revealed) return other.me.revealed
        if (them.revealed != other.them.revealed) {
            // Nobody shows who they are in a chat that ended. But someone who deletes their account is
            // hidden again, so there the copy that still names them is the older one.
            return if (status == AnonChatStatus.ENDED) them.revealed else other.them.revealed
        }
        // A last message of an unknown kind is missing here, and says nothing about the order
        if (lastMessage == null || other.lastMessage == null) return false
        return lastMessage.date < other.lastMessage.date
    }

    companion object {
        /** Null for a kind, status or role this version of the app doesn't know. */
        fun from(json: JSONObject): AnonChat? {
            return AnonChat(
                id = json.text("id"),
                kind = json.oneOf<AnonChatKind>("kind") ?: return null,
                status = json.oneOf<AnonChatStatus>("status") ?: return null,
                role = json.oneOf<AnonChatRole>("role") ?: return null,
                me = AnonChatSide.from(json.getJSONObject("me")).copy(user = null),
                them = AnonChatSide.from(json.getJSONObject("them")),
                revealOffer = json.oneOf<AnonRevealOffer>("revealOffer") ?: AnonRevealOffer.NONE,
                offerId = json.textOrNull("offerId"),
                lastMessage = json.optJSONObject("lastMessage")?.let(AnonMessage::from),
                unread = json.getInt("unread"),
                blocked = json.flag("blocked"),
                date = json.date("date"),
            )
        }
    }
}

/** One page of the list. */
class AnonChatPage(val chats: List<AnonChat>, val skip: Int, val limit: Int, val totalCount: Int) {
    companion object {
        fun from(json: JSONObject) = AnonChatPage(
            chats = json.getJSONArray("chats").mapObjects(AnonChat::from),
            skip = json.getInt("skip"),
            limit = json.getInt("limit"),
            totalCount = json.getInt("totalCount"),
        )
    }
}

/** One page of a chat's messages. */
class AnonMessagePage(val messages: List<AnonMessage>, val hasMore: Boolean) {
    companion object {
        fun from(json: JSONObject) = AnonMessagePage(
            messages = json.getJSONArray("messages").mapObjects(AnonMessage::from),
            hasMore = json.flag("hasMore"),
        )
    }
}

/** The terms of service. Whoever agrees sends back the [version] they were shown. */
data class AnonChatTerms(val url: String, val version: String) {
    companion object {
        fun from(json: JSONObject) = AnonChatTerms(json.text("url"), json.text("version"))
    }
}

/** Texts are sent without the spaces around them, and counted that way, in UTF-16 units. */
object AnonChatText {
    const val REQUEST_LIMIT = 500
    const val MESSAGE_LIMIT = 2000

    fun clean(text: String): String = text.trim()

    fun fits(text: String, limit: Int): Boolean = clean(text).length in 1..limit
}

/**
 * A text that I send. Until there is an answer it stays the same one, also when it is sent again. The
 * server knows it by its [sendId], and then answers for the first time and doesn't say it twice.
 */
class AnonOutgoing(text: String) {
    val text = AnonChatText.clean(text)
    val sendId = UUID.randomUUID().toString()
}

// org.json's own getters put the value into the exception, and optString turns null into "null"

private fun JSONObject.text(key: String): String = opt(key) as? String ?: throw JSONException(key)

private fun JSONObject.textOrNull(key: String): String? = opt(key) as? String

private fun JSONObject.flag(key: String): Boolean = opt(key) as? Boolean ?: throw JSONException(key)

private fun JSONObject.date(key: String): Long =
    try {
        Utils.getDateFormat().parse(text(key))!!.time
    } catch (e: ParseException) {
        throw JSONException(key)
    }

private inline fun <reified T : Enum<T>> JSONObject.oneOf(key: String): T? {
    val name = text(key)
    return enumValues<T>().find { it.name.equals(name, ignoreCase = true) }
}

private fun <T : Any> JSONArray.mapObjects(read: (JSONObject) -> T?): List<T> =
    (0 until length()).mapNotNull { read(getJSONObject(it)) }
