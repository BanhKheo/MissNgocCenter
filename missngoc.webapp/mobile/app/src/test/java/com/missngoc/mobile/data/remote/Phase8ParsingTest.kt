package com.missngoc.mobile.data.remote

import com.squareup.moshi.Types
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 8 shapes: the ExamDSL compiler's replies (taken from the running compiler with unit5-demo.exam), ai/usage,
 * the templates and audit-logs, as the API returns them.
 */
class Phase8ParsingTest {
    private fun <T> parse(json: String, type: java.lang.reflect.Type): T? {
        val wrapped = Types.newParameterizedType(ApiResponse::class.java, type)
        return ApiClient.moshi.adapter<ApiResponse<T>>(wrapped).fromJson(json)?.data
    }

    private fun body(json: String) = json.toResponseBody("application/json".toMediaType())

    @Test
    fun parsesCompileReplyAndKeepsOutputsRaw() {
        val json = """
            {"ok":true,"stage":"done","diagnostics":[{"severity":"warning","phase":"semantic","code":"W201","message":"Câu 40 chưa có đáp án",
            "line":12,"column":5,"end_line":12,"end_column":9}],
            "outputs":{"exam":{"title":"Unit 5 Test","questionCount":40,"options":"ABCD","maxScore":10,"layoutHint":null},
            "keys":{"_":{"items":[{"q":1,"kind":"choice","correct":["B"],"points":0.25}]}},"report":{"title":"x"},"review":{"rules":[]}},
            "preview":{"title":"Unit 5 Test","questions":40,"options":"ABCD","max":10,"versions":[""],"totalPoints":10,
            "sections":[{"name":"Trắc nghiệm","kind":"choice","questions":40,"points":10,"perQuestion":0.25}],
            "bands":[{"min":8,"label":"Giỏi","fill":"#C6EFCE","font":"#006100"}],
            "rules":[{"message":"AI không chắc","scope":"answer","when":"answer.status in [unclear, multiple]"}],"defaultReview":true,"extra":1}}
        """.trimIndent()
        val r = DslJson.decodeFromString(DslCompileResult.serializer(), json)
        assertTrue(r.ok)
        assertFalse(r.diagnostics.single().isError)
        assertEquals(12, r.diagnostics.single().endLine)
        assertEquals(9, r.diagnostics.single().endColumn)
        // Integers stay integers when sent back to the API
        assertEquals(JsonPrimitive(40), r.outputs!!["exam"]!!.jsonObject["questionCount"])
        assertEquals("40", r.outputs!!["exam"]!!.jsonObject["questionCount"].toString())
        val p = r.preview!!
        assertEquals(listOf(""), p.versions)
        assertEquals(0.25, p.sections.single().perQuestion, 0.0)
        assertEquals("answer.status in [unclear, multiple]", p.rules.single().`when`)
        assertTrue(p.defaultReview)
    }

    @Test
    fun parsesCompileSyntaxError() {
        val json = """{"ok": false, "stage": "syntax", "diagnostics": [{"severity": "error", "phase": "syntax", "code": "E100",
            "message": "Không mong đợi 'optons'", "line": 3, "column": 3, "end_line": 3, "end_column": 9}]}"""
        val r = DslJson.decodeFromString(DslCompileResult.serializer(), json)
        assertFalse(r.ok)
        assertNull(r.outputs)
        assertNull(r.preview)
        val d = r.diagnostics.single()
        assertTrue(d.isError)
        assertEquals("E100", d.code)
        assertEquals(3, d.column)
    }

    @Test
    fun parsesSimulateReply() {
        val json = """
            {"summary":{"submissions":2,"needsReview":1,"needsReviewPercent":50.0,"perRule":{"AI không chắc":{"flags":2,"submissions":1}},
            "uncertainNotFlagged":0,"averageScore":null},
            "results":[{"student":"An","version":"101","score":8.5,"band":"Giỏi","status":"GRADED","flags":[]},
            {"student":"Bình","version":null,"score":null,"band":null,"status":"NEEDS_REVIEW","flags":[{"rule":"AI không chắc","q":3},{"rule":"Tên không khớp"}]}]}
        """.trimIndent()
        val r = DslJson.decodeFromString(DslSimulateResult.serializer(), json)
        assertEquals(1, r.summary.needsReview)
        assertNull(r.summary.averageScore)
        assertEquals(2, r.summary.perRule.getValue("AI không chắc").flags)
        assertEquals(8.5, r.results[0].score!!, 0.0)
        assertNull(r.results[1].flags[1].q)
    }

    @Test
    fun readsSavedSourceAndSheetsFromTheEnvelope() {
        val saved = body("""{"status":200,"data":{"source":"exam \"x\" {}"},"timestamp":"t","path":"p"}""").apiData(SavedDsl.serializer())
        assertEquals("exam \"x\" {}", saved.source)
        val none = body("""{"status":200,"data":{"source":null}}""").apiData(SavedDsl.serializer())
        assertNull(none.source)
        val sheets = body("""{"status":200,"data":{"submissions":[{"studentName":"An","raw":{"answers":[{"q":1,"read":"B"}]}}]}}""").apiData()
        val raw = sheets.jsonObject["submissions"]!!.jsonArray[0].jsonObject["raw"].toString()
        assertEquals("""{"answers":[{"q":1,"read":"B"}]}""", raw)
    }

