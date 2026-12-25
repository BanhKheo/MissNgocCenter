package com.missngoc.mobile.data.repository

import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.remote.PermissionGroupDto
import com.missngoc.mobile.data.remote.RoleDetailDto
import com.missngoc.mobile.data.remote.RoleOptionDto
import com.missngoc.mobile.data.remote.RoleRowDto
import com.missngoc.mobile.data.remote.UserRowDto
import com.missngoc.mobile.data.remote.jsonBody
import com.missngoc.mobile.data.remote.requireData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Quản lý nhân sự and Vai trò và quyền (web: UsersPage.tsx, RolesPage.tsx), USER.AD. [changes] goes up after every
 * write, so the lists reload. Passwords pass through here in request bodies only, which are never logged.
 */
interface IamSource {
    val changes: StateFlow<Int>

    suspend fun users(keyword: String, page: Int): Paged<UserRowDto>
    suspend fun roleOptions(): List<RoleOptionDto>
    suspend fun createUser(username: String, fullName: String, roleId: String, password: String)
    /** Changing your own role reloads your profile, so the tabs follow at once. */
    suspend fun updateUser(id: String, fullName: String, roleId: String?)
    /** "ACTIVE" or "BANNED". */
    suspend fun setUserStatus(id: String, status: String)
    suspend fun resetPassword(id: String, password: String)

    suspend fun roles(): List<RoleRowDto>
    suspend fun role(id: String): RoleDetailDto
    suspend fun permissions(): List<PermissionGroupDto>
    suspend fun createRole(name: String, description: String, permissions: List<String>)
    suspend fun updateRole(id: String, description: String, permissions: List<String>)
    suspend fun deleteRole(id: String)
}

class IamRepository(
    private val api: MissNgocApi,
    /** The signed-in account's id. */
    private val meId: () -> String?,
    /** Reload `auth/me`: permissions may have changed. */
    private val reloadProfile: suspend () -> Unit,
) : IamSource {
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes.asStateFlow()

    override suspend fun users(keyword: String, page: Int): Paged<UserRowDto> =
        api.users(page = page, keyword = keyword.trim().ifEmpty { null }).requireData()

    override suspend fun roleOptions(): List<RoleOptionDto> = api.roleOptions().requireData()

    override suspend fun createUser(username: String, fullName: String, roleId: String, password: String) {
        api.createUser(jsonBody(mapOf("username" to username, "fullName" to fullName.trim(), "roleId" to roleId, "password" to password))).orThrow()
        changed()
    }

    override suspend fun updateUser(id: String, fullName: String, roleId: String?) {
        val body = buildMap<String, Any?> {
            put("fullName", fullName.trim())
            if (roleId != null) put("roleId", roleId)
        }
        api.updateUser(id, jsonBody(body)).orThrow()
        changed()
        if (id == meId()) runCatching { reloadProfile() }
    }

    override suspend fun setUserStatus(id: String, status: String) {
        api.updateUser(id, jsonBody(mapOf("status" to status))).orThrow()
        changed()
    }

    override suspend fun resetPassword(id: String, password: String) {
        api.resetPassword(id, jsonBody(mapOf("password" to password))).orThrow()
        changed()
    }

    override suspend fun roles(): List<RoleRowDto> = api.roles().requireData()

    override suspend fun role(id: String): RoleDetailDto = api.role(id).requireData()

    override suspend fun permissions(): List<PermissionGroupDto> = api.permissions().requireData()

    override suspend fun createRole(name: String, description: String, permissions: List<String>) {
        val body = buildMap<String, Any?> {
            put("name", name)
            if (description.isNotBlank()) put("description", description.trim())
            put("permissions", permissions)
        }
        api.createRole(jsonBody(body)).orThrow()
        changed()
    }

    /** Quyền mới có hiệu lực ngay: the signed-in account may hold this role, so its profile reloads. */
    override suspend fun updateRole(id: String, description: String, permissions: List<String>) {
        api.updateRole(id, jsonBody(mapOf("description" to description.trim(), "permissions" to permissions))).orThrow()
        changed()
        runCatching { reloadProfile() }
    }

    override suspend fun deleteRole(id: String) {
        api.deleteRole(id).orThrow()
        changed()
    }

    private fun changed() = _changes.update { it + 1 }
}
