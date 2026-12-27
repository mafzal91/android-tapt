package com.linute.linute.AnonChat

import android.content.res.Resources
import com.linute.linute.R

/** The first name of someone who is revealed. Until then, only their alias. */
val AnonChatSide.shownName: String
    get() = user?.run { firstName ?: fullName } ?: alias

/** Their name for TalkBack, which also says whether they are hidden. */
fun AnonChatSide.spokenName(resources: Resources): String =
    if (revealed) shownName else resources.getString(R.string.anon_hidden, shownName)

/** What a line says. The name comes from the chat as it is now, so a reveal changes old lines too. */
fun AnonMessage.words(chat: AnonChat, resources: Resources): String {
    val (me, them) = when (kind) {
        AnonMessageKind.TEXT -> return text
        AnonMessageKind.REVEALED -> R.string.anon_revealed_me to R.string.anon_revealed_them
        AnonMessageKind.REVEAL_OFFER -> R.string.anon_offer_me to R.string.anon_offer_them
        AnonMessageKind.REVEAL_DECLINED -> R.string.anon_declined_me to R.string.anon_declined_them
    }
    return if (mine) resources.getString(me) else resources.getString(them, chat.them.shownName)
}

/** Someone wants to chat with me, and I haven't answered. */
val AnonChat.isRequestToMe: Boolean
    get() = status == AnonChatStatus.REQUESTED && role == AnonChatRole.RECEIVER

/** The line under the name in the list. It never says why a request has no answer. */
fun AnonChat.summary(resources: Resources): String = when {
    status == AnonChatStatus.ENDED -> resources.getString(R.string.anon_ended)
    status == AnonChatStatus.REQUESTED && role == AnonChatRole.STARTER -> resources.getString(R.string.anon_list_waiting)
    else -> lastMessage?.words(this, resources).orEmpty()
}

/** What the server's push says about something they did, for the banner. Null when it sends none. */
fun AnonMessage.alert(chat: AnonChat, resources: Resources): String? = when {
    // The line of an offer I just said yes to comes read, because I know already
    mine || read -> null
    kind == AnonMessageKind.TEXT -> resources.getString(R.string.anon_alert_message, chat.them.user?.fullName ?: chat.them.alias, shortened(text))
    kind == AnonMessageKind.REVEALED -> resources.getString(R.string.anon_alert_revealed, chat.them.alias)
    kind == AnonMessageKind.REVEAL_OFFER -> resources.getString(R.string.anon_alert_offer, chat.them.alias)
    else -> null
}

private const val ALERT_LIMIT = 200

private fun shortened(text: String): String =
    if (text.codePointCount(0, text.length) <= ALERT_LIMIT) text
    else text.substring(0, text.offsetByCodePoints(0, ALERT_LIMIT - 1)) + "…"
