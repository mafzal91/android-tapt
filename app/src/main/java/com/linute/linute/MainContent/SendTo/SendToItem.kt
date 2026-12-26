package com.linute.linute.MainContent.SendTo

/**
 * Created by QiFeng on 7/15/16.
 */
class SendToItem(val type: Short, val name: String, val id: String, val image: String) {

    var isChecked: Boolean = false

    override fun equals(other: Any?): Boolean = other is SendToItem && other.id == id

    override fun hashCode(): Int = id.hashCode()

    companion object {
        const val TYPE_PERSON: Short = 0
        const val TYPE_TREND: Short = 1
        const val TYPE_CAMPUS: Short = 2
    }
}
