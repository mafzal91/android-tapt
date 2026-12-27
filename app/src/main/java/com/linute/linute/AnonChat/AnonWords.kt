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
