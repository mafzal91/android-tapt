package com.linute.linute.MainContent.DiscoverFragment

import org.json.JSONArray
import org.json.JSONException

/**
 * Created by QiFeng on 6/20/16.
 */
class BlockedUsersSingleton private constructor() {

    /** Null until the server has sent a list. Until then, [add] and [remove] do nothing. */
    var blockedList: HashSet<String?>? = null
        private set

    @Throws(JSONException::class)
    fun setBlockedList(real: JSONArray, anon: JSONArray) {
        val list = HashSet<String?>()
        // Set before it is filled: after a bad entry, the entries before it stay.
        blockedList = list
        for (i in 0 until real.length()) list.add(real.getString(i))
        for (i in 0 until anon.length()) list.add(anon.getString(i))
    }

    fun contains(id: String?): Boolean = blockedList?.contains(id) == true

    fun add(id: String?) {
        blockedList?.add(id)
    }

    fun remove(id: String?) {
        blockedList?.remove(id)
    }

    companion object {
        private var singleton: BlockedUsersSingleton? = null

        @JvmStatic
        fun getBlockedListSingletion(): BlockedUsersSingleton =
            singleton ?: BlockedUsersSingleton().also { singleton = it }
    }
}
