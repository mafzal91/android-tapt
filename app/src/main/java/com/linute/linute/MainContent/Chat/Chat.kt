package com.linute.linute.MainContent.Chat

import com.linute.linute.MainContent.DiscoverFragment.Post
import com.linute.linute.UtilsAndHelpers.Utils
import java.util.Date

/**
 * A row in a chat: a message, a date, or "somebody is typing".
 *
 * Only a photo has no text, or no room when the room could not be looked up. The date is missing
 * when the server's date can't be read.
 *
 * Created by Arman on 1/16/16.
 */
class Chat(
    val roomId: String?,
    val date: Date?,
    val ownerId: String,
    val messageId: String,
    message: String?,
    read: Boolean,
    isOwner: Boolean,
) {
    val message: String? = Utils.stripUnsupportedCharacters(message)

    @set:JvmName("setIsRead")
    var isRead: Boolean = read

    /** One of the TYPE_ numbers: which row to show. */
    var type: Int = if (isOwner) TYPE_MESSAGE_ME else TYPE_MESSAGE_OTHER_PERSON

    /** One of the MESSAGE_ numbers: what is in the message. */
    var messageType: Int = MESSAGE_TEXT

    var imageId: String? = null
    var videoId: String? = null
    var post: Post? = null
    var state: ChatState = ChatState.Posted

    /** A row without a message. */
    constructor(type: Int) : this(
        roomId = null,
        date = null,
        ownerId = "",
        messageId = "",
        message = "",
        read = false,
        isOwner = false,
    ) {
        this.type = type
    }

    enum class ChatState {
        Pending, Posted, Failed
    }

    companion object {
        const val TYPE_MESSAGE_ME = 0
        const val TYPE_MESSAGE_OTHER_PERSON = 1
        const val TYPE_ACTION_TYPING = 2
        const val TYPE_DATE_HEADER = 3
        const val TYPE_SYSTEM_MESSAGE = 4

        const val MESSAGE_TEXT = 0
        const val MESSAGE_IMAGE = 1
        const val MESSAGE_VIDEO = 2
        const val MESSAGE_SHARE_IMAGE = 3
        const val MESSAGE_SHARE_VIDEO = 4
    }
}
