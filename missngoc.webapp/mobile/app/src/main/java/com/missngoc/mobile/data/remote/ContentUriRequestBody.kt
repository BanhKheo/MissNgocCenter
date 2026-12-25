package com.missngoc.mobile.data.remote

import android.content.ContentResolver
import android.net.Uri
import androidx.core.net.toUri
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import java.io.IOException

/** A file chosen with the system picker: its `content://` [uri] as a string, the name it shows, and its size or -1. */
data class PickedFile(val uri: String, val name: String, val size: Long = -1) : java.io.Serializable

/**
 * The bytes of a `content://` file, read while they are sent and never held in memory. Each write opens the file
 * again, so OkHttp can resend it. The length is left unknown (chunked): the size a provider reports is not always
 * the size it serves.
 */
class ContentUriRequestBody(
    private val resolver: ContentResolver,
    private val uri: Uri,
    private val type: MediaType?,
) : RequestBody() {
    override fun contentType(): MediaType? = type

    override fun contentLength(): Long = -1

    override fun writeTo(sink: BufferedSink) {
        val input = resolver.openInputStream(uri) ?: throw IOException("Không đọc được file đã chọn")
        input.source().use { sink.writeAll(it) }
    }
}

/** The "file" part of a multipart upload, under the file's real name. */
fun filePart(resolver: ContentResolver, file: PickedFile): MultipartBody.Part {
    val uri = file.uri.toUri()
    val type = (resolver.getType(uri) ?: mimeOfName(file.name))?.toMediaTypeOrNull()
    return MultipartBody.Part.createFormData("file", file.name, ContentUriRequestBody(resolver, uri, type))
}

/** A type from the extension, for providers that give none. */
fun mimeOfName(name: String): String? = when (name.substringAfterLast('.', "").lowercase()) {
    "xlsx" -> XLSX_MIME
    "csv" -> "text/csv"
    else -> null
}

/** What the import picker offers (.xlsx, .csv); some file managers call a .csv "text/plain" or "application/vnd.ms-excel". */
val IMPORT_MIMES = arrayOf(XLSX_MIME, "text/csv", "text/comma-separated-values", "application/csv", "text/plain", "application/vnd.ms-excel")

/** "Chọn file Excel AI trả về": .xlsx only, as the web. */
val XLSX_MIMES = arrayOf(XLSX_MIME)
