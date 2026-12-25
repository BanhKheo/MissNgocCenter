package com.missngoc.mobile.data.remote

import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The JSON below is copied from the API's real response shapes (ResponseInterceptor + each service's toResponse). */
class ApiParsingTest {
    private fun <T> parse(json: String, vararg typeArgs: java.lang.reflect.Type): ApiResponse<T>? {
        val type = Types.newParameterizedType(ApiResponse::class.java, *typeArgs)
        return ApiClient.moshi.adapter<ApiResponse<T>>(type).fromJson(json)
    }

    @Test
    fun parsesPagedClasses() {
        val json = """
            {"status":200,"data":{"items":[{"id":"c1","name":"Starters 3A","level":null,"status":"ACTIVE",
            "startDate":null,"endDate":null,"teacher":null,"studentCount":3,"examCount":2}],
            "total":1,"page":1,"pageSize":200},"timestamp":"2026-10-24T00:00:00Z","path":"/api/v1/classes"}
        """.trimIndent()
        val pagedClasses = Types.newParameterizedType(Paged::class.java, ClassDto::class.java)
        val response = parse<Paged<ClassDto>>(json, pagedClasses)
        val item = response!!.data!!.items.single()
        assertEquals("Starters 3A", item.name)
        assertNull(item.level)
        assertEquals(3, item.studentCount)
    }

    @Test
    fun parsesSubmissionRows() {
        val json = """
            {"status":200,"data":[{"studentId":"s1","studentCode":"HS001","fullName":"Nguyễn Minh An","inClass":true,
            "submissionId":null,"status":"NO_IMAGE","imageCount":0,"versionCode":null,"score":null,"correctCount":null,
            "uncertainCount":0,"nameMismatch":false,"lastError":null}],"timestamp":"t","path":"p"}
        """.trimIndent()
        val rows = Types.newParameterizedType(List::class.java, SubmissionRowDto::class.java)
        val row = parse<List<SubmissionRowDto>>(json, rows)!!.data!!.single()
        assertEquals("NO_IMAGE", row.status)
        assertNull(row.score)
    }

    @Test
    fun latestRunCanBeNull() {
        val json = """{"status":200,"data":null,"timestamp":"t","path":"p"}"""
        assertNull(parse<GradingRunDto>(json, GradingRunDto::class.java)!!.data)
    }

    @Test
    fun readsServerErrorMessage() {
        assertEquals("Chưa có ảnh", parseServerMessage("""{"statusCode":400,"message":"Chưa có ảnh","error":"Bad Request"}"""))
        assertEquals("a\nb", parseServerMessage("""{"statusCode":400,"message":["a","b"],"error":"Bad Request"}"""))
    }

    @Test
    fun parsesSubmissionDetailForReview() {
        // Shape of SubmissionsService.detail
        val json = """
            {"status":200,"data":{"id":"s1","status":"NEEDS_REVIEW","version":3,"versionCode":null,"studentNameRead":"Nguyen An",
            "nameMismatch":true,"lastError":null,"student":{"id":"st1","studentCode":"HS001","fullName":"Nguyễn Văn An"},
            "exam":{"id":"e1","title":"Unit 6","questionCount":20,"options":"ABCD","maxScore":10,"className":"CA2","versionCodes":["A","B"]},
            "images":[{"id":"i1","pageNo":1,"uploadedAt":"2026-12-05T00:00:00Z"}],
            "answers":[{"q":7,"kind":"choice","detectedChoice":"B","status":"unclear","finalChoice":"B","isCorrect":null,"correct":null,"reviewed":false,"needsReview":true},
            {"q":16,"kind":"text","detectedChoice":"HiGHer","status":"clear","finalChoice":"HiGHer","isCorrect":false,"correct":["higher"],"reviewed":true,"needsReview":false}],
            "result":null},"timestamp":"2026-12-05T00:00:00Z","path":"/api/v1/submissions/s1"}
        """.trimIndent()
        val d = parse<SubmissionDetailDto>(json, SubmissionDetailDto::class.java)!!.data!!
        assertEquals(3, d.version)
        assertNull(d.versionCode)
        assertEquals(listOf("A", "B"), d.exam?.versionCodes)
        assertEquals("text", d.answers[1].kind)
        assertEquals(listOf("higher"), d.answers[1].correct)
        assertNull(d.answers[0].correct)
        assertNull(d.result)
    }

