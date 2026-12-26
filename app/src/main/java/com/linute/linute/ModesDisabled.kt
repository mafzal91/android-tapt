package com.linute.linute

/**
 * Created by QiFeng on 11/4/16.
 */
class ModesDisabled private constructor() {

    @get:JvmName("realPosts")
    var realPosts: Boolean = false

    @get:JvmName("realComments")
    var realComments: Boolean = false

    @get:JvmName("anonPosts")
    var anonPosts: Boolean = false

    @get:JvmName("anonComments")
    var anonComments: Boolean = false

    companion object {
        private var modes: ModesDisabled? = null

        @JvmStatic
        fun getInstance(): ModesDisabled = modes ?: ModesDisabled().also { modes = it }
    }
}
