package com.missngoc.mobile.testing

import com.missngoc.mobile.data.remote.AssistantStatusDto
import com.missngoc.mobile.data.remote.ChatMessage
import com.missngoc.mobile.data.remote.FeedbackDetailDto
import com.missngoc.mobile.data.remote.FeedbackListDto
import com.missngoc.mobile.data.remote.FeedbackReplyDto
import com.missngoc.mobile.data.remote.FeedbackRowDto
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.remote.PermissionGroupDto
import com.missngoc.mobile.data.remote.PermissionItemDto
import com.missngoc.mobile.data.remote.PersonRef
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.data.remote.RoleDetailDto
import com.missngoc.mobile.data.remote.RoleOptionDto
import com.missngoc.mobile.data.remote.RoleRef
import com.missngoc.mobile.data.remote.RoleRowDto
import com.missngoc.mobile.data.remote.UserRowDto
import com.missngoc.mobile.data.repository.AssistantSource
import com.missngoc.mobile.data.repository.FeedbackFilter
import com.missngoc.mobile.data.repository.FeedbackSource
import com.missngoc.mobile.data.repository.IamSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException

fun feedbackRow(id: String, unread: Boolean = false, author: String = "Nguyễn Thị Lan") = FeedbackRowDto(
    id = id, type = "BUG", title = "Lỗi $id", content = "Nội dung $id", status = "NEW", author = PersonRef("u1", author),
    createdAt = "2026-12-01T02:00:00.000Z", unread = unread,
)

fun feedbackDetail(id: String, status: String = "NEW", replies: List<FeedbackReplyDto> = emptyList()) = FeedbackDetailDto(
    id = id, type = "BUG", title = "Lỗi $id", content = "Nội dung $id", status = status, author = PersonRef("u1", "Nguyễn Thị Lan"),
    createdAt = "2026-12-01T02:00:00.000Z", canReply = true, replies = replies,
)

/** Feedback in memory; [failPhotos] names photos the server refuses. */
class FakeFeedback(var rows: List<FeedbackRow> = emptyList()) : FeedbackSource {
    data class FeedbackRow(val row: FeedbackRowDto, val mine: Boolean = true)

    private val _unread = MutableStateFlow(0)
    override val unread: StateFlow<Int> = _unread
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes

    val queries = mutableListOf<Pair<FeedbackFilter, Int>>()
    val created = mutableListOf<Triple<String, String, String>>()
    val images = mutableListOf<Pair<String, String>>()
    val replies = mutableListOf<Pair<String, String>>()
    val statuses = mutableListOf<Pair<String, String>>()
    var failPhotos = setOf<String>()
    var failCreate: Exception? = null
    var detail: (String) -> FeedbackDetailDto = { feedbackDetail(it) }
    var unreadCount = 0
    var reads = 0

    override suspend fun list(filter: FeedbackFilter, page: Int): FeedbackListDto {
        queries += filter to page
        val all = rows.filter { filter.scope == "all" || it.mine }.map { it.row }
            .filter { filter.status == null || it.status == filter.status }
            .filter { filter.type == null || it.type == filter.type }
            .filter { filter.keyword.isEmpty() || it.title.contains(filter.keyword, ignoreCase = true) }
        _unread.value = unreadCount
        return FeedbackListDto(all.drop((page - 1) * 20).take(20), all.size, page, 20, unreadCount)
    }

    override suspend fun item(id: String): FeedbackDetailDto {
        reads++
        unreadCount = 0
        _unread.value = 0
        _changes.update { it + 1 }
        return detail(id)
    }

    override suspend fun reply(id: String, content: String): FeedbackDetailDto {
        replies += id to content
        _changes.update { it + 1 }
        return detail(id).copy(replies = listOf(FeedbackReplyDto("r1", content, "2026-12-01T03:00:00.000Z", PersonRef("u9", "Admin"), fromAuthor = false)))
    }

    override suspend fun setStatus(id: String, status: String): FeedbackDetailDto {
        statuses += id to status
        _changes.update { it + 1 }
        return detail(id).copy(status = status)
    }

    override suspend fun create(type: String, title: String, content: String): String {
        failCreate?.let { throw it }
        created += Triple(type, title, content)
        _changes.update { it + 1 }
        return "f-new"
    }