    @Test
    fun answerBodyKeepsAnExplicitNull() {
        assertEquals("{\"finalChoice\":null}", answerJson(null))
        assertEquals("{\"finalChoice\":\"C\"}", answerJson("C"))
        assertEquals("{\"finalChoice\":\"say \\\"hi\\\"\"}", answerJson("say \"hi\""))
    }

    @Test
    fun parsesGradebookWithMixedCellValues() {
        val json = """
            {"status":200,"data":{"title":"Sổ điểm Starters 3A","subtitle":"Cả khoá · 2 học sinh",
            "columns":[{"key":"fullName","kind":"fullName","title":"Họ tên","width":22,"header":{"fill":"#1F44B5","font":"#FFFFFF"}},
            {"key":"att:b1","kind":"attendance","title":"01/09","subtitle":"T3","width":6,"header":{"fill":"#E6F4FF","font":"#000000"},"sessionId":"b1"},
            {"key":"score:a","kind":"score","title":"Unit 1","width":8,"header":{"fill":"#FFF","font":"#000"},"examId":"a","gradingMode":"AI","maxScore":10,"weight":2}],
            "rows":[{"key":"an","studentId":"an","inClass":true,"cells":{"fullName":{"value":"An"},"att:b1":{"value":"X","style":{"fill":"#D9F7BE"}},
            "score:a":{"value":7.5,"style":{"fill":"#fff","font":"#ad6800"},"submissionId":"sub1","pending":true},"average":{"value":null,"style":{"bold":true}}}}],
            "attendanceCodes":[{"code":"X","label":"Có mặt","present":true,"fill":"#D9F7BE"}],"homeworkCodes":[],
            "lowScore":{"below":5,"fill":"#FFCCC7","font":"#A8071A"},"scoreColumnFill":"#FFF","averageDecimals":1},"timestamp":"t","path":"p"}
        """.trimIndent()
        val g = parse<GradebookDto>(json, GradebookDto::class.java)!!.data!!
        val cells = g.rows.single().cells
        assertEquals("X", cells["att:b1"]!!.value)
        assertEquals(7.5, cells["score:a"]!!.value)
        assertEquals(true, cells["score:a"]!!.pending)
        assertNull(cells["average"]!!.value)
        assertEquals(true, cells["average"]!!.style!!.bold)
        assertEquals("AI", g.columns[2].gradingMode)
        assertEquals(10.0, g.columns[2].maxScore)
        assertEquals(5.0, g.lowScore.below, 0.0)
    }

    @Test
    fun parsesReportAndStats() {
        val report = """
            {"status":200,"data":{"title":"Bảng điểm","subtitle":"3A","header":{"fill":"#1F44B5","font":"#FFFFFF","bold":true},
            "columns":[{"key":"fullName","title":"Họ tên","width":24},{"key":"q1","title":"1","width":3,"question":1}],
            "rows":[{"key":"an","studentId":"an","submissionId":"s1","status":"NEEDS_REVIEW","style":{"fill":"#FFF7CC"},
            "cells":{"fullName":{"value":"An"},"q1":{"value":"B","style":{"fill":"#FFCCC7"}}}}],
            "bands":[],"maxScore":10,"summary":{"total":1,"graded":0,"needsReview":1,"absent":0,"missing":0,"average":null,"max":null,"min":null}},
            "timestamp":"t","path":"p"}
        """.trimIndent()
        val r = parse<ReportDto>(report, ReportDto::class.java)!!.data!!
        assertEquals(1, r.columns[1].question)
        assertEquals("NEEDS_REVIEW", r.rows.single().status)
        assertEquals(1, r.summary.needsReview)
        assertNull(r.summary.average)

        val stats = """
            {"status":200,"data":[{"versionCode":"","submissions":2,"questions":[{"q":1,"kind":"choice","correct":["A"],
            "answered":2,"correctRate":0.5,"counts":{"A":1,"B":1},"topWrong":{"choice":"B","count":1}},
            {"q":2,"kind":"text","correct":["twice"],"answered":0,"correctRate":null,"counts":{},"topWrong":null}]}],"timestamp":"t","path":"p"}
        """.trimIndent()
        val list = Types.newParameterizedType(List::class.java, QuestionStatsVersionDto::class.java)
        val v = parse<List<QuestionStatsVersionDto>>(stats, list)!!.data!!.single()
        assertEquals("B", v.questions[0].topWrong!!.choice)
        assertNull(v.questions[1].correctRate)
    }

