package com.missngoc.mobile.data.remote

import com.squareup.moshi.Types
import retrofit2.HttpException
import java.io.IOException

/** Turns a failed call into a message for the user, preferring the server's own (Vietnamese) message. */
fun Throwable.toUserMessage(): String = when (this) {
    is HttpException -> when (code()) {
        429 -> "Thử quá nhiều lần. Chờ 1 phút rồi thử lại."
        else -> response()?.errorBody()?.string()?.let(::parseServerMessage) ?: "Lỗi máy chủ (${code()})"
    }
    is IOException -> "Không kết nối được máy chủ. Kiểm tra Wi-Fi và địa chỉ máy chủ."
    else -> message ?: "Đã có lỗi xảy ra"
}

fun Throwable.httpCode(): Int? = (this as? HttpException)?.code()

/** NestJS errors look like { statusCode, message, error }; validation errors put a list in message. */
fun parseServerMessage(json: String): String? = try {
    val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    val body = ApiClient.moshi.adapter<Map<String, Any?>>(type).fromJson(json)
    when (val message = body?.get("message")) {
        is String -> message
        is List<*> -> message.joinToString("\n")
        else -> null
    }
} catch (e: Exception) {
    null
}

/**
 * The web's `isRetryable` (api/client.ts): no answer at all, or 401, 408, 429, 502, 503, 504. The photo stays in the
 * queue and is sent again later; any other refusal is the server's final answer.
 */
fun isRetryableStatus(code: Int?): Boolean = code == null || code in RETRYABLE_CODES

private val RETRYABLE_CODES = setOf(401, 408, 429, 502, 503, 504)

/** HTTP status of a failed call; null when no answer came back (no network, timeout); 0 for any other failure. */
fun Throwable.statusOrNull(): Int? = when (this) {
    is HttpException -> code()
    is IOException -> null
    else -> 0
}