    @Test
    fun parsesAiUsageAndSettings() {
        val json = """
            {"status":200,"data":{"month":"2026-12","enabled":true,"budgetUsd":5,"spentUsd":2.3851,"percent":48,"paused":false,"calls":31,
            "chatQuestions":12,"activeUsers":3,"errors":1,
            "byUser":[{"userId":"u1","fullName":"Nguyễn Thị Lan","questions":10,"calls":20,"costUsd":1.2},{"userId":null,"fullName":"Hệ thống","questions":0,"calls":11,"costUsd":1.18}],
            "byFeature":[{"feature":"grading","label":"Chấm bài","calls":11,"errors":1,"costUsd":1.18}],
            "byDay":[{"date":"2026-12-08","calls":5,"costUsd":0.4}]}}
        """.trimIndent()
        val u = parse<AiUsageDto>(json, AiUsageDto::class.java)!!
        assertEquals(48, u.percent)
        assertNull(u.byUser[1].userId)
        assertEquals("Chấm bài", u.byFeature.single().label)
        assertEquals("2026-12-08", u.byDay.single().date)
        val noBudget = parse<AiUsageDto>("""{"status":200,"data":{"month":"2026-11","budgetUsd":0,"spentUsd":0,"percent":null}}""", AiUsageDto::class.java)!!
        assertNull(noBudget.percent)

        val s = parse<AiSettingsDto>(
            """{"status":200,"data":{"enabled":false,"monthlyBudgetUsd":12.5,"assistantEngine":"gemini","gradingEngine":"mock"}}""",
            AiSettingsDto::class.java,
        )!!
        assertFalse(s.enabled)
        assertEquals(12.5, s.monthlyBudgetUsd, 0.0)
        val t = parse<AiTestResultDto>("""{"status":200,"data":{"ok":false,"engine":"gemini","error":"401 Unauthorized"}}""", AiTestResultDto::class.java)!!
        assertEquals("401 Unauthorized", t.error)
        assertNull(t.model)
    }

    @Test
    fun parsesTemplatesAndCategories() {
        val report = parse<ReportTemplateDto>(
            """{"status":200,"data":{"title":"Bảng điểm {className}","header":{"fill":"#1F4E78","font":"#FFFFFF","bold":true},
            "columns":["stt","fullName"],"showPerQuestion":false,"wrongCell":{"fill":"#FFC7CE","font":"#9C0006"},"blankCell":{"fill":"#EDEDED"},
            "needsReviewRow":{"fill":"#FFF2CC"},"scoreBands":[{"min":8,"label":"Giỏi","fill":"#C6EFCE","font":"#006100"}],"freezeHeader":true}}""",
            ReportTemplateDto::class.java,
        )!!
        assertNull(report.blankCell.font)
        assertFalse(report.showPerQuestion)
        assertEquals(8.0, report.scoreBands.single().min, 0.0)

        val gb = parse<GradebookTemplateDto>(
            """{"status":200,"data":{"title":"Sổ điểm","lowScore":{"below":5,"fill":"#FFC7CE","font":"#9C0006"},"averageDecimals":2,
            "attendanceCodes":[{"code":"C","label":"Có mặt","present":true},{"code":"V","label":"Vắng","present":false,"fill":"#FFC7CE"}],
            "homeworkCodes":[{"code":"D","label":"Đủ"}]}}""",
            GradebookTemplateDto::class.java,
        )!!
        assertEquals(2, gb.averageDecimals)
        assertEquals("#FFC7CE", gb.attendanceCodes[1].fill)
        assertNull(gb.homeworkCodes.single().font)

        val cats = parse<List<CategoryDto>>(
            """{"status":200,"data":[{"id":"k1","name":"Giữa kỳ","weight":2,"sortOrder":1,"headerFill":null,"headerFont":"#000000","examCount":3}]}""",
            Types.newParameterizedType(List::class.java, CategoryDto::class.java),
        )!!
        assertEquals(3, cats.single().examCount)
        assertNull(cats.single().headerFill)
    }

    @Test
    fun parsesAuditPageWithRawBeforeAndAfter() {
        val json = """
            {"status":200,"data":{"items":[{"id":"l1","action":"exam.update","entity":"exam","entityId":"0a1b2c3d4e5f",
            "before":{"questionCount":40},"after":{"questionCount":20,"options":"ABCD"},"at":"2026-12-08T02:03:04.000Z",
            "actor":{"id":"u1","username":"admin","fullName":"Quản trị"}},
            {"id":"l2","action":"user.create","entity":"user","entityId":null,"before":null,"after":null,"at":"2026-12-08T01:00:00.000Z","actor":null}],
            "total":2,"page":1,"pageSize":50}}
        """.trimIndent()
        val page = body(json).apiData(AuditPageDto.serializer())
        assertEquals(2, page.total)
        val first = page.items[0]
        assertEquals("""{"questionCount":20,"options":"ABCD"}""", first.after.toString())
        assertEquals("Quản trị", first.actor?.fullName)
        assertNull(page.items[1].actor)
        assertTrue(auditDetail(page.items[1]).contains("\"trước\": null"))
    }
}
