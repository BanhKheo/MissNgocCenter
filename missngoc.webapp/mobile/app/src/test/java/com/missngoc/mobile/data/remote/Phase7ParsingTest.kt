package com.missngoc.mobile.data.remote

import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 7 response shapes, as feedback.service.ts, ai.service.ts, users.service.ts and roles.service.ts return them. */
class Phase7ParsingTest {
    private fun <T> parse(json: String, type: java.lang.reflect.Type): T? {
        val wrapped = Types.newParameterizedType(ApiResponse::class.java, type)
        return ApiClient.moshi.adapter<ApiResponse<T>>(wrapped).fromJson(json)?.data
    }

    private fun list(of: Class<*>) = Types.newParameterizedType(List::class.java, of)

    @Test
    fun parsesFeedbackList() {
        val json = """
            {"status":200,"data":{"items":[{"id":"f1","type":"BUG","title":"Lỗi chụp","content":"Không lưu","status":"IN_PROGRESS",
            "author":{"id":"u1","fullName":"Nguyễn Thị Lan"},"imageCount":2,"replyCount":1,"createdAt":"2026-12-01T02:00:00.000Z",
            "lastReplyAt":null,"unread":true}],"total":1,"page":1,"pageSize":20,"unreadCount":1},"timestamp":"t","path":"p"}
        """.trimIndent()
        val page = parse<FeedbackListDto>(json, FeedbackListDto::class.java)!!
        assertEquals(1, page.unreadCount)
        val row = page.items.single()
        assertTrue(row.unread)
        assertEquals(2, row.imageCount)
        assertNull(row.lastReplyAt)
        assertEquals("Nguyễn Thị Lan", row.author.fullName)
    }

    @Test
    fun parsesFeedbackDetail() {
        val json = """
            {"status":200,"data":{"id":"f1","type":"SUGGESTION","title":"Thêm nút","content":"Nội dung","status":"NEW",
            "author":{"id":"u1","fullName":"Lan"},"createdAt":"2026-12-01T02:00:00.000Z","lastReplyAt":"2026-12-01T03:00:00.000Z",
            "canReply":true,"images":[{"id":"i1"}],"replies":[{"id":"r1","content":"Đã nhận","createdAt":"2026-12-01T03:00:00.000Z",
            "author":{"id":"a1","fullName":"Admin"},"fromAuthor":false}]},"timestamp":"t","path":"p"}
        """.trimIndent()
        val f = parse<FeedbackDetailDto>(json, FeedbackDetailDto::class.java)!!
        assertTrue(f.canReply)
        assertEquals("i1", f.images.single().id)
        assertFalse(f.replies.single().fromAuthor)
    }

    @Test
    fun parsesSmallShapes() {
        assertEquals(3, parse<CountDto>("""{"status":200,"data":{"count":3}}""", CountDto::class.java)!!.count)
        assertEquals("f9", parse<IdDto>("""{"status":201,"data":{"id":"f9"}}""", IdDto::class.java)!!.id)
        val status = parse<AssistantStatusDto>("""{"status":200,"data":{"enabled":true,"paused":true,"engine":"mock"}}""", AssistantStatusDto::class.java)!!
        assertTrue(status.enabled && status.paused)
        assertEquals("Xin chào", parse<ChatReplyDto>("""{"status":200,"data":{"reply":"Xin chào","model":"m"}}""", ChatReplyDto::class.java)!!.reply)
    }

    @Test
    fun parsesUsers() {
        val json = """
            {"status":200,"data":{"items":[{"id":"u1","username":"admin","fullName":"Quản trị","status":"ACTIVE","mustChangePassword":false,
            "lastLoginAt":"2026-12-01T02:00:00.000Z","createdAt":"2026-01-01T00:00:00.000Z",
            "role":{"id":"r1","name":"ADMIN","description":null}}],"total":1,"page":1,"pageSize":20},"timestamp":"t","path":"p"}
        """.trimIndent()
        val page = parse<Paged<UserRowDto>>(json, Types.newParameterizedType(Paged::class.java, UserRowDto::class.java))!!
        assertEquals("ADMIN", page.items.single().role.name)
        assertNull(page.items.single().role.description)
        val options = parse<List<RoleOptionDto>>("""{"status":200,"data":[{"id":"r1","label":"ADMIN","name":"ADMIN"}]}""", list(RoleOptionDto::class.java))!!
        assertEquals("ADMIN", options.single().label)
    }

    @Test
    fun parsesRoles() {
        val rows = parse<List<RoleRowDto>>(
            """{"status":200,"data":[{"id":"r2","name":"STAFF","description":"Giáo vụ","isSystem":true,"userCount":3,"permissions":["CLS.AD","GRD.USER"]}]}""",
            list(RoleRowDto::class.java),
        )!!
        assertEquals(listOf("CLS.AD", "GRD.USER"), rows.single().permissions)
        val detail = parse<RoleDetailDto>(
            """{"status":200,"data":{"id":"r1","name":"ADMIN","description":null,"isSystem":true,"editable":false,
            "groups":[{"id":"g1","name":"Hệ thống","permissions":[{"id":"p1","name":"SYS.AD","displayName":"Mẫu","isInRole":true}]}]}}""",
            RoleDetailDto::class.java,
        )!!
        assertFalse(detail.editable)
        assertTrue(detail.groups.single().permissions.single().isInRole)
        val groups = parse<List<PermissionGroupDto>>(
            """{"status":200,"data":[{"id":"g1","name":"Lớp","permissions":[{"id":"p1","name":"CLS.AD","displayName":"Lớp"}]}]}""",
            list(PermissionGroupDto::class.java),
        )!!
        assertFalse(groups.single().permissions.single().isInRole)
    }
}
