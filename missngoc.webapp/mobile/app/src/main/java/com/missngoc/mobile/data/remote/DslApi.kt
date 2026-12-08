package com.missngoc.mobile.data.remote

import com.missngoc.mobile.BuildConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

/**
 * The ExamDSL compiler (missngoc.dsl, a Python service), not the NestJS API: no { status, data } wrapper and no
 * sign-in (web: api/dsl.ts). The base URL is BuildConfig.DSL_URL and ends with /api/. Bodies stay raw JSON
 * ([JsonElement]) so the outputs go to the API exactly as the compiler wrote them, numbers included.
 */
interface DslApi {
    /** { source } */
    @POST("compile")
    suspend fun compile(@Body body: RequestBody): ResponseBody

    /** { source, data, mask: false }: grades and runs the review rules, writes nothing. */
    @POST("simulate")
    suspend fun simulate(@Body body: RequestBody): ResponseBody
}

object DslClient {
    /** Its own client: no token, no sign-out on 401, and the web's 20 s timeout. */
    fun create(baseUrl: String = BuildConfig.DSL_URL): DslApi {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder().baseUrl(baseUrl).client(client).build().create(DslApi::class.java)
    }
}

/** Reads the compiler's replies; unknown fields (tokens, AST) are skipped. */
val DslJson = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }

/** For the "JSON gửi app" tab and Nhật ký thao tác: two-space indent, as JSON.stringify(…, null, 2). */
val PrettyJson = Json { prettyPrint = true; prettyPrintIndent = "  " }

fun dslCompileBody(source: String): RequestBody =
    buildJsonObject { put("source", source) }.toString().toRequestBody(JSON_MEDIA)

fun dslSimulateBody(source: String, data: JsonElement): RequestBody =
    buildJsonObject {
        put("source", source)
        put("data", data)
        put("mask", false)
    }.toString().toRequestBody(JSON_MEDIA)

fun jsonElementBody(element: JsonElement): RequestBody = element.toString().toRequestBody(JSON_MEDIA)

private val JSON_MEDIA = "application/json".toMediaType()

@Serializable
data class DslDiagnostic(
    val severity: String = "error", // error | warning
    val phase: String = "",
    val code: String = "",
    val message: String = "",
    val line: Int = 1,
    val column: Int = 1,
    @SerialName("end_line") val endLine: Int = 1,
    @SerialName("end_column") val endColumn: Int = 1,
) {
    val isError: Boolean get() = severity == "error"
}

@Serializable
data class DslKeyItem(val q: Int, val kind: String = "choice", val correct: List<String> = emptyList(), val points: Double = 0.0)

@Serializable
data class DslBand(val min: Double = 0.0, val label: String = "", val fill: String = "", val font: String = "")

@Serializable
data class DslSection(val name: String, val kind: String = "choice", val questions: Int = 0, val points: Double = 0.0, val perQuestion: Double = 0.0)

@Serializable
data class DslRule(val message: String? = null, val scope: String = "answer", val `when`: String = "")

@Serializable
data class DslPreview(
    val title: String = "",
    val questions: Int = 0,
    val options: String = "",
    val max: Double = 0.0,
    val versions: List<String> = emptyList(),
    val totalPoints: Double = 0.0,
    val sections: List<DslSection> = emptyList(),
    val bands: List<DslBand> = emptyList(),
    val rules: List<DslRule> = emptyList(),
    val defaultReview: Boolean = false,
)

/** POST compile. [outputs] stays raw: exam, keys (version → { items }, "_" for the shared one), report, review. */
@Serializable
data class DslCompileResult(
    val ok: Boolean = false,
    val stage: String = "",
    val diagnostics: List<DslDiagnostic> = emptyList(),
    val outputs: JsonObject? = null,
    val preview: DslPreview? = null,
)

@Serializable
data class DslRuleCount(val flags: Int = 0, val submissions: Int = 0)

@Serializable
data class DslSimSummary(
    val submissions: Int = 0,
    val needsReview: Int = 0,
    val needsReviewPercent: Double = 0.0,
    val perRule: Map<String, DslRuleCount> = emptyMap(),
    val uncertainNotFlagged: Int = 0,
    val averageScore: Double? = null,
)

@Serializable
data class DslFlag(val rule: String, val q: Int? = null)

@Serializable
data class DslSimRow(
    val student: String,
    val version: String? = null,
    val score: Double? = null,
    val band: String? = null,
    val status: String = "GRADED", // GRADED | NEEDS_REVIEW
    val flags: List<DslFlag> = emptyList(),
)

/** POST simulate. */
@Serializable
data class DslSimulateResult(val summary: DslSimSummary = DslSimSummary(), val results: List<DslSimRow> = emptyList())

/** GET exams/{id}/dsl/sheets: the AI's latest reading of each graded paper, sent to simulate as is. */
@Serializable
data class DslSheets(val submissions: List<JsonElement> = emptyList())
