package com.linute.linute.UtilsAndHelpers

import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Makes ids in the server's format (a MongoDB ObjectId), for things the app names before the server
 * has seen them. 24 hex digits: 4 bytes of time in seconds, 5 random bytes per run of the app, and
 * a 3-byte counter.
 */
object ObjectIds {

    private val RANDOM = SecureRandom().nextLong() and 0xFFFFFFFFFFL
    private val COUNTER = AtomicInteger(SecureRandom().nextInt())

    @JvmStatic
    fun next(): String = String.format(
        Locale.US, "%08x%010x%06x",
        (System.currentTimeMillis() / 1000).toInt(), RANDOM, COUNTER.getAndIncrement() and 0xFFFFFF
    )
}
