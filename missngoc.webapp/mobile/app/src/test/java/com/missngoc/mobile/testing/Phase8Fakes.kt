package com.missngoc.mobile.testing

import com.missngoc.mobile.data.remote.AiSettingsDto
import com.missngoc.mobile.data.remote.AiTestResultDto
import com.missngoc.mobile.data.remote.AiUsageDto
import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.AnswerKeyItemDto
import com.missngoc.mobile.data.remote.AttendanceCode
import com.missngoc.mobile.data.remote.AuditLogDto
import com.missngoc.mobile.data.remote.CategoryDto
import com.missngoc.mobile.data.remote.DslCompileResult
import com.missngoc.mobile.data.remote.DslDiagnostic
import com.missngoc.mobile.data.remote.DslJson
import com.missngoc.mobile.data.remote.DslSimulateResult
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.remote.HomeworkCode
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.remote.ReportTemplateDto
import com.missngoc.mobile.data.remote.ScoreBand
import com.missngoc.mobile.data.repository.AiAdminSource
import com.missngoc.mobile.data.repository.AuditSource
import com.missngoc.mobile.data.repository.ExamDslSource
import com.missngoc.mobile.data.repository.ExportedFile
import com.missngoc.mobile.data.repository.GradebookSettingsSource
import com.missngoc.mobile.data.repository.ReportTemplateSource
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.IOException

/** A compiler reply with one shared key of [questions] choice questions; [versions] adds coded keys instead. */
fun compiled(questions: Int = 2, versions: List<String> = listOf("_"), report: Boolean = true): DslCompileResult {
    val items = (1..questions).joinToString(",") { """{"q":$it,"kind":"choice","correct":["A"],"points":${10.0 / questions}}""" }
    val keys = versions.joinToString(",") { """"$it":{"items":[$items]}""" }
    val outputs = DslJson.parseToJsonElement(
        """{"exam":{"title":"Unit 5 Test","questionCount":$questions,"options":"ABCD","maxScore":10},"keys":{$keys}""" +
            (if (report) ""","report":{"title":"Bảng điểm","scoreBands":[]}""" else "") + ""","review":{"rules":[]}}""",
    ).jsonObject
    return DslCompileResult(ok = true, stage = "done", outputs = outputs)
}

fun syntaxError(): DslCompileResult = DslCompileResult(
    ok = false, stage = "syntax",
    diagnostics = listOf(DslDiagnostic("error", "syntax", "E100", "Không mong đợi 'optons'", 3, 3, 3, 9)),
)

/** The exam, its keys, the compiler and the writes of "Lưu vào bài kiểm tra", in memory. */
class FakeExamDsl(
    var exam: ExamDto = exam(),
    var keys: List<AnswerKeyGridDto> = listOf(AnswerKeyGridDto("", listOf(AnswerKeyItemDto(1, correct = listOf("A"))))),
    var saved: String? = null,
) : ExamDslSource {
    /** Every call, in order: "compile", "patch", "put _", "delete 101", "report", "source", "reload". */
    val calls = mutableListOf<String>()
    val compiled = mutableListOf<String>()
    var compileResult: (String) -> DslCompileResult = { if (it.contains("optons")) syntaxError() else compiled() }
    var compilerDown = false
    var failLoad: Exception? = null
    /** A write that is refused, by its name in [calls]. */
    var failOn: String? = null
    var sheets: JsonObject = DslJson.parseToJsonElement("""{"submissions":[{"studentName":"An","raw":{}},{"studentName":"Bình","raw":{}}]}""").jsonObject
    var simulated: DslSimulateResult = DslSimulateResult()
    var patched: JsonObject? = null

    override suspend fun exam(examId: String): ExamDto {
        failLoad?.let { throw it }
        return exam
    }

    override suspend fun keys(examId: String) = keys
    override suspend fun savedSource(examId: String) = saved

    override suspend fun compile(source: String): DslCompileResult {
        calls += "compile"
        compiled += source
        if (compilerDown) throw IOException("connect failed")
        return compileResult(source)
    }

    override suspend fun sheets(examId: String) = sheets
    override suspend fun simulate(source: String, sheets: JsonObject) = simulated

    private fun write(name: String) {
        calls += name
        if (failOn == name) throw IOException("refused")
    }

    override suspend fun patchExam(examId: String, body: JsonObject) {
        patched = body
        write("patch")
    }

    override suspend fun putKey(examId: String, code: String, body: JsonElement) = write("put $code")
    override suspend fun deleteKey(examId: String, code: String) = write("delete ${code.ifEmpty { "shared" }}")
    override suspend fun putReportTemplate(config: JsonElement) = write("report")

    override suspend fun putSource(examId: String, source: String) {
        write("source")
        saved = source
    }

    override suspend fun reloadAfterSave(examId: String) {
        calls += "reload"
    }

    override suspend fun exportSource(name: String, source: String) = ExportedFile("/cache/exports/$name", name, "text/plain")
}

