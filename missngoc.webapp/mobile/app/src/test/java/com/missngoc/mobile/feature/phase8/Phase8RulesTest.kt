package com.missngoc.mobile.feature.phase8

import com.missngoc.mobile.data.remote.AiTestResultDto
import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.ApiClient
import com.missngoc.mobile.data.remote.AuditActor
import com.missngoc.mobile.data.remote.DslDiagnostic
import com.missngoc.mobile.data.remote.DslFlag
import com.missngoc.mobile.data.remote.DslJson
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.ScoreBand
import com.missngoc.mobile.data.remote.auditDetail
import com.missngoc.mobile.feature.dsl.DSL_KEYWORDS
import com.missngoc.mobile.feature.dsl.DslStatus
import com.missngoc.mobile.feature.dsl.Mark
import com.missngoc.mobile.feature.dsl.SaveNote
import com.missngoc.mobile.feature.dsl.Token
import com.missngoc.mobile.feature.dsl.TokenKind
import com.missngoc.mobile.feature.dsl.buildDslPrompt
import com.missngoc.mobile.feature.dsl.diagnosticMarks
import com.missngoc.mobile.feature.dsl.dslFmt
import com.missngoc.mobile.feature.dsl.dslQuote
import com.missngoc.mobile.feature.dsl.dslRanges
import com.missngoc.mobile.feature.dsl.dslStatus
import com.missngoc.mobile.feature.dsl.emptyExamSource
import com.missngoc.mobile.feature.dsl.examFileName
import com.missngoc.mobile.feature.dsl.flagSummary
import com.missngoc.mobile.feature.dsl.initialSource
import com.missngoc.mobile.feature.dsl.jsNumber
import com.missngoc.mobile.feature.dsl.planDslSave
import com.missngoc.mobile.feature.dsl.problemSelection
import com.missngoc.mobile.feature.dsl.removedLabel
import com.missngoc.mobile.feature.dsl.sourceFromApp
import com.missngoc.mobile.feature.dsl.tokenize
import com.missngoc.mobile.feature.settings.ACTION_LABEL
import com.missngoc.mobile.feature.settings.TestTone
import com.missngoc.mobile.feature.settings.actionLabel
import com.missngoc.mobile.feature.settings.actorLabel
import com.missngoc.mobile.feature.settings.bandFor
import com.missngoc.mobile.feature.settings.budgetFill
import com.missngoc.mobile.feature.settings.budgetText
import com.missngoc.mobile.feature.settings.dayFill
import com.missngoc.mobile.feature.settings.dmShort
import com.missngoc.mobile.feature.settings.engineLabel
import com.missngoc.mobile.feature.settings.entityLabel
import com.missngoc.mobile.feature.settings.formatUsd
import com.missngoc.mobile.feature.settings.maxDayCost
import com.missngoc.mobile.feature.settings.monthKey
import com.missngoc.mobile.feature.settings.overBudget
import com.missngoc.mobile.feature.settings.parseBudget
import com.missngoc.mobile.feature.settings.sampleTitle
import com.missngoc.mobile.feature.settings.sortBands
import com.missngoc.mobile.feature.settings.testMessage
import com.missngoc.mobile.feature.settings.toggleColumn
import com.missngoc.mobile.testing.auditRow
import com.missngoc.mobile.testing.compiled
import com.missngoc.mobile.testing.exam
import com.squareup.moshi.Types
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.Instant

/**
 * Phase 8 rules. The .exam sources are checked against outputs of the web's own dslSource.ts
 * (test/resources/dsl/dsl-source-gold.json, made with `npx tsx` from apps/web).
 */
class Phase8RulesTest {
    private val gold: JsonObject by lazy {
        val text = javaClass.getResource("/dsl/dsl-source-gold.json")!!.readText()
        DslJson.parseToJsonElement(text).jsonObject
    }

    private fun webFile(path: String): File? = File("../../$path").takeIf { it.exists() }

    // ───── dslSource.ts ─────

