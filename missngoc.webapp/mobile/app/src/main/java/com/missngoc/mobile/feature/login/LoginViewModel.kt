package com.missngoc.mobile.feature.login

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.remote.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LoginField { Username, Password }

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val errors: LoginErrors = LoginErrors(),
    /** The server's refusal, shown unchanged in an error banner above the form. */
    val serverError: String? = null,
    val loading: Boolean = false,
    /** One-time request to move focus to the first invalid field. */
    val focus: LoginField? = null,
)

/**
 * Sign in with the username and password the Admin gave (no sign-up, no email). On success the session state
 * changes and the app leaves Login by itself. The username survives process death; the password never leaves memory.
 */
class LoginViewModel(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val auth = application.appContainer.authRepository

    private val _uiState = MutableStateFlow(LoginUiState(username = saved[KEY_USERNAME] ?: ""))
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    /** Validated on submit, then live while an error shows. */
    private var validated = false

    fun onUsernameChange(value: String) {
        saved[KEY_USERNAME] = value
        _uiState.update { it.copy(username = value, errors = if (validated) revalidate(it.copy(username = value)) else it.errors) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errors = if (validated) revalidate(it.copy(password = value)) else it.errors) }
    }

    fun focusHandled() = _uiState.update { it.copy(focus = null) }

    fun submit() {
        val state = _uiState.value
        if (state.loading) return
        val errors = validateLogin(state.username, state.password)
        validated = true
        if (!errors.isValid) {
            _uiState.update {
                it.copy(errors = errors, focus = if (errors.username != null) LoginField.Username else LoginField.Password)
            }
            return
        }
        _uiState.update { it.copy(errors = errors, serverError = null, loading = true) }
        viewModelScope.launch {
            try {
                auth.login(state.username, state.password)
                _uiState.update { it.copy(loading = false, password = "") }
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, serverError = e.toUserMessage()) }
            }
        }
    }

    private fun revalidate(state: LoginUiState) = validateLogin(state.username, state.password)

    private companion object {
        const val KEY_USERNAME = "username"
    }
}
