package com.missngoc.mobile.feature.admin

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.PermissionGroupDto
import com.missngoc.mobile.data.remote.RoleRowDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.IamSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ───── Vai trò và quyền (web: RolesPage.tsx) ─────

data class RolesUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val roles: List<RoleRowDto> = emptyList(),
    /** "Xoá vai trò {name}?" is open. */
    val confirmDelete: RoleRowDto? = null,
)

class RolesViewModel(private val source: IamSource) : ViewModel() {
    private val _state = MutableStateFlow(RolesUiState())
    val uiState: StateFlow<RolesUiState> = _state.asStateFlow()
    private val _events = Channel<UiText>(Channel.BUFFERED)
    val events: Flow<UiText> = _events.receiveAsFlow()

    init {
        load()
        viewModelScope.launch { source.changes.drop(1).collect { load(refresh = true) } }
    }

    fun load(refresh: Boolean = false) {
        _state.update { it.copy(loading = !refresh, refreshing = refresh, error = null) }
        viewModelScope.launch {
            try {
                val roles = source.roles()
                _state.update { it.copy(loading = false, refreshing = false, roles = roles) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, refreshing = false, error = e.toUserMessage()) }
            }
        }
    }

    fun refresh() = load(refresh = true)

    fun askDelete(role: RoleRowDto) {
        if (!role.isSystem) _state.update { it.copy(confirmDelete = role) }
    }

    fun dismissDelete() = _state.update { it.copy(confirmDelete = null) }

    /** The server refuses while the role still has accounts; its message is shown. */
    fun confirmDelete() {
        val role = _state.value.confirmDelete ?: return
        _state.update { it.copy(confirmDelete = null) }
        viewModelScope.launch {
            try {
                source.deleteRole(role.id)
                _events.send(UiText.Res(R.string.role_deleted))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiText.Raw(e.toUserMessage()))
            }
        }
    }
}

// ───── Quyền của vai trò / Tạo vai trò: the permission matrix ─────

data class RoleMatrixUiState(
    /** Null: Tạo vai trò. */
    val roleId: String?,
    val loading: Boolean = true,
    val loadError: String? = null,
    /** Tạo vai trò: what is typed; otherwise the role's name, for the title. */
    val name: String = "",
    val description: String = "",
    val groups: List<PermissionGroupDto> = emptyList(),
    val selected: List<String> = emptyList(),
    /** False for ADMIN, which always has every permission: read-only. */
    val editable: Boolean = true,
    val submitted: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
    /** Back with changes asks first ("Rời trang" / "Ở lại"). */
    val askingLeave: Boolean = false,
    private val initialDescription: String = "",
    private val initialSelected: Set<String> = emptySet(),
) {
    val creating: Boolean get() = roleId == null
    val nameError: Int? get() = if (submitted && creating) roleNameError(name) else null
    val dirty: Boolean
        get() = editable && !loading && (
            description != initialDescription || selected.toSet() != initialSelected || (creating && name.isNotEmpty())
            )

    fun loaded(name: String, description: String, groups: List<PermissionGroupDto>, selected: List<String>, editable: Boolean) = copy(
        loading = false, name = name, description = description, groups = groups, selected = selected, editable = editable,
        initialDescription = description, initialSelected = selected.toSet(),
    )
}

/** Saved: back to Vai trò và quyền with [message]. */
data class RoleSaved(val message: UiText)

class RoleMatrixViewModel(
    private val roleId: String?,
    private val handle: SavedStateHandle,
    private val source: IamSource,
) : ViewModel() {
    private val _state = MutableStateFlow(RoleMatrixUiState(roleId))
    val uiState: StateFlow<RoleMatrixUiState> = _state.asStateFlow()
    private val _events = Channel<RoleSaved>(Channel.BUFFERED)
    val events: Flow<RoleSaved> = _events.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            try {
                val next = if (roleId != null) {
                    val role = source.role(roleId)
                    val inRole = role.groups.flatMap { g -> g.permissions.filter { it.isInRole }.map { it.name } }
                    _state.value.loaded(role.name, role.description.orEmpty(), role.groups, inRole, role.editable)
                } else {
                    _state.value.loaded("", "", source.permissions(), emptyList(), editable = true)
                }
                // Edits made before a rotation or process death come back on top of what was loaded
                _state.value = next.copy(
                    name = handle[KEY_NAME] ?: next.name,
                    description = handle[KEY_DESCRIPTION] ?: next.description,
                    selected = handle.get<ArrayList<String>>(KEY_SELECTED) ?: next.selected,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, loadError = e.toUserMessage()) }
            }
        }
    }

    fun setName(text: String) = normalizeRoleName(text).take(40).let { v -> handle[KEY_NAME] = v; _state.update { it.copy(name = v) } }

    fun setDescription(text: String) = text.take(200).let { v -> handle[KEY_DESCRIPTION] = v; _state.update { it.copy(description = v) } }

    fun toggle(permission: String) {
        if (!_state.value.editable) return
        val next = _state.value.selected.let { if (permission in it) it - permission else it + permission }
        handle[KEY_SELECTED] = ArrayList(next)
        _state.update { it.copy(selected = next) }
    }

    fun save() {
        val s = _state.value
        _state.update { it.copy(submitted = true) }
        if (s.saving || s.loading || !s.editable || (s.creating && roleNameError(s.name) != null)) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                if (roleId == null) {
                    source.createRole(s.name, s.description, s.selected)
                    _events.send(RoleSaved(UiText.Res(R.string.role_created)))
                } else {
                    source.updateRole(roleId, s.description, s.selected)
                    _events.send(RoleSaved(UiText.Res(R.string.role_saved)))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.toUserMessage()) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    fun askLeave() = _state.update { it.copy(askingLeave = true) }

    fun stay() = _state.update { it.copy(askingLeave = false) }

    private companion object {
        const val KEY_NAME = "name"
        const val KEY_DESCRIPTION = "description"
        const val KEY_SELECTED = "selected"
    }
}
