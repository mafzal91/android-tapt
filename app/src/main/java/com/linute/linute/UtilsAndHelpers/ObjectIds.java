package com.linute.linute.UtilsAndHelpers;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Makes ids in the server's format (a MongoDB ObjectId), for things the app names before the server
 * has seen them. 24 hex digits: 4 bytes of time in seconds, 5 random bytes per run of the app, and
 * a 3-byte counter.
 */
public final class ObjectIds {

    private static final long RANDOM = new SecureRandom().nextLong() & 0xFFFFFFFFFFL;
    private static final AtomicInteger COUNTER = new AtomicInteger(new SecureRandom().nextInt());

    private ObjectIds() {
    }

    public static String next() {
        return String.format(Locale.US, "%08x%010x%06x",
                (int) (System.currentTimeMillis() / 1000), RANDOM, COUNTER.getAndIncrement() & 0xFFFFFF);
    }
}
