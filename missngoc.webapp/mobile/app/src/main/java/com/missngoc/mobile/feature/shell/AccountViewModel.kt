package com.missngoc.mobile.feature.shell

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.core.auth.AccountGroup
import com.missngoc.mobile.core.auth.AccountItem
import com.missngoc.mobile.core.auth.accountGroupsFor
import com.missngoc.mobile.data.remote.AuthUser
import com.missngoc.mobile.data.repository.SessionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountUiState(
    val user: AuthUser? = null,
    val groups: List<Pair<AccountGroup, List<AccountItem>>> = emptyList(),
    /** Photos of this account still on the phone: logging out asks first when there are any. */
    val waitingPhotos: Int = 0,
    val reloading: Boolean = false,
    val showGuide: Boolean = false,
    val confirmLogout: Boolean = false,
    /** Feedback of mine with a reply not seen yet: dot on "Góp ý & báo lỗi". */
    val feedbackUnread: Int = 0,
)

private data class AccountDialogs(val reloading: Boolean = false, val showGuide: Boolean = false, val confirmLogout: Boolean = false)

/** Tài khoản: the web's remaining menu items and its account menu, filtered by the profile's permissions. */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModel(application: Application) : AndroidViewModel(application) {
    private val container = application.appContainer
    private val auth = container.authRepository
    private val dialogs = MutableStateFlow(AccountDialogs())

    private val user = auth.state.map { (it as? SessionState.SignedIn)?.user }

    private val waitingPhotos = user.map { it?.id }.distinctUntilChanged().flatMapLatest { id ->
        if (id == null) flowOf(0) else container.uploadRepository.countForUser(id)
    }

    val uiState: StateFlow<AccountUiState> = combine(user, waitingPhotos, dialogs, container.feedbackRepository.unread) { user, waiting, dialogs, unread ->
        AccountUiState(
            feedbackUnread = unread,
            user = user,
            groups = accountGroupsFor(user?.permissions.orEmpty()),
            waitingPhotos = waiting,
            reloading = dialogs.reloading,
            showGuide = dialogs.showGuide,
            confirmLogout = dialogs.confirmLogout,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountUiState())

    /** Tải lại dữ liệu: the profile and permissions now; the lists of later phases too. */
    fun reload() {
        if (dialogs.value.reloading) return
        dialogs.update { it.copy(reloading = true) }
        viewModelScope.launch {
            runCatching { auth.refreshProfile() }
            dialogs.update { it.copy(reloading = false) }
        }
    }

    fun openGuide() = dialogs.update { it.copy(showGuide = true) }
    fun closeGuide() = dialogs.update { it.copy(showGuide = false) }

    /** Photos still waiting stay on the phone for this account; say so before leaving. */
    fun logout() {
        if (uiState.value.waitingPhotos > 0) dialogs.update { it.copy(confirmLogout = true) } else signOut()
    }

    fun confirmLogout() {
        dialogs.update { it.copy(confirmLogout = false) }
        signOut()
    }

    fun dismissLogout() = dialogs.update { it.copy(confirmLogout = false) }

    private fun signOut() {
        viewModelScope.launch { auth.logout() }
    }
}
