package com.linute.linute.MainContent.EventBuses

/**
 * Created by QiFeng on 5/13/16.
 */
class NotificationEvent(val type: Short, private val hasNotification: Boolean) {

    fun hasNotification(): Boolean = hasNotification

    companion object {
        const val ACTIVITY: Short = 0
        const val DISCOVER: Short = 1
    }
}
