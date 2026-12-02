package com.missngoc.mobile.feature.shell

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.repository.SessionState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppUiState(
    val session: SessionState = SessionState.Loading,
    /** A one-time result to show in the shell's Snackbar, then [AppViewModel.messageShown]. */
    @StringRes val message: Int? = null,
)

/**
 * The whole app's state: who is signed in, which decides Login, the forced password change or the main screens.
 * Reloads the profile (and with it the bottom bar) on start and whenever the app returns to the front.
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val container = application.appContainer
    private val auth = container.authRepository
    private var started = false

    val uiState: StateFlow<AppUiState> = combine(auth.state, container.messages.current) { session, message ->
        AppUiState(session, message)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppUiState())

    init {
        viewModelScope.launch {
            auth.restore()
            refreshProfile()
        }
        // Each time an account is ready to work: adopt photos from before the update, then send its waiting photos
        viewModelScope.launch {
            auth.state
                .map { (it as? SessionState.SignedIn)?.user?.takeUnless { user -> user.mustChangePassword }?.id }
                .distinctUntilChanged()
                .filterNotNull()
                .collect { userId ->
                    container.submissionRepository.adoptOrphanPhotos(userId)
                    container.submissionRepository.enqueueUploads()
                }
        }
    }

    /** ON_START. The first one is the app start, already covered by init. */
    fun onReturnToFront() {
        if (!started) {
            started = true
            return
        }
        viewModelScope.launch { refreshProfile() }
    }

    fun messageShown() = container.messages.shown()

    /** Offline or server down: keep the saved profile. A 401 signs out through the interceptor. */
    private suspend fun refreshProfile() {
        runCatching { auth.refreshProfile() }
    }
}
