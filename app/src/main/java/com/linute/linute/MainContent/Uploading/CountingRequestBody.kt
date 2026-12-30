package com.linute.linute.MainContent.Uploading

import com.linute.linute.API.API_Methods
import okhttp3.MediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.Buffer
import okio.BufferedSink
import java.io.IOException

/** JSON that tells [listener] how much of it has been sent. */
class CountingRequestBody(private val json: String, private val listener: Listener) : RequestBody() {

    private val delegate = json.toRequestBody(API_Methods.JSON)

    override fun contentType(): MediaType? = delegate.contentType()

    override fun contentLength(): Long = delegate.contentLength()

    @Throws(IOException::class)
    override fun writeTo(sink: BufferedSink) {
        val buffer = Buffer().writeUtf8(json)
        var total = 0L
        while (true) {
            val read = buffer.read(sink.buffer, 2048)
            if (read == -1L) return
            total += read
            sink.flush()
            listener.onRequestProgress(total, contentLength())
        }
    }

    fun interface Listener {
        fun onRequestProgress(bytesWritten: Long, contentLength: Long)
    }
}
