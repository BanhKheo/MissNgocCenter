package com.missngoc.mobile.data.remote

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.ResponseBody

/**
 * Replies whose parts must stay raw JSON (the ExamDSL sheets, before and after of Nhật ký thao tác): Moshi would turn
 * every number into a Double ("20.0"). Read with kotlinx serialization instead.
 */
fun ResponseBody.apiData(): JsonElement = use { body ->
    DslJson.parseToJsonElement(body.string()).jsonObject["data"] ?: JsonNull
}

fun <T> ResponseBody.apiData(serializer: KSerializer<T>): T = DslJson.decodeFromJsonElement(serializer, apiData())

@Serializable
data class SavedDsl(val source: String? = null)

@Serializable
data class AuditActor(val id: String = "", val username: String = "", val fullName: String = "")

/** A row of GET audit-logs (web: AuditLogRow). [before] and [after] are whatever the server stored. */
@Serializable
data class AuditLogDto(
    val id: String,
    val action: String = "",
    val entity: String = "",
    val entityId: String? = null,
    val before: JsonElement? = null,
    val after: JsonElement? = null,
    val at: String = "",
    val actor: AuditActor? = null,
)

@Serializable
data class AuditPageDto(val items: List<AuditLogDto> = emptyList(), val total: Int = 0, val page: Int = 1, val pageSize: Int = 50)

/** { trước, sau } with two-space indent, as the web's JSON.stringify({ trước: r.before, sau: r.after }, null, 2). */
fun auditDetail(row: AuditLogDto): String =
    PrettyJson.encodeToString(JsonElement.serializer(), JsonObject(mapOf("trước" to (row.before ?: JsonNull), "sau" to (row.after ?: JsonNull))))