fun aiUsage(month: String = "2026-12", percent: Int? = 40) = AiUsageDto(
    month = month, enabled = true, budgetUsd = 5.0, spentUsd = 2.0, percent = percent, calls = 10, chatQuestions = 4, activeUsers = 2,
)

class FakeAiAdmin : AiAdminSource {
    val months = mutableListOf<String?>()
    var settings = AiSettingsDto(enabled = true, monthlyBudgetUsd = 5.0, assistantEngine = "gemini", gradingEngine = "claude")
    val saves = mutableListOf<Pair<Boolean, Double>>()
    var failSave: Exception? = null
    var testResult: () -> AiTestResultDto = { AiTestResultDto(ok = true, engine = "gemini", model = "gemini-2.5-flash") }

    override suspend fun usage(month: String?): AiUsageDto {
        months += month
        return aiUsage(month ?: "2026-12")
    }

    override suspend fun settings() = settings

    override suspend fun saveSettings(enabled: Boolean, monthlyBudgetUsd: Double): AiSettingsDto {
        failSave?.let { throw it }
        saves += enabled to monthlyBudgetUsd
        settings = settings.copy(enabled = enabled, monthlyBudgetUsd = monthlyBudgetUsd)
        return settings
    }

    override suspend fun test() = testResult()
}

fun sampleReportTemplate() = ReportTemplateDto(
    title = "Bảng điểm {className}",
    columns = listOf("stt", "fullName", "score"),
    scoreBands = listOf(ScoreBand(8.0, "Giỏi", "#C6EFCE", "#006100"), ScoreBand(5.0, "Khá"), ScoreBand(0.0, "Yếu")),
)

class FakeReportTemplate : ReportTemplateSource {
    var config = sampleReportTemplate()
    val saves = mutableListOf<ReportTemplateDto>()

    override suspend fun reportTemplate() = config

    override suspend fun saveReportTemplate(config: ReportTemplateDto) {
        saves += config
        this.config = config
    }
}

fun sampleGradebookTemplate() = GradebookTemplateDto(
    title = "Sổ điểm {className}",
    attendanceCodes = listOf(AttendanceCode("C", "Có mặt", true), AttendanceCode("V", "Vắng")),
    homeworkCodes = listOf(HomeworkCode("D", "Đủ")),
)

class FakeGradebookSettings : GradebookSettingsSource {
    var categories = mutableListOf(CategoryDto("k1", "Kiểm tra 15 phút", 1.0, 1), CategoryDto("k2", "Giữa kỳ", 2.0, 2, examCount = 3))
    var template = sampleGradebookTemplate()
    val calls = mutableListOf<String>()
    val created = mutableListOf<Triple<String, Double, Int>>()
    val updates = mutableListOf<Pair<String, Map<String, Any?>>>()
    val templateSaves = mutableListOf<GradebookTemplateDto>()
    var failUpdate: Exception? = null

    override suspend fun categories(): List<CategoryDto> {
        calls += "categories"
        return categories.toList()
    }

    override suspend fun createCategory(name: String, weight: Double, sortOrder: Int) {
        created += Triple(name, weight, sortOrder)
        categories += CategoryDto("k${categories.size + 1}", name, weight, sortOrder)
    }

    override suspend fun updateCategory(id: String, fields: Map<String, Any?>) {
        failUpdate?.let { throw it }
        updates += id to fields
    }

    override suspend fun deleteCategory(id: String) {
        calls += "delete $id"
        categories.removeAll { it.id == id }
    }

    override suspend fun gradebookTemplate() = template

    override suspend fun saveGradebookTemplate(config: GradebookTemplateDto) {
        templateSaves += config
        template = config
    }
}

fun auditRow(id: String, action: String = "answer-key.save") = AuditLogDto(id = id, action = action, entity = "exam", entityId = "e1234567890", at = "2026-12-08T02:03:04.000Z")

class FakeAudit(private val rows: List<AuditLogDto> = (1..120).map { auditRow("a$it") }) : AuditSource {
    val queries = mutableListOf<Pair<String, Int>>()

    override suspend fun auditLogs(keyword: String, page: Int): Paged<AuditLogDto> {
        queries += keyword to page
        val match = rows.filter { keyword.isEmpty() || it.action.contains(keyword) }
        return Paged(match.drop((page - 1) * 50).take(50), match.size, page, 50)
    }
}
