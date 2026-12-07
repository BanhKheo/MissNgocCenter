package com.missngoc.mobile.testing

import com.missngoc.mobile.data.remote.AiPreviewDto
import com.missngoc.mobile.data.remote.AiResultDto
import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.AnswerKeyItemDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.ImportPreviewDto
import com.missngoc.mobile.data.remote.ImportSpecDto
import com.missngoc.mobile.data.remote.KeySaveResult
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.data.repository.AiAnswerSource
import com.missngoc.mobile.data.repository.AnswerKeySource
import com.missngoc.mobile.data.repository.ExportedFile
import com.missngoc.mobile.data.repository.ImportSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** A version whose questions are choices with [letters], 5 points each (AnswerKeyPanel.test.tsx's `key`). */
fun key(versionCode: String, vararg letters: String) =
    AnswerKeyGridDto(versionCode, letters.mapIndexed { i, l -> AnswerKeyItemDto(i + 1, "choice", listOf(l), 5.0) })

/** AnswerKeyPanel.test.tsx's exam: 2 questions, ABCD, out of 10. */
fun keyExam(count: Int = 2) = exam().copy(questionCount = count, options = "ABCD")

/** The answer keys of one exam in memory; a save or delete changes them as the server would. */
class FakeAnswerKeys(vararg keys: AnswerKeyGridDto) : AnswerKeySource {
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes

    var keys = keys.toList()
    val saves = mutableListOf<Pair<String, List<AnswerKeyItemDto>>>()
    val deletes = mutableListOf<String>()
    var result = KeySaveResult()
    var fail: Exception? = null
    var loads = 0

    override suspend fun keys(examId: String): List<AnswerKeyGridDto> {
        loads++
        fail?.let { throw it }
        return keys
    }

    override suspend fun save(examId: String, code: String, items: List<AnswerKeyItemDto>): KeySaveResult {
        fail?.let { throw it }
        saves += code to items
        keys = (keys.filter { it.versionCode != code } + AnswerKeyGridDto(code, items)).sortedBy { it.versionCode }
        changed()
        return result
    }

    override suspend fun delete(examId: String, code: String) {
        fail?.let { throw it }
        deletes += code
        keys = keys.filter { it.versionCode != code }
        changed()
    }

    /** Keys written elsewhere (AI, import). */
    fun changed() = _changes.update { it + 1 }
}

class FakeAi(private val exam: ExamDto = keyExam()) : AiAnswerSource {
    var preview = AiPreviewDto(mapOf("answers" to listOf(listOf("1", "A"))), AiResultDto(questionCount = 2))
    var result = KeySaveResult()
    var fail: Exception? = null
    val applied = mutableListOf<Map<String, Any?>>()
    val texts = mutableListOf<String>()
    val files = mutableListOf<PickedFile>()

    override suspend fun exam(examId: String) = exam
    override suspend fun prompt(examId: String) = "Bạn là trợ lý…"
    override suspend fun template(examId: String) = ExportedFile("/cache/exports/mau.xlsx", "Mẫu đáp án AI.xlsx")

    override suspend fun parseFile(examId: String, file: PickedFile): AiPreviewDto {
        fail?.let { throw it }
        files += file
        return preview
    }

    override suspend fun parseText(examId: String, text: String): AiPreviewDto {
        fail?.let { throw it }
        texts += text
        return preview
    }

    override suspend fun apply(examId: String, tables: Map<String, Any?>): KeySaveResult {
        fail?.let { throw it }
        applied += tables
        return result
    }
}

class FakeImport(var spec: ImportSpecDto = ImportSpecDto("students", "Học sinh", prompt = "Prompt")) : ImportSource {
    /** What each upload returns: the dry run, then the save. */
    var check = ImportPreviewDto(canSave = true)
    var saved = ImportPreviewDto(canSave = true, saved = true)
    var fail: Exception? = null
    val uploads = mutableListOf<Pair<PickedFile, Boolean>>()

    override suspend fun spec(type: String, targetId: String): ImportSpecDto = spec

    override suspend fun template(type: String, targetId: String) = ExportedFile("/cache/exports/mau.xlsx", "Mẫu - Học sinh.xlsx")

    override suspend fun upload(type: String, targetId: String, file: PickedFile, dryRun: Boolean): ImportPreviewDto {
        fail?.let { throw it }
        uploads += file to dryRun
        return if (dryRun) check else saved
    }
}
