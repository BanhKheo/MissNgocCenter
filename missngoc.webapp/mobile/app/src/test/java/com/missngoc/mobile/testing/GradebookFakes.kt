package com.missngoc.mobile.testing

import com.missngoc.mobile.data.remote.AttendanceCode
import com.missngoc.mobile.data.remote.CellStyleDto
import com.missngoc.mobile.data.remote.GbCellDto
import com.missngoc.mobile.data.remote.GbColumnDto
import com.missngoc.mobile.data.remote.GbRowDto
import com.missngoc.mobile.data.remote.GradebookDto
import com.missngoc.mobile.data.remote.HomeworkCode
import com.missngoc.mobile.data.remote.LowScoreDto
import com.missngoc.mobile.data.remote.QuestionStatDto
import com.missngoc.mobile.data.remote.QuestionStatsVersionDto
import com.missngoc.mobile.data.remote.ReportCellDto
import com.missngoc.mobile.data.remote.ReportColumnDto
import com.missngoc.mobile.data.remote.ReportDto
import com.missngoc.mobile.data.remote.ReportRowDto
import com.missngoc.mobile.data.remote.ReportSummaryDto
import com.missngoc.mobile.data.remote.TopWrongDto
import com.missngoc.mobile.data.repository.CodeItem
import com.missngoc.mobile.data.repository.ExportedFile
import com.missngoc.mobile.data.repository.GradebookSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.missngoc.mobile.feature.gradebook.patchCodes

private val WHITE = CellStyleDto("#FFFFFF", "#000000")

fun gbColumn(key: String, kind: String, title: String, subtitle: String? = null, extra: GbColumnDto.() -> GbColumnDto = { this }) =
    GbColumnDto(key, kind, title, subtitle, width = 10, header = WHITE).extra()

fun gbRow(key: String, name: String, cells: Map<String, GbCellDto> = emptyMap(), inClass: Boolean = true) =
    GbRowDto(key, key, inClass, mapOf("fullName" to GbCellDto(name)) + cells)

/**
 * The gradebook of the web's GradebookPage.test.tsx: An and Bình, session 01/09, a manual "Miệng" and an AI "Unit 1"
 * where An has 8. Plus a homework column and Châu, who left the class, so the phone's cases have something to skip.
 */
fun webGradebook() = GradebookDto(
    title = "Sổ điểm",
    subtitle = "Cả khoá · 2 học sinh",
    columns = listOf(
        gbColumn("fullName", "fullName", "Họ tên"),
        gbColumn("att:b1", "attendance", "01/09", "T3") { copy(sessionId = "b1") },
        gbColumn("hw:b1", "homework", "BT", "01/09") { copy(sessionId = "b1") },
        gbColumn("score:m", "score", "Miệng") { copy(examId = "m", gradingMode = "MANUAL", maxScore = 10.0, weight = 1.0) },
        gbColumn("score:a", "score", "Unit 1") { copy(examId = "a", gradingMode = "AI", maxScore = 10.0, weight = 1.0) },
        gbColumn("average", "average", "TB"),
    ),
    rows = listOf(
        gbRow("an", "An", mapOf("att:b1" to GbCellDto("X"), "score:a" to GbCellDto(8.0, submissionId = "sub1"))),
        gbRow("binh", "Bình", mapOf("att:b1" to GbCellDto(null))),
        gbRow("chau", "Châu", inClass = false),
    ),
    attendanceCodes = listOf(
        AttendanceCode("X", "Có mặt", present = true, fill = "#D9F7BE"),
        AttendanceCode("P", "Vắng có phép", present = false, fill = "#FFF1B8", font = "#874D00"),
    ),
    homeworkCodes = listOf(HomeworkCode("D", "Đã làm"), HomeworkCode("N", "Chưa làm", fill = "#FFCCC7")),
    lowScore = LowScoreDto(5.0, "#FFCCC7", "#A8071A"),
)

fun reportRow(key: String, name: String, status: String, score: Double?, submissionId: String? = "sub-$key", fill: String? = null) = ReportRowDto(
    key = key,
    studentId = key,
    submissionId = submissionId,
    status = status,
    style = fill?.let { CellStyleDto(fill = it) },
    cells = buildMap {
        put("fullName", ReportCellDto(name))
        put("score", ReportCellDto(score))
        if (score != null) put("correctCount", ReportCellDto(34.0)) else put("note", ReportCellDto("Vắng"))
        put("rank", ReportCellDto(if (score != null) 1.0 else null))
    },
)

