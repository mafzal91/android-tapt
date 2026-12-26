package com.linute.linute.MainContent.EditScreen

/**
 * Created by mikhail on 8/22/16.
 */
class ProcessingOptions {

    @JvmField var topInset: Int = 0
    @JvmField var bottomInset: Int = 0
    @JvmField var postAsAnon: Boolean = DEFAULT_POST_AS_ANON
    @JvmField var isAnonCommentsDisabled: Boolean = DEFAULT_ANON_COMMENTS_DISABLED
    @JvmField var filters: ArrayList<String> = ArrayList()
    @JvmField var stickers: ArrayList<String> = ArrayList()

    @JvmField var text: String = DEFAULT_TEXT

    companion object {
        const val DEFAULT_POST_AS_ANON = false
        const val DEFAULT_ANON_COMMENTS_DISABLED = true
        const val DEFAULT_TEXT = ""
    }
}
