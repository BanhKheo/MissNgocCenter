package com.missngoc.mobile.data.repository

import com.missngoc.mobile.data.remote.XLSX_MIME
import com.missngoc.mobile.data.remote.GradebookDto
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.QuestionStatsVersionDto
import com.missngoc.mobile.data.remote.ReportDto
import com.missngoc.mobile.data.remote.fileNameFrom
import com.missngoc.mobile.data.remote.jsonBody
import com.missngoc.mobile.data.remote.requireData
import com.missngoc.mobile.data.remote.safeCacheName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.File

/** An Excel file from the server, in the app's cache, waiting for the "save to" picker; [name] is the server's. */
data class ExportedFile(val path: String, val name: String, val mime: String = XLSX_MIME) : java.io.Serializable

/** One student's code in a session: null clears it. */
data class CodeItem(val studentId: String, val value: String?)

/**
 * What Sổ điểm, Bảng điểm and Thống kê câu sai need from the server; an interface so their ViewModels can be tested
 * without one. [changes] is the classroom's: a write here reloads Lớp and Buổi học, and a write there (an exam added
 * from Sổ điểm) reloads Sổ điểm.
 */
interface GradebookSource {
    val changes: StateFlow<Int>

    suspend fun gradebook(classId: String, from: String?, to: String?): GradebookDto
    /** [homework]: the homework code; otherwise the attendance code. Only that field is sent, so the other stays. */
    suspend fun setCodes(sessionId: String, homework: Boolean, items: List<CodeItem>)
    /** A manual score; null clears it. [absent]: "Vắng". */
    suspend fun setScore(examId: String, studentId: String, score: Double?, absent: Boolean = false)
    suspend fun addSession(classId: String, date: String, note: String?)
    suspend fun deleteSession(id: String)
    suspend fun gradebookFile(classId: String, from: String?, to: String?): ExportedFile

    suspend fun report(examId: String): ReportDto
    suspend fun reportFile(examId: String): ExportedFile
    suspend fun stats(examId: String): List<QuestionStatsVersionDto>
}

class GradebookRepository(
    private val api: MissNgocApi,
    private val classroom: ClassroomRepository,
    private val cacheDir: File,
) : GradebookSource {
    override val changes: StateFlow<Int> = classroom.changes

    override suspend fun gradebook(classId: String, from: String?, to: String?): GradebookDto = api.gradebook(classId, from, to).requireData()

    override suspend fun setCodes(sessionId: String, homework: Boolean, items: List<CodeItem>) {
        val field = if (homework) "homework" else "status"
        val body = mapOf("items" to items.map { mapOf("studentId" to it.studentId, field to it.value) })
        api.setAttendance(sessionId, jsonBody(body)).orFail()
        classroom.changed()
    }

    override suspend fun setScore(examId: String, studentId: String, score: Double?, absent: Boolean) {
        val body = buildMap<String, Any?> {
            put("score", score)
            if (absent) put("absent", true)
        }
        api.setScore(examId, studentId, jsonBody(body)).orFail()
        classroom.changed()
    }

    override suspend fun addSession(classId: String, date: String, note: String?) = classroom.addSession(classId, date, note)

    override suspend fun deleteSession(id: String) = classroom.deleteSession(id)

    override suspend fun gradebookFile(classId: String, from: String?, to: String?): ExportedFile =
        save(api.gradebookFile(classId, from, to), "so-diem.xlsx")

    override suspend fun report(examId: String): ReportDto = api.report(examId).requireData()

    override suspend fun reportFile(examId: String): ExportedFile = save(api.reportFile(examId), "bang-diem.xlsx")

    override suspend fun stats(examId: String): List<QuestionStatsVersionDto> = api.stats(examId).requireData()

    private suspend fun save(response: Response<ResponseBody>, fallback: String): ExportedFile = saveExport(cacheDir, response, fallback)

    companion object {
        /** Matches `cache-path name="exports"` in res/xml/file_paths.xml. */
        const val EXPORTS = "exports"
    }
}

/**
 * Streams a downloaded file straight to `cache/exports`, never holding it in memory, under the server's name. Only the
 * last export is kept, so "Chia sẻ" can still send it after it was saved. Also used for the import templates.
 */
suspend fun saveExport(cacheDir: File, response: Response<ResponseBody>, fallback: String): ExportedFile = withContext(Dispatchers.IO) {
    if (!response.isSuccessful) throw HttpException(response)
    val body = response.body() ?: throw IllegalStateException("Máy chủ không trả dữ liệu")
    val name = fileNameFrom(response.headers()["Content-Disposition"]) ?: fallback
    val dir = File(cacheDir, GradebookRepository.EXPORTS).apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, safeCacheName(name))
    body.use { b -> b.byteStream().use { input -> file.outputStream().use { input.copyTo(it) } } }
    ExportedFile(file.path, name)
}

/** A text file made on the phone ("Tải file .exam"), kept in the same cache folder as the exports. */
suspend fun exportText(cacheDir: File, name: String, text: String, mime: String): ExportedFile = withContext(Dispatchers.IO) {
    val dir = File(cacheDir, GradebookRepository.EXPORTS).apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, safeCacheName(name))
    file.writeText(text, Charsets.UTF_8)
    ExportedFile(file.path, name, mime)
}

internal fun Response<Unit>.orFail() {
    if (!isSuccessful) throw HttpException(this)
}
