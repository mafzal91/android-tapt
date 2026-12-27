package com.linute.linute.AnonChat

import com.linute.linute.AnonChat.FakeAnonServer.Reply
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/** A server with one chat in it, which keeps to the rules of the real one. */
class FakeAnonChat(private val server: FakeAnonServer) {

    @Volatile var status = "open"
    @Volatile var role = "receiver"
    @Volatile var revealed = false
    @Volatile var meRevealed = true
    @Volatile var blocked = false

    /** Whose offer to swap names is open. */
    @Volatile var offer = "none"
        set(value) {
            if (value != "none") offers++
            field = value
        }
    @Volatile private var offers = 0

    /** Each new offer has its own. */
    val offerId get() = if (offer == "none") null else "offer$offers"
    @Volatile var exists = true
    @Volatile var termsAccepted = true

    /** Sent even while they are hidden, which the real server never does. */
    @Volatile var leaksPerson = false

    /** Loses an answer after the server has done what was asked. */
    @Volatile var loses: (Request) -> Boolean = { false }

    /** Never reaches the server. */
    @Volatile var fails: (Request) -> Boolean = { false }

    /** What a report gets instead of a yes. */
    @Volatile var reportAnswer: Reply? = null

    /** Oldest first. */
    @Volatile var messages = listOf(messageJson())

    /** One more message, also while a call is being answered. */
    @Synchronized
    fun add(message: JSONObject) {
        messages = messages + message
    }

    init {
        server.answer = ::answer
    }

    fun sent(method: String, path: String = "") =
        server.requests.filter { it.method == method && it.url.encodedPath.endsWith(path) }

    val said get() = sent("POST", "/messages").map { JSONObject(FakeAnonServer.bodyOf(it)).getString("text") }

    private fun view(): JSONObject = chatJson(
        status = status, role = role, revealed = revealed,
        user = if (revealed || leaksPerson) personJson() else null,
        last = messages.lastOrNull(),
    ).apply {
        getJSONObject("me").put("revealed", meRevealed)
        put("blocked", blocked)
        put("revealOffer", offer)
        put("offerId", offerId ?: JSONObject.NULL)
        put("unread", if (status == "ended") 0 else messages.count { it.getString("from") == "them" && !it.getBoolean("read") })
    }

    private fun refuse(status: Int, code: String) = Reply(status, """{"code":"$code","error":"$SECRET_TEXT"}""")

    /** With the chat as it is now. */
    private fun changed(code: String) =
        Reply(409, JSONObject().put("code", code).put("error", SECRET_TEXT).put("chat", view()).toString())

    @Synchronized
    private fun answer(request: Request): Reply? {
        if (fails(request)) return null
        val reply = handle(request, request.url.pathSegments.drop(1))
        return if (loses(request)) null else reply
    }

    private fun handle(request: Request, path: List<String>): Reply {
        if (path == listOf("terms")) return Reply(200, """{"url":"https://tapt.test/terms","version":"1"}""")
        if (path == listOf("terms", "accept")) return Reply(200, "{}").also { termsAccepted = true }
        if (path == listOf("anon-chats", "settings")) return Reply(200, """{"direct":true,"random":true}""")
        if (path == listOf("reports")) return reportAnswer ?: Reply(200, "{}")
        if (path == listOf("anon-chats")) return Reply(200, listJson(*(if (exists) arrayOf(view()) else emptyArray())).toString())
        if (!exists) return refuse(404, "NOT_FOUND")
        when (path.drop(2).joinToString("/")) {
            "" -> if (request.method == "DELETE") {
                exists = false
                return Reply(200, """{"ok":true}""")
            }
            "messages" -> return if (request.method == "GET") history(request) else say(request)
            "read" -> messages = messages.map {
                if (it.getString("from") == "them") JSONObject(it.toString()).put("read", true) else it
            }
            "accept", "decline" -> {
                if (path.last() == "accept" && !termsAccepted) return refuse(428, "TERMS_NOT_ACCEPTED")
                if (status == "ended") return refuse(409, "CHAT_ENDED")
                if (status != "requested") return refuse(409, "NOT_A_REQUEST")
                status = if (path.last() == "accept") "open" else "ended"
            }
            "reveal" -> {
                if (status != "open") return refuse(409, "CHAT_ENDED")
                meRevealed = true
                offer = "none"
                line("me", "revealed")
            }
            "reveal-offer" -> {
                if (status != "open") return refuse(409, "CHAT_ENDED")
                if (request.method == "DELETE") {
                    if (offer == "theirs") line("me", "reveal_declined")
                    offer = "none"
                } else {
                    if (revealed || meRevealed) return refuse(409, "ALREADY_REVEALED")
                    if (offer == "theirs") return changed("OFFER_CHANGED")
                    if (offer == "none") {
                        offer = "mine"
                        line("me", "reveal_offer")
                    }
                }
            }
            "reveal-offer/accept" -> {
                if (status != "open") return refuse(409, "CHAT_ENDED")
                val wanted = JSONObject(FakeAnonServer.bodyOf(request)).getString("offer")
                if (offer != "theirs" || wanted != offerId) return changed("OFFER_CHANGED")
                revealed = true
                meRevealed = true
                offer = "none"
                line("them", "revealed", read = true)
                line("me", "revealed")
            }
            "block" -> {
                blocked = request.method == "POST"
                status = "ended"
                return Reply(200, """{"blocked":$blocked}""")
            }
        }
        return Reply(200, view().toString())
    }

    private fun line(from: String, kind: String, read: Boolean = false) {
        messages = messages + messageJson("line${messages.size}", 30 + messages.size, from, kind, "", read)
    }

    private fun history(request: Request): Reply {
        val before = request.url.queryParameter("before")
        val limit = request.url.queryParameter("limit")!!.toInt()
        val older = if (before == null) messages else messages.takeWhile { it.getString("id") != before }
        val page = JSONObject().put("hasMore", older.size > limit).put("limit", limit)
            .put("messages", JSONArray(older.takeLast(limit).reversed()))
        return Reply(200, page.toString())
    }

    private fun say(request: Request): Reply {
        val body = JSONObject(FakeAnonServer.bodyOf(request))
        val sendId = body.getString("sendId")
        messages.find { it.opt("sendId") == sendId }?.let { return Reply(201, it.toString()) }
        if (!termsAccepted) return refuse(428, "TERMS_NOT_ACCEPTED")
        if (status != "open") return refuse(409, "CHAT_ENDED")
        if (body.getBoolean("revealed") != meRevealed) return changed("MASK_CHANGED")
        val message = messageJson("new${messages.size}", 30 + messages.size, "me", text = body.getString("text"), sendId = sendId)
        messages = messages + message
        return Reply(201, message.toString())
    }
}
