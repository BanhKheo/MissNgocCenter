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
}
