package com.linute.linute.MainContent.EventBuses

/**
 * Created by QiFeng on 4/16/16.
 */
class NewMessageEvent(private val hasNewMessage: Boolean) {

    var roomId: String? = null
    var message: String? = null

    fun hasNewMessage(): Boolean = hasNewMessage
}
