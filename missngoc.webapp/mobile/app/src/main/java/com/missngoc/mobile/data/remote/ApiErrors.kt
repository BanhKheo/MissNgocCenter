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
