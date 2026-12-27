package com.linute.linute.AnonChat

import org.json.JSONArray
import org.json.JSONObject

/** Things that must never show up in a log, a report or a screen while someone is hidden. */
const val SECRET_TEXT = "the tea is hot today"
const val SECRET_ALIAS = "Sneaky Llama"
const val SECRET_NAME = "Quentin"
const val SECRET_PERSON = "5a5a5a5a5a5a5a5a5a5a5a5a"

const val CHAT = "aaaaaaaaaaaaaaaaaaaaaaaa"

/** Answers as the server writes them. */
fun messageJson(
    id: String = "m1",
    minute: Int = 1,
    from: String = "them",
    kind: String = "text",
    text: String = SECRET_TEXT,
    read: Boolean = false,
    sendId: String? = null,
): JSONObject = JSONObject()
    .put("id", id).put("from", from).put("kind", kind).put("text", text)
    .put("date", "2026-12-26T10:%02d:00.000Z".format(minute)).put("read", read)
    .put("sendId", sendId ?: JSONObject.NULL)

fun chatJson(
    id: String = CHAT,
    status: String = "open",
    role: String = "receiver",
    revealed: Boolean = false,
    user: JSONObject? = null,
    last: JSONObject? = messageJson(),
): JSONObject = JSONObject()
    .put("id", id).put("kind", "direct").put("status", status).put("role", role)
    .put("me", JSONObject().put("alias", "Quiet Panda").put("image", "panda").put("revealed", true))
    .put(
        "them",
        JSONObject().put("alias", SECRET_ALIAS).put("image", "llama").put("revealed", revealed)
            .put("user", user ?: JSONObject.NULL),
    )
    .put("revealOffer", "none").put("offerId", JSONObject.NULL).put("lastMessage", last ?: JSONObject.NULL).put("unread", 1)
    .put("blocked", false).put("date", "2026-12-26T09:00:00.000Z")

/** A page of the list, as the server writes it. */
fun listJson(vararg chats: JSONObject, skip: Int = 0, limit: Int = 20, total: Int = chats.size): JSONObject =
    JSONObject().put("chats", JSONArray(chats.toList())).put("skip", skip).put("limit", limit).put("totalCount", total)

fun personJson(): JSONObject = JSONObject()
    .put("id", SECRET_PERSON).put("firstName", SECRET_NAME).put("lastName", JSONObject.NULL)
    .put("fullName", SECRET_NAME).put("userName", JSONObject.NULL).put("profileImage", "face")

fun chat(
    id: String = CHAT,
    status: String = "open",
    role: String = "receiver",
    revealed: Boolean = false,
    user: JSONObject? = null,
    last: JSONObject? = messageJson(),
): AnonChat = AnonChat.from(chatJson(id, status, role, revealed, user, last))!!

fun message(id: String, minute: Int, from: String = "them", read: Boolean = false): AnonMessage =
    AnonMessage.from(messageJson(id, minute, from, read = read))!!