fun sampleReport() = ReportDto(
    title = "Bảng điểm",
    subtitle = "Starters 3A · Unit 1",
    columns = listOf(ReportColumnDto("stt", "STT"), ReportColumnDto("fullName", "Họ tên"), ReportColumnDto("score", "Điểm")),
    rows = listOf(
        reportRow("an", "An", "GRADED", 8.5),
        reportRow("binh", "Bình", "NEEDS_REVIEW", 6.0, fill = "#FFF7CC"),
        reportRow("chau", "Châu", "ABSENT", null, submissionId = null),
    ),
    summary = ReportSummaryDto(total = 3, graded = 1, needsReview = 1, absent = 1, average = 7.25, max = 8.5, min = 6.0),
)

fun sampleStats() = listOf(
    QuestionStatsVersionDto(
        "A", 2,
        listOf(
            QuestionStatDto(1, correct = listOf("A"), answered = 2, correctRate = 1.0),
            QuestionStatDto(2, correct = listOf("B"), answered = 2, correctRate = 0.5, topWrong = TopWrongDto("C", 1)),
            QuestionStatDto(3, correct = listOf("C"), answered = 2, correctRate = 0.0, topWrong = TopWrongDto("D", 2)),
        ),
    ),
)

/**
 * The server of Sổ điểm and Bảng điểm, in memory. Writes are recorded and bump [changes], as the repository does;
 * [fail] makes the next call refuse with the server's words.
 */
class FakeGradebook(
    var gb: GradebookDto = webGradebook(),
    var report: ReportDto = sampleReport(),
    var stats: List<QuestionStatsVersionDto> = sampleStats(),
) : GradebookSource {
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes

    val loads = mutableListOf<Pair<String?, String?>>()
    val writes = mutableListOf<String>()
    val codes = mutableListOf<Triple<String, Boolean, List<CodeItem>>>()
    val scores = mutableListOf<Triple<String, Double?, Boolean>>()
    val files = mutableListOf<Pair<String?, String?>>()
    var fail: String? = null
    var reportLoads = 0
    var statsLoads = 0

    private fun failIfAsked() {
        // The server's own words, as toUserMessage gives them for a refusal
        fail?.let { fail = null; throw IllegalStateException(it) }
    }

    private fun write(what: String) {
        failIfAsked()
        writes += what
        _changes.value++
    }

    override suspend fun gradebook(classId: String, from: String?, to: String?): GradebookDto {
        loads += from to to
        failIfAsked()
        return gb
    }

    override suspend fun setCodes(sessionId: String, homework: Boolean, items: List<CodeItem>) {
        failIfAsked()
        codes += Triple(sessionId, homework, items)
        write("codes $sessionId")
        // The server now has the codes
        gb.columns.firstOrNull { it.sessionId == sessionId && it.kind == (if (homework) "homework" else "attendance") }?.let { gb = patchCodes(gb, it, items) }
    }

    override suspend fun setScore(examId: String, studentId: String, score: Double?, absent: Boolean) {
        failIfAsked()
        scores += Triple("$examId/$studentId", score, absent)
        write("score $examId/$studentId")
    }

    override suspend fun addSession(classId: String, date: String, note: String?) = write("addSession $date ${note.orEmpty()}".trim())

    override suspend fun deleteSession(id: String) = write("deleteSession $id")

    override suspend fun gradebookFile(classId: String, from: String?, to: String?): ExportedFile {
        failIfAsked()
        files += from to to
        return ExportedFile("/cache/exports/so-diem.xlsx", "Sổ điểm - Starters 3A.xlsx")
    }

    override suspend fun report(examId: String): ReportDto {
        reportLoads++
        failIfAsked()
        return report
    }

    override suspend fun reportFile(examId: String): ExportedFile {
        failIfAsked()
        return ExportedFile("/cache/exports/bang-diem.xlsx", "Bảng điểm - Starters 3A - Unit 1.xlsx")
    }

    override suspend fun stats(examId: String): List<QuestionStatsVersionDto> {
        statsLoads++
        failIfAsked()
        return stats
    }
}
