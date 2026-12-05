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
}