    override suspend fun addImage(id: String, photo: PickedFile) {
        if (photo.name in failPhotos) throw IOException("Ảnh quá lớn, tối đa 15 MB")
        images += id to photo.name
    }

    override suspend fun refreshUnread() {
        _unread.value = unreadCount
    }
}

class FakeAssistant(enabled: Boolean = true, paused: Boolean = false) : AssistantSource {
    private val _status = MutableStateFlow<AssistantStatusDto?>(AssistantStatusDto(enabled, paused))
    override val status: StateFlow<AssistantStatusDto?> = _status
    val sent = mutableListOf<List<ChatMessage>>()
    var fail: Exception? = null
    var statusAfterError: AssistantStatusDto? = null
    var statusChecks = 0

    override suspend fun refreshStatus() {
        statusChecks++
        statusAfterError?.let { _status.value = it }
    }

    override suspend fun chat(messages: List<ChatMessage>): String {
        sent += messages
        fail?.let { throw it }
        return "Trả lời ${messages.size}"
    }
}

fun userRow(id: String, status: String = "ACTIVE", mustChange: Boolean = false, role: String = "STAFF") = UserRowDto(
    id = id, username = "user.$id", fullName = "Người $id", status = status, mustChangePassword = mustChange,
    lastLoginAt = null, role = RoleRef("r-$role", role),
)

/** Accounts and roles in memory. */
class FakeIam(var users: List<UserRowDto> = emptyList(), var roles: List<RoleRowDto> = emptyList()) : IamSource {
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes
    val calls = mutableListOf<String>()
    var fail: Exception? = null
    var detail: (String) -> RoleDetailDto = { id ->
        RoleDetailDto(
            id, "STAFF", "Giáo vụ", isSystem = true, editable = true,
            groups = listOf(PermissionGroupDto("g1", "Lớp", listOf(PermissionItemDto("p1", "CLS.AD", "Lớp, học sinh", isInRole = true), PermissionItemDto("p2", "ATT.USER", "Điểm danh")))),
        )
    }

    private fun changed() = _changes.update { it + 1 }

    override suspend fun users(keyword: String, page: Int): Paged<UserRowDto> {
        calls += "users:$keyword:$page"
        fail?.let { throw it }
        val all = users.filter { keyword.isEmpty() || it.username.contains(keyword) || it.fullName.contains(keyword) }
        return Paged(all.drop((page - 1) * 20).take(20), all.size, page, 20)
    }

    override suspend fun roleOptions() = listOf(RoleOptionDto("r-ADMIN", "ADMIN", "ADMIN"), RoleOptionDto("r-STAFF", "STAFF", "STAFF"))

    override suspend fun createUser(username: String, fullName: String, roleId: String, password: String) {
        fail?.let { throw it }
        calls += "create:$username:$fullName:$roleId:${password.length}"
        changed()
    }

    override suspend fun updateUser(id: String, fullName: String, roleId: String?) {
        fail?.let { throw it }
        calls += "update:$id:$fullName:$roleId"
        changed()
    }

    override suspend fun setUserStatus(id: String, status: String) {
        fail?.let { throw it }
        calls += "status:$id:$status"
        users = users.map { if (it.id == id) it.copy(status = status) else it }
        changed()
    }

    override suspend fun resetPassword(id: String, password: String) {
        fail?.let { throw it }
        calls += "reset:$id:${password.length}"
        changed()
    }

    override suspend fun roles(): List<RoleRowDto> {
        fail?.let { throw it }
        return roles
    }

    override suspend fun role(id: String): RoleDetailDto = detail(id)

    override suspend fun permissions() = listOf(
        PermissionGroupDto("g1", "Lớp", listOf(PermissionItemDto("p1", "CLS.AD", "Lớp, học sinh"), PermissionItemDto("p2", "ATT.USER", "Điểm danh"))),
    )

    override suspend fun createRole(name: String, description: String, permissions: List<String>) {
        fail?.let { throw it }
        calls += "createRole:$name:$description:${permissions.joinToString(",")}"
        changed()
    }

    override suspend fun updateRole(id: String, description: String, permissions: List<String>) {
        fail?.let { throw it }
        calls += "updateRole:$id:$description:${permissions.joinToString(",")}"
        changed()
    }

    override suspend fun deleteRole(id: String) {
        fail?.let { throw it }
        calls += "deleteRole:$id"
        roles = roles.filter { it.id != id }
        changed()
    }
}
