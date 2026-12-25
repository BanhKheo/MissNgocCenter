package com.missngoc.mobile.feature.login

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.remote.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PasswordField { Current, New, Confirm }

data class ChangePasswordUiState(
    val current: String = "",
    val new: String = "",
    val confirm: String = "",
    val errors: ChangePasswordErrors = ChangePasswordErrors(),
    val serverError: String? = null,
    val loading: Boolean = false,
    val focus: PasswordField? = null,
    /** True once the server accepted the new password: a voluntary change then closes the screen. */
    val done: Boolean = false,
)

/**
 * Forced (temporary password from the Admin) or voluntary password change. Passwords stay in memory only. After
 * success the profile is reloaded, as on the web, and "Đã đổi mật khẩu" shows in the shell.
 */
class ChangePasswordViewModel(application: Application) : AndroidViewModel(application) {
    private val container = application.appContainer
    private val auth = container.authRepository

    private val _uiState = MutableStateFlow(ChangePasswordUiState())
    val uiState: StateFlow<ChangePasswordUiState> = _uiState.asStateFlow()

    private var validated = false

    fun onCurrentChange(value: String) = edit { it.copy(current = value) }
    fun onNewChange(value: String) = edit { it.copy(new = value) }
    fun onConfirmChange(value: String) = edit { it.copy(confirm = value) }
    fun focusHandled() = _uiState.update { it.copy(focus = null) }

    private fun edit(change: (ChangePasswordUiState) -> ChangePasswordUiState) = _uiState.update {
        val next = change(it)
        if (validated) next.copy(errors = validateChangePassword(next.current, next.new, next.confirm)) else next
    }

    fun submit() {
        val state = _uiState.value
        if (state.loading) return
        val errors = validateChangePassword(state.current, state.new, state.confirm)
        validated = true
        if (!errors.isValid) {
            val first = when {
                errors.current != null -> PasswordField.Current
                errors.new != null -> PasswordField.New
                else -> PasswordField.Confirm
            }
            _uiState.update { it.copy(errors = errors, focus = first) }
            return
        }
        _uiState.update { it.copy(errors = errors, serverError = null, loading = true) }
        viewModelScope.launch {
            try {
                auth.changePassword(state.current, state.new)
                container.messages.show(R.string.password_changed)
                container.submissionRepository.enqueueUploads()
                _uiState.update { ChangePasswordUiState(done = true) }
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, serverError = e.toUserMessage()) }
            }
        }
    }

    fun logout() {
        viewModelScope.launch { auth.logout() }
    }
}