    @Test
    fun `sourceFromApp matches the web for every gold case`() {
        val examAdapter = ApiClient.moshi.adapter(ExamDto::class.java)
        val keysAdapter = ApiClient.moshi.adapter<List<AnswerKeyGridDto>>(Types.newParameterizedType(List::class.java, AnswerKeyGridDto::class.java))
        val cases = gold["cases"]!!.jsonArray
        assertEquals(5, cases.size)
        for (c in cases) {
            val o = c.jsonObject
            val exam = examAdapter.fromJson(o["exam"].toString())!!
            val keys = keysAdapter.fromJson(o["keys"].toString())!!
            assertEquals(o["name"]!!.jsonPrimitive.content, o["source"]!!.jsonPrimitive.content, sourceFromApp(exam, keys))
        }
    }

    @Test
    fun `empty source and prompt match the web`() {
        for (c in gold["empty"]!!.jsonArray) {
            val o = c.jsonObject
            assertEquals(o["source"]!!.jsonPrimitive.content, emptyExamSource(o["title"]!!.jsonPrimitive.content, o["max"]!!.jsonPrimitive.content.toDouble()))
        }
        val p = gold["prompt"]!!.jsonArray.single().jsonObject
        assertEquals(p["source"]!!.jsonPrimitive.content, buildDslPrompt(p["title"]!!.jsonPrimitive.content, p["max"]!!.jsonPrimitive.content.toDouble()))
    }

    @Test
    fun `saved source wins, then the app's keys, then the starting file`() {
        val keys = listOf(AnswerKeyGridDto("", listOf(com.missngoc.mobile.data.remote.AnswerKeyItemDto(1, correct = listOf("A")))))
        assertEquals("exam \"x\" {}", initialSource("exam \"x\" {}", exam(), keys))
        assertTrue(initialSource(null, exam(), keys).startsWith("// Tạo từ thông tin"))
        assertEquals(emptyExamSource("Unit 5 Test", 10.0), initialSource(null, exam(), emptyList()))
        // As the web's `??`: an empty saved source is still the saved source
        assertEquals("", initialSource("", exam(), keys))
    }

    @Test
    fun `quotes, numbers and ranges as JavaScript writes them`() {
        assertEquals("\"a \\\"b\\\" \\\\ c\"", dslQuote("a \"b\" \\ c"))
        assertEquals("10", jsNumber(10.0))
        assertEquals("2.5", jsNumber(2.5))
        assertEquals("0.1", jsNumber(0.1))
        assertEquals("5-8, 18", dslRanges(listOf(18, 5, 6, 7, 8, 6)))
        assertEquals("1", dslRanges(listOf(1)))
        assertEquals("", dslRanges(emptyList()))
        assertEquals("0,375", dslFmt(0.375))
        assertEquals("2,333", dslFmt(7.0 / 3))
        assertEquals("10", dslFmt(10.0))
    }

    // ───── DslEditor.tsx ─────

    @Test
    fun `keywords are the web's`() {
        val editor = webFile("apps/web/src/components/DslEditor.tsx")
        assumeTrue("web sources not checked out", editor != null)
        val words = Regex("""\('([a-z ]+) '\s*\+\s*'([a-z ]+)'""").find(editor!!.readText())!!.groupValues.drop(1).joinToString(" ")
        assertEquals(words.split(" ").filter { it.isNotEmpty() }.toSet(), DSL_KEYWORDS)
    }

    @Test
    fun `tokenize colors keywords, numbers, letters, strings, colors, comments and operators`() {
        assertEquals(
            listOf(Token(2, 5, TokenKind.Keyword), Token(6, 9, TokenKind.Number), Token(10, 11, TokenKind.Operator)),
            tokenize("  key 101 {"),
        )
        assertEquals(
            listOf(
                Token(4, 8, TokenKind.Number), Token(8, 9, TokenKind.Operator), Token(9, 11, TokenKind.Number),
                Token(12, 13, TokenKind.Letter), Token(14, 15, TokenKind.Letter), Token(15, 16, TokenKind.Operator), Token(16, 17, TokenKind.Letter),
            ),
            tokenize("    1.51-10 B A/C"),
        )
        val flag = tokenize("""  flag "AI không chắc" when answer.status in [unclear] // x""")
        assertEquals(TokenKind.Keyword, flag[0].kind)
        assertEquals(Token(7, 22, TokenKind.Str), flag[1])
        assertEquals(TokenKind.Keyword, flag[2].kind) // when
        assertTrue(flag.none { it.kind == TokenKind.Letter })
        assertEquals(TokenKind.Comment, flag.last().kind)
        assertEquals(Token(7, 14, TokenKind.Color), tokenize("  fill #C6EFCE").last())
        // An unclosed string runs to the end of the line, as on the web
        assertEquals(listOf(Token(0, 4, TokenKind.Str)), tokenize("\"abc"))
        // F is not an option letter; plain words get no color
        assertTrue(tokenize("F unclear").isEmpty())
    }

