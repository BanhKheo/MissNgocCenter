package com.missngoc.mobile.data.remote

import java.net.URLDecoder

/**
 * The file name in a Content-Disposition header, as the web's `downloadBlob` (api/client.ts) reads it: the UTF-8
 * name (`filename*=UTF-8''…`, RFC 5987) first, then the plain `filename="…"`; null when there is neither.
 */
fun fileNameFrom(contentDisposition: String?): String? {
    val header = contentDisposition ?: return null
    STAR.find(header)?.let { match ->
        // decodeURIComponent: "+" stays a plus sign
        return runCatching { URLDecoder.decode(match.groupValues[1].replace("+", "%2B"), "UTF-8") }.getOrNull()
    }
    return PLAIN.find(header)?.groupValues?.get(1)
}

/** A name safe to keep in the app's cache: no folder separators or characters file systems refuse. */
fun safeCacheName(name: String): String = name.replace(UNSAFE, " ").trim().ifEmpty { "file" }

private val UNSAFE = Regex("""[\\/:*?"<>|\x00-\x1F]+""")
private val STAR = Regex("""filename\*=UTF-8''([^;]+)""", RegexOption.IGNORE_CASE)
private val PLAIN = Regex("""filename="([^"]+)"""", RegexOption.IGNORE_CASE)

const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
