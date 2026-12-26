package com.linute.linute.MainContent.DiscoverFragment

/**
 * Created by QiFeng on 11/3/16.
 */
class PollsSingleton private constructor() {

    private val polls = HashMap<String, Poll>()

    fun contains(p: Poll): Boolean = polls.containsKey(p.id)

    fun updateOrAddPoll(p: Poll): Poll {
        val known = polls[p.id]
        if (known != null) {
            known.update(p)
            return known
        }
        polls[p.id] = p
        return p
    }

    companion object {
        private var singleton: PollsSingleton? = null

        @JvmStatic
        fun init() {
            getInstance()
        }

        @JvmStatic
        fun getInstance(): PollsSingleton = singleton ?: PollsSingleton().also { singleton = it }
    }
}