    @Test
    fun `marks and the problem's selection follow the web's goTo`() {
        val source = "exam \"x\" {\n  questions 4\n  optons A B\n}"
        val d = DslDiagnostic("error", "syntax", "E100", "Không mong đợi 'optons'", 3, 3, 3, 9)
        val lines = source.split("\n")
        assertEquals(mapOf(3 to listOf(Mark(2, 8, true))), diagnosticMarks(listOf(d), lines))
        val across = d.copy(severity = "warning", endLine = 4, endColumn = 2)
        assertEquals(listOf(Mark(2, 12, false)), diagnosticMarks(listOf(across), lines)[3])
        val sel = problemSelection(source, d)
        assertEquals("optons", source.substring(sel.first, sel.last))
        assertEquals(1, problemSelection(source, across).let { it.last - it.first })
    }

    @Test
    fun `status tag`() {
        assertEquals(DslStatus.Checking, dslStatus(null))
        assertEquals(DslStatus.Valid, dslStatus(emptyList()))
        val warn = DslDiagnostic(severity = "warning")
        assertEquals(DslStatus.Warnings(2), dslStatus(listOf(warn, warn)))
        assertEquals(DslStatus.Errors(1), dslStatus(listOf(warn, DslDiagnostic(severity = "error"))))
    }

    // ───── ExamDslPage.tsx: saving ─────

    @Test
    fun `save plan keeps the web's order and notes`() {
        val outputs = compiled(questions = 3, versions = listOf("101", "_")).outputs
        val plan = planDslSave(outputs, existing = listOf("", "102"), graded = 4, withReport = true)!!
        assertEquals(listOf("101", "_"), plan.keys.map { it.first })
        assertEquals(listOf("102"), plan.removed)
        assertEquals(listOf(SaveNote.Regrade(4), SaveNote.Removed(listOf("102")), SaveNote.Report), plan.notes)
        assertEquals(3, plan.questionCount)
        assertEquals(JsonPrimitive(3), plan.exam["questionCount"])
        assertEquals(JsonNull, plan.exam["layoutHint"]) // cleared when the file has no layout
        assertTrue(plan.report is JsonObject)

        val quiet = planDslSave(compiled(report = true).outputs, existing = listOf(""), graded = 0, withReport = false)!!
        assertTrue(quiet.notes.isEmpty())
        assertNull(quiet.report)
        assertTrue(quiet.removed.isEmpty())
        assertNull(planDslSave(null, emptyList(), 0, false))
    }

    @Test
    fun `labels and file names`() {
        assertEquals("101, mã chung", removedLabel(listOf("101", ""), "mã chung"))
        assertEquals("Unit 5- Test-1.exam", examFileName("Unit 5: Test/1"))
        assertEquals(
            "AI không chắc (câu 3, 5); Tên không khớp",
            flagSummary(listOf(DslFlag("AI không chắc", 3), DslFlag("Tên không khớp"), DslFlag("AI không chắc", 5))),
        )
    }

    // ───── AiAssistantPage.tsx ─────

    @Test
    fun `usd as Intl vi-VN writes it`() {
        // Expected values printed by Node: n.toLocaleString('vi-VN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
        assertEquals("0,00 $", formatUsd(0.0))
        assertEquals("< 0,01 $", formatUsd(0.005))
        assertEquals("0,01 $", formatUsd(0.01))
        assertEquals("0,13 $", formatUsd(0.125))
        assertEquals("1,01 $", formatUsd(1.005))
        assertEquals("2,39 $", formatUsd(2.385))
        assertEquals("1.234,50 $", formatUsd(1234.5))
        assertEquals("1.234.567,89 $", formatUsd(1234567.891))
    }

    @Test
    fun `months in Vietnam time`() {
        val newYearVn = Instant.parse("2026-12-31T20:00:00Z").toEpochMilli() // 03:00 on 1 January in Vietnam
        assertEquals("2027-01", monthKey(0, newYearVn))
        assertEquals("2026-12", monthKey(1, newYearVn))
        val march31 = Instant.parse("2026-03-31T00:00:00Z").toEpochMilli()
        assertEquals("2026-02", monthKey(1, march31))
        assertEquals("08/12", dmShort("2026-12-08"))
    }

