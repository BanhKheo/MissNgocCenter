package com.missngoc.mobile.data.repository

import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.DslApi
import com.missngoc.mobile.data.remote.DslCompileResult
import com.missngoc.mobile.data.remote.DslJson
import com.missngoc.mobile.data.remote.DslSimulateResult
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.SavedDsl
import com.missngoc.mobile.data.remote.apiData
import com.missngoc.mobile.data.remote.dslCompileBody
import com.missngoc.mobile.data.remote.dslSimulateBody
import com.missngoc.mobile.data.remote.jsonElementBody
import com.missngoc.mobile.data.remote.requireData
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File

/**
 * Soạn đề bằng ExamDSL (web: ExamDslPage.tsx, DslPanels.tsx). The writes are separate steps so the screen runs them
 * in the web's order and stops at the first refusal; [reloadAfterSave] then refreshes the exam, its keys, Sổ điểm and
 * the class, as after "Lưu đáp án".
 */
interface ExamDslSource {
    suspend fun exam(examId: String): ExamDto
    suspend fun keys(examId: String): List<AnswerKeyGridDto>
    /** The source saved on the exam; null when never edited in ExamDSL. */
    suspend fun savedSource(examId: String): String?

    /** Throws when the compiler cannot be reached. */
    suspend fun compile(source: String): DslCompileResult
    /** { submissions: [{ studentName, raw }] }, as the API returns it. */
    suspend fun sheets(examId: String): JsonObject
    suspend fun simulate(source: String, sheets: JsonObject): DslSimulateResult

    suspend fun patchExam(examId: String, body: JsonObject)
    /** [code]: "_" for the shared version. */
    suspend fun putKey(examId: String, code: String, body: JsonElement)
    /** [code]: "" for the shared version. */
    suspend fun deleteKey(examId: String, code: String)
    /** The compiler's report block, as the template's { config }. */
    suspend fun putReportTemplate(config: JsonElement)
    suspend fun putSource(examId: String, source: String)
    suspend fun reloadAfterSave(examId: String)

    /** "Tải file .exam". */
    suspend fun exportSource(name: String, source: String): ExportedFile
}

class ExamDslRepository(
    private val api: MissNgocApi,
    private val dsl: DslApi,
    private val exams: ExamRepository,
    private val answerKeys: AnswerKeyRepository,
    private val cacheDir: File,
) : ExamDslSource {
    override suspend fun exam(examId: String): ExamDto = exams.exam(examId)

    override suspend fun keys(examId: String): List<AnswerKeyGridDto> = api.answerKeys(examId).requireData()

    override suspend fun savedSource(examId: String): String? = api.examDsl(examId).apiData(SavedDsl.serializer()).source

    override suspend fun compile(source: String): DslCompileResult =
        dsl.compile(dslCompileBody(source)).use { DslJson.decodeFromString(DslCompileResult.serializer(), it.string()) }

    override suspend fun sheets(examId: String): JsonObject = api.examDslSheets(examId).apiData() as? JsonObject ?: JsonObject(emptyMap())

    override suspend fun simulate(source: String, sheets: JsonObject): DslSimulateResult =
        dsl.simulate(dslSimulateBody(source, sheets)).use { DslJson.decodeFromString(DslSimulateResult.serializer(), it.string()) }

    override suspend fun patchExam(examId: String, body: JsonObject) {
        api.patchExamRaw(examId, jsonElementBody(body)).close()
    }

    override suspend fun putKey(examId: String, code: String, body: JsonElement) {
        api.putAnswerKey(examId, code, jsonElementBody(body))
    }

    override suspend fun deleteKey(examId: String, code: String) {
        api.deleteAnswerKey(examId, code.ifEmpty { "_" }).orFail()
    }

    override suspend fun putReportTemplate(config: JsonElement) {
        api.putReportTemplateRaw(jsonElementBody(buildJsonObject { put("config", config) })).close()
    }

    override suspend fun putSource(examId: String, source: String) {
        api.putExamDsl(examId, jsonElementBody(buildJsonObject { put("source", source) })).close()
    }

    override suspend fun reloadAfterSave(examId: String) {
        runCatching { exams.exam(examId) } // the exam kept for Chụp bài
        answerKeys.notifyChanged() // Bài kiểm tra, Đáp án, Thống kê câu sai, Sổ điểm and the class reload
    }

    override suspend fun exportSource(name: String, source: String): ExportedFile = exportText(cacheDir, name, source, "text/plain")
}