    @Test
    fun parsesPhase6Shapes() {
        val keys = """
            {"status":200,"data":[{"versionCode":"101","items":[{"q":1,"kind":"choice","correct":["C"],"points":0.25},
            {"q":2,"kind":"text","correct":["eight hours","8 hours"],"points":0.5}]}],"timestamp":"t","path":"p"}
        """.trimIndent()
        val list = Types.newParameterizedType(List::class.java, AnswerKeyGridDto::class.java)
        val key = parse<List<AnswerKeyGridDto>>(keys, list)!!.data!!.single()
        assertEquals(listOf("eight hours", "8 hours"), key.items[1].correct)
        assertEquals(0.25, key.items[0].points!!, 0.0)

        // The parsed row and unknown fields are skipped; extra carries the answer keys read
        val preview = """
            {"status":200,"data":{"type":"answer-keys","headers":["Mã đề","Câu","Đáp án"],
            "rows":[{"rowNumber":2,"values":{"Mã đề":"101","Câu":"1","Đáp án":"C"},"parsed":{"q":1,"answer":{"kind":"choice"}},
            "errors":[],"action":"create"}],"fileErrors":["Mã đề 101 thiếu câu: 2"],
            "summary":{"total":1,"valid":1,"invalid":0,"create":1,"update":0},"canSave":false,"saved":false,
            "extra":[{"versionCode":"101","items":[{"q":1,"kind":"choice","correct":["C"],"points":5}]}]},"timestamp":"t","path":"p"}
        """.trimIndent()
        val p = parse<ImportPreviewDto>(preview, ImportPreviewDto::class.java)!!.data!!
        assertEquals("C", p.rows.single().values["Đáp án"])
        assertEquals("101", p.extra!!.single().versionCode)

        val ai = """
            {"status":200,"data":{"tables":{"info":[["Tên bài","Unit 1"]],"answers":[["Câu","Đáp án"],["1","A"]]},
            "result":{"info":{"title":"Unit 1","maxScore":10,"pages":2,"sheetType":"Phiếu ô","options":"ABCD"},
            "parts":[{"name":"Part 1","kind":"choice","from":1,"to":20,"points":5,"readAt":"","ignoreAccents":false,
            "boxWins":true,"firstQ":1,"lastQ":20}],"questionCount":20,"keys":[],"layoutHint":"","errors":[],"warnings":["x"]}},
            "timestamp":"t","path":"p"}
        """.trimIndent()
        val a = parse<AiPreviewDto>(ai, AiPreviewDto::class.java)!!.data!!
        assertEquals(listOf(listOf("Câu", "Đáp án"), listOf("1", "A")), a.tables["answers"])
        assertEquals(20, a.result.parts.single().lastQ)
        // The tables go back to …/apply as they came
        assertEquals("{\"tables\":{\"info\":[[\"Tên bài\",\"Unit 1\"]],\"answers\":[[\"Câu\",\"Đáp án\"],[\"1\",\"A\"]]}}", jsonText(mapOf("tables" to a.tables)))
    }
}