    @Test
    fun `budget, bars and connection test`() {
        assertEquals(0.0, parseBudget(""))
        assertEquals(2.5, parseBudget("2,5"))
        assertEquals(10000.0, parseBudget("10000"))
        assertNull(parseBudget("10000.01"))
        assertNull(parseBudget("1,234"))
        assertNull(parseBudget("abc"))
        assertEquals("5", budgetText(5.0))
        assertEquals("2,5", budgetText(2.5))
        assertTrue(overBudget(100))
        assertFalse(overBudget(99))
        assertFalse(overBudget(null))
        assertEquals(1f, budgetFill(140))
        assertEquals(0.02f, dayFill(0.0, maxDayCost(listOf(0.5))))
        assertEquals(1f, dayFill(3.0, maxDayCost(listOf(3.0, 1.0))))
        assertEquals("Gemini (Google)", engineLabel("gemini"))
        assertEquals("other", engineLabel("other"))
        assertEquals(TestTone.Success to "Kết nối tốt (m1)", testMessage(AiTestResultDto(ok = true, model = "m1")))
        assertEquals(TestTone.Warning, testMessage(AiTestResultDto(ok = true, mock = true)).first)
        assertEquals("Không kết nối được: lỗi không rõ", testMessage(AiTestResultDto(ok = false)).second)
    }

    // ───── ReportTemplatePage.tsx ─────

    @Test
    fun `columns keep the web's order, bands sort highest first`() {
        assertEquals(listOf("stt", "fullName", "score"), toggleColumn(listOf("score", "fullName"), "stt"))
        assertEquals(listOf("fullName"), toggleColumn(listOf("score", "fullName"), "score"))
        val bands = listOf(ScoreBand(5.0, "Khá"), ScoreBand(8.0, "Giỏi"), ScoreBand(0.0, "Yếu"))
        assertEquals(listOf("Giỏi", "Khá", "Yếu"), sortBands(bands).map { it.label })
        assertEquals("Khá", bandFor(6.75, bands)?.label)
        assertEquals("Giỏi", bandFor(8.0, bands)?.label)
        // Below every band: the lowest one
        assertEquals("Yếu", bandFor(0.5, listOf(ScoreBand(5.0, "Khá"), ScoreBand(1.0, "Yếu")))?.label)
        assertEquals("Bảng điểm Lớp 6A · Unit 5", sampleTitle("Bảng điểm {className} · {examTitle}", "Lớp 6A", "Unit 5"))
    }

    // ───── AuditLogsPage.tsx ─────

    @Test
    fun `action labels are the web's`() {
        val page = webFile("apps/web/src/views/admin/AuditLogsPage.tsx")
        assumeTrue("web sources not checked out", page != null)
        val body = Regex("""ACTION_LABEL[^=]*=\s*\{([^}]*)\}""").find(page!!.readText())!!.groupValues[1]
        val web = Regex("""'([^']+)':\s*'([^']*)'""").findAll(body).associate { it.groupValues[1] to it.groupValues[2] }
        assertEquals(web, ACTION_LABEL)
        assertEquals(web.keys.toList(), ACTION_LABEL.keys.toList())
    }

    @Test
    fun `audit rows read as the web's table`() {
        val row = auditRow("a1").copy(actor = AuditActor("u1", "lan", "Nguyễn Thị Lan"))
        assertEquals("Lưu đáp án", actionLabel(row.action))
        assertEquals("custom.thing", actionLabel("custom.thing"))
        assertEquals("exam · e1234567", entityLabel(row))
        assertEquals("exam", entityLabel(row.copy(entityId = null)))
        assertEquals("Nguyễn Thị Lan", actorLabel(row))
        assertEquals("—", actorLabel(row.copy(actor = null)))
        val detail = auditDetail(row.copy(before = null, after = DslJson.parseToJsonElement("""{"questionCount":20,"items":[1]}""")))
        assertEquals("{\n  \"trước\": null,\n  \"sau\": {\n    \"questionCount\": 20,\n    \"items\": [\n      1\n    ]\n  }\n}", detail)
    }
}
