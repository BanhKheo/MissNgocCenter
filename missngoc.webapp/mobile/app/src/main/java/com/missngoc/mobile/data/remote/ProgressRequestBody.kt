package com.missngoc.mobile.data.remote

import okhttp3.MediaType
import okhttp3.RequestBody
import okio.BufferedSink
import okio.ForwardingSink
import okio.buffer

/** Reports how much of [delegate] has been written, as a percentage 0–100, for the upload progress bar. */
class ProgressRequestBody(
    private val delegate: RequestBody,
    private val onProgress: (Int) -> Unit,
) : RequestBody() {
    override fun contentType(): MediaType? = delegate.contentType()

    override fun contentLength(): Long = delegate.contentLength()

    override fun writeTo(sink: BufferedSink) {
        val total = contentLength()
        var written = 0L
        var last = -1
        val counting = object : ForwardingSink(sink) {
            override fun write(source: okio.Buffer, byteCount: Long) {
                super.write(source, byteCount)
                written += byteCount
                val percent = if (total > 0) ((written * 100) / total).toInt().coerceIn(0, 100) else 0
                if (percent != last) {
                    last = percent
                    onProgress(percent)
                }
            }
        }.buffer()
        delegate.writeTo(counting)
        counting.flush()
    }
}
