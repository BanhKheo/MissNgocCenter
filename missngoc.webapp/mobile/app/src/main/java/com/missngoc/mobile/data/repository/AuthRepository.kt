package com.missngoc.mobile.data.repository

import androidx.room.withTransaction
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.SessionStore
import com.missngoc.mobile.data.remote.AuthUser
import com.missngoc.mobile.data.remote.ChangePasswordRequest
import com.missngoc.mobile.data.remote.LoginRequest
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.SessionEvents
import com.missngoc.mobile.data.remote.requireData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** Who is using the app. The whole UI follows this: Login, the forced password change, or the main screens. */
sealed interface SessionState {
    /** Reading the saved session from DataStore at start. */
    data object Loading : SessionState

    /** [expired]: the server rejected the saved token (account locked, 30 days passed). */
    data class SignedOut(val expired: Boolean = false) : SessionState

    /** [user].mustChangePassword: only Đổi mật khẩu is open until the password is changed. */
    data class SignedIn(val user: AuthUser) : SessionState
}

class AuthRepository(
    private val api: MissNgocApi,
    private val store: SessionStore,
    private val db: MissNgocDatabase,
    events: SessionEvents,
    scope: CoroutineScope,
    /** Remembered choices and lists kept in memory go with the account. */
    private val onSignedOut: suspend () -> Unit = {},
) {
    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    init {
        scope.launch {
            events.expired.filter { it }.collect {
                // The interceptor already removed the token; drop what belonged to the old session too
                if (_state.value is SessionState.SignedIn) signOut(expired = true)
                events.handled()
            }
        }
    }

    /**
     * Reads the saved session once, at start. A saved profile opens the app at once, even offline; `auth/me`
     * then refreshes it. Builds before phase 1 saved no profile: ask the server, or sign in again.
     */
    suspend fun restore() {
        if (_state.value != SessionState.Loading) return
        val token = store.token()
        val user = store.profile()
        _state.value = when {
            token == null -> SessionState.SignedOut()
            user != null -> SessionState.SignedIn(user)
            else -> runCatching { api.me().requireData() }.getOrNull()
                ?.also { store.saveProfile(it) }
                ?.let { SessionState.SignedIn(it) }
                ?: SessionState.SignedOut().also { store.clear() }
        }
    }

    /** For the old XML screens. */
    suspend fun hasSession(): Boolean = store.token() != null

    suspend fun login(username: String, password: String): AuthUser {
        val result = api.login(LoginRequest(username.trim(), password)).requireData()
        store.save(result.accessToken, result.user, persist = !result.user.mustChangePassword)
        _state.value = SessionState.SignedIn(result.user)
        return result.user
    }

    /** Reloads permissions and name, on start and whenever the app returns to the front. Errors are left to the caller. */
    suspend fun refreshProfile() {
        if (_state.value !is SessionState.SignedIn) return
        val user = api.me().requireData()
        if (_state.value !is SessionState.SignedIn) return // signed out while waiting
        store.saveProfile(user)
        _state.value = SessionState.SignedIn(user)
    }

    /** Same order as the web: change, then reload the profile. The session is saved to disk only now. */
    suspend fun changePassword(currentPassword: String, newPassword: String) {
        val response = api.changePassword(ChangePasswordRequest(currentPassword, newPassword))
        if (!response.isSuccessful) throw HttpException(response)
        val before = (state.value as? SessionState.SignedIn)?.user
        val user = runCatching { api.me().requireData() }.getOrNull()
            ?: before?.copy(mustChangePassword = false)
        if (user != null) {
            store.saveProfile(user)
            store.persist()
            _state.value = SessionState.SignedIn(user)
        } else {
            store.persist() // old XML flow, which keeps no state here
        }
    }

    /** Forget the token, profile, remembered choices and cached lists. Photos not uploaded yet stay for their owner's next login. */
    suspend fun logout() = signOut(expired = false)

    private suspend fun signOut(expired: Boolean) {
        store.clear()
        db.withTransaction {
            db.classDao().clear()
            db.examDao().clear()
            db.studentDao().clear()
        }
        onSignedOut()
        _state.value = SessionState.SignedOut(expired)
    }
}
