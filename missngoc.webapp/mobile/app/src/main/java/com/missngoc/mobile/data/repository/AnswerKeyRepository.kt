package com.missngoc.mobile.data.repository

import android.content.ContentResolver
import com.missngoc.mobile.data.remote.AiPreviewDto
import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.AnswerKeyItemDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.ImportPreviewDto
import com.missngoc.mobile.data.remote.ImportSpecDto
import com.missngoc.mobile.data.remote.KeySaveResult
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.data.remote.filePart
import com.missngoc.mobile.data.remote.jsonBody
import com.missngoc.mobile.data.remote.requireData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

/**
 * Đáp án (web: AnswerKeyPanel.tsx); an interface so its ViewModel can be tested without a server. [changes] goes up
 * after every write here, by AI or by import, so Bài kiểm tra, Thống kê câu sai and Đáp án reload.
 */
interface AnswerKeySource {
    val changes: StateFlow<Int>

    suspend fun keys(examId: String): List<AnswerKeyGridDto>
    /** [code]: the version, "" for "Mã đề chung". */
    suspend fun save(examId: String, code: String, items: List<AnswerKeyItemDto>): KeySaveResult
    suspend fun delete(examId: String, code: String)
}

/** Soạn đáp án bằng AI (web: AiAnswerModal.tsx). */
interface AiAnswerSource {
    suspend fun exam(examId: String): ExamDto
    suspend fun prompt(examId: String): String
    suspend fun template(examId: String): ExportedFile
    suspend fun parseFile(examId: String, file: PickedFile): AiPreviewDto
    suspend fun parseText(examId: String, text: String): AiPreviewDto
    suspend fun apply(examId: String, tables: Map<String, Any?>): KeySaveResult
}

/** Nhập từ Excel (web: ImportModal.tsx), for students of a class and answer keys of an exam. */
interface ImportSource {
    /** [type]: "students" with a class id, "answer-keys" with an exam id. */
    suspend fun spec(type: String, targetId: String): ImportSpecDto
    suspend fun template(type: String, targetId: String): ExportedFile
    /** [dryRun] only checks; otherwise saves when every row is valid. A save reloads the screens showing that data. */
    suspend fun upload(type: String, targetId: String, file: PickedFile, dryRun: Boolean): ImportPreviewDto
}

class AnswerKeyRepository(
    private val api: MissNgocApi,
    private val classroom: ClassroomRepository,
    private val exams: ExamRepository,
    private val resolver: ContentResolver,
    private val cacheDir: File,
) : AnswerKeySource, AiAnswerSource, ImportSource {
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes.asStateFlow()

    /** Keys changed elsewhere (Soạn đề bằng ExamDSL): the same screens reload. */
    fun notifyChanged() = changed()

    /** Keys changed: scores were recomputed, so the gradebook and class screens reload too. */
    private fun changed() {
        _changes.update { it + 1 }
        classroom.changed()
    }

    override suspend fun keys(examId: String): List<AnswerKeyGridDto> = api.answerKeys(examId).requireData()

    override suspend fun save(examId: String, code: String, items: List<AnswerKeyItemDto>): KeySaveResult {
        val body = mapOf(
            "items" to items.map { item ->
                buildMap<String, Any?> {
                    put("q", item.q)
                    put("kind", item.kind)
                    put("correct", item.correct)
                    // Left out when unknown, so the server uses its default share of the score
                    item.points?.let { put("points", it) }
                }
            },
        )
        return api.putAnswerKey(examId, code.ifEmpty { DEFAULT_VERSION_URL }, jsonBody(body)).requireData().also { changed() }
    }

    override suspend fun delete(examId: String, code: String) {
        api.deleteAnswerKey(examId, code.ifEmpty { DEFAULT_VERSION_URL }).orFail()
        changed()
    }

    override suspend fun exam(examId: String): ExamDto = exams.exam(examId)

    override suspend fun prompt(examId: String): String = api.aiPrompt(examId).requireData().prompt

    override suspend fun template(examId: String): ExportedFile = saveExport(cacheDir, api.aiTemplate(examId), "Mau dap an AI.xlsx")

    override suspend fun parseFile(examId: String, file: PickedFile): AiPreviewDto =
        api.aiParseFile(examId, filePart(resolver, file)).requireData()

    override suspend fun parseText(examId: String, text: String): AiPreviewDto =
        api.aiParseText(examId, jsonBody(mapOf("text" to text))).requireData()

    override suspend fun apply(examId: String, tables: Map<String, Any?>): KeySaveResult =
        api.aiApply(examId, jsonBody(mapOf("tables" to tables))).requireData().also { changed() }

    override suspend fun spec(type: String, targetId: String): ImportSpecDto {
        val (classId, examId) = targets(type, targetId)
        return api.importSpec(type, classId, examId).requireData()
    }

    override suspend fun template(type: String, targetId: String): ExportedFile {
        val (classId, examId) = targets(type, targetId)
        return saveExport(cacheDir, api.importTemplate(type, classId, examId), "mau.xlsx")
    }

    override suspend fun upload(type: String, targetId: String, file: PickedFile, dryRun: Boolean): ImportPreviewDto {
        val part = filePart(resolver, file)
        val preview = if (type == STUDENTS) {
            api.importStudents(targetId, dryRun, part).requireData()
        } else {
            api.importAnswerKeys(targetId, dryRun, part).requireData()
        }
        if (preview.saved) {
            if (type == STUDENTS) classroom.changed() else changed()
        }
        return preview
    }

    /** classId for students, examId for answer keys. */
    private fun targets(type: String, targetId: String): Pair<String?, String?> =
        if (type == STUDENTS) targetId to null else null to targetId

    private companion object {
        const val STUDENTS = "students"
        const val DEFAULT_VERSION_URL = "_"
    }
}
