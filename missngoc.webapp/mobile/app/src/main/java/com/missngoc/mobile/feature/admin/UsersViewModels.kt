package com.missngoc.mobile.feature.admin

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.RoleOptionDto
import com.missngoc.mobile.data.remote.UserRowDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.IamSource
import com.missngoc.mobile.feature.common.PageState
import com.missngoc.mobile.feature.common.Pager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ───── Quản lý nhân sự (web: UsersPage.tsx) ─────

data class UsersUiState(
    val text: String = "",
    val keyword: String = "",
    val page: PageState<UserRowDto> = PageState(),
    val meId: String? = null,
    /** "Khoá tài khoản {username}?" is open. */
    val confirmLock: UserRowDto? = null,
)

class UsersViewModel(private val source: IamSource, meId: String?, private val handle: SavedStateHandle = SavedStateHandle()) : ViewModel() {
    private val form = MutableStateFlow(UsersUiState(text = handle[KEY_TEXT] ?: "", keyword = handle[KEY_TEXT] ?: "", meId = meId))
    private val pager = Pager<String, UserRowDto>(viewModelScope) { keyword, page -> source.users(keyword, page) }
    private val _events = Channel<UiText>(Channel.BUFFERED)
    val events: Flow<UiText> = _events.receiveAsFlow()

    val uiState: StateFlow<UsersUiState> = combine(form, pager.state) { form, page -> form.copy(page = page) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), form.value)

    init {
        pager.reload(form.value.keyword)
        viewModelScope.launch { source.changes.drop(1).collect { pager.refresh() } }
    }

    /** Searches 300 ms after typing (the web's useSearchKeyword). */
    fun search(text: String) {
        handle[KEY_TEXT] = text
        form.update { it.copy(text = text, keyword = text.trim()) }
        pager.reload(text.trim(), debounceMs = SEARCH_DELAY_MS)
    }

    fun clearSearch() = search("")

    fun askLock(user: UserRowDto) {
        if (canLock(form.value.meId, user)) form.update { it.copy(confirmLock = user) }
    }

    fun dismissLock() = form.update { it.copy(confirmLock = null) }

    fun confirmLock() {
        val user = form.value.confirmLock ?: return
        form.update { it.copy(confirmLock = null) }
        setStatus(user, "BANNED", R.string.user_locked)
    }

    /** "Mở khoá": no confirmation, as on the web. */
    fun unlock(user: UserRowDto) {
        if (canUnlock(form.value.meId, user)) setStatus(user, "ACTIVE", R.string.user_unlocked)
    }

    private fun setStatus(user: UserRowDto, status: String, done: Int) {
        viewModelScope.launch {
            try {
                source.setUserStatus(user.id, status)
                _events.send(UiText.Res(done))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiText.Raw(e.toUserMessage()))
            }
        }
    }

    fun loadMore() = pager.loadMore()

    fun refresh() = pager.refresh()

    private companion object {
        const val KEY_TEXT = "text"
        const val SEARCH_DELAY_MS = 300L
    }
}

// ───── Cấp tài khoản, Sửa tài khoản, Đặt lại mật khẩu (web: UsersPage.tsx modals) ─────

enum class UserFormMode { Create, Edit, Reset }

/** What to hand to the person after creating an account or resetting its password; shown once, never saved. */
data class LoginDetails(val username: String, val password: String)

data class UserFormUiState(
    val mode: UserFormMode,
    /** Sửa and Đặt lại: the account's username, for the titles. */
    val target: String = "",
    val username: String = "",
    val fullName: String = "",
    val roleId: String? = null,
    /** Kept in this ViewModel only, never in saved state. */
    val password: String = "",
    val roles: List<RoleOptionDto> = emptyList(),
    val submitted: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
    /** Shown in the login-details dialog; closing it closes the form. */
    val done: LoginDetails? = null,
) {
    val usernameError: Int? get() = if (submitted && mode == UserFormMode.Create) usernameError(username) else null
    val fullNameError: Int? get() = if (submitted && mode != UserFormMode.Reset) fullNameError(fullName) else null
    val roleError: Int? get() = if (submitted && mode == UserFormMode.Create && roleId == null) R.string.user_role_required else null
    val passwordError: Int? get() = if (submitted && mode != UserFormMode.Edit) passwordError(password) else null
    val valid: Boolean
        get() = when (mode) {
            UserFormMode.Create -> usernameError(username) == null && fullNameError(fullName) == null && roleId != null && passwordError(password) == null
            UserFormMode.Edit -> fullNameError(fullName) == null
            UserFormMode.Reset -> passwordError(password) == null
        }
}

/** Saved: the message for the Snackbar ("Đã lưu"). Create and Reset end with [UserFormUiState.done] instead. */
data class UserSaved(val message: UiText)

class UserFormViewModel(
    private val mode: UserFormMode,
    private val userId: String?,
    target: String,
    fullName: String,
    roleId: String?,
    private val handle: SavedStateHandle,
    private val source: IamSource,
) : ViewModel() {
    private val _state = MutableStateFlow(
        UserFormUiState(
            mode = mode,
            target = target,
            username = handle[KEY_USERNAME] ?: "",
            fullName = handle[KEY_FULL_NAME] ?: fullName,
            roleId = if (handle.contains(KEY_ROLE)) handle[KEY_ROLE] else roleId,
            password = if (mode == UserFormMode.Edit) "" else randomPassword(),
        )
    )
    val uiState: StateFlow<UserFormUiState> = _state.asStateFlow()
    private val _events = Channel<UserSaved>(Channel.BUFFERED)
    val events: Flow<UserSaved> = _events.receiveAsFlow()

    init {
        if (mode != UserFormMode.Reset) {
            viewModelScope.launch { runCatching { source.roleOptions() }.onSuccess { list -> _state.update { it.copy(roles = list) } } }
        }
    }

    fun setUsername(text: String) = normalizeUsername(text).take(30).let { v -> handle[KEY_USERNAME] = v; _state.update { it.copy(username = v) } }

    fun setFullName(text: String) = text.take(100).let { v -> handle[KEY_FULL_NAME] = v; _state.update { it.copy(fullName = v) } }

    fun setRole(id: String) {
        handle[KEY_ROLE] = id
        _state.update { it.copy(roleId = id) }
    }

    fun setPassword(text: String) = _state.update { it.copy(password = text.take(200)) }

    /** "Tạo ngẫu nhiên". */
    fun newPassword() = _state.update { it.copy(password = randomPassword()) }

    fun save() {
        val s = _state.value
        _state.update { it.copy(submitted = true) }
        if (s.saving || !s.valid) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                when (mode) {
                    UserFormMode.Create -> {
                        source.createUser(s.username, s.fullName, requireNotNull(s.roleId) { "roleId" }, s.password)
                        _state.update { it.copy(done = LoginDetails(s.username, s.password)) }
                    }
                    UserFormMode.Edit -> {
                        source.updateUser(requireNotNull(userId) { "userId" }, s.fullName, s.roleId)
                        _events.send(UserSaved(UiText.Res(R.string.saved_done)))
                    }
                    UserFormMode.Reset -> {
                        source.resetPassword(requireNotNull(userId) { "userId" }, s.password)
                        _state.update { it.copy(done = LoginDetails(s.target, s.password)) }
                    }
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

    private companion object {
        const val KEY_USERNAME = "username"
        const val KEY_FULL_NAME = "fullName"
        const val KEY_ROLE = "role"
    }
}
