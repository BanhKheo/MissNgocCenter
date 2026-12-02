package com.missngoc.mobile.feature.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.missngoc.mobile.core.designsystem.components.GridPaper
import com.missngoc.mobile.core.designsystem.theme.Motion
import com.missngoc.mobile.core.designsystem.theme.animationsEnabled
import com.missngoc.mobile.data.repository.SessionState
import com.missngoc.mobile.feature.login.ChangePasswordScreen
import com.missngoc.mobile.feature.login.LoginScreen

/**
 * The session decides what is shown, so no back stack can lead past Login or the forced password change: signing in,
 * signing out and a 401 all just change [SessionState].
 */
@Composable
fun MissNgocApp(viewModel: AppViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onReturnToFront() }
    val duration = if (animationsEnabled()) Motion.SCREEN_MS else 0

    AnimatedContent(
        targetState = state.session,
        contentKey = ::gateOf,
        transitionSpec = { fadeIn(tween(duration)) togetherWith fadeOut(tween(duration)) },
        label = "session",
    ) { session ->
        when (session) {
            SessionState.Loading -> GridPaper(Modifier.fillMaxSize()) { }
            is SessionState.SignedOut -> LoginScreen(expired = session.expired)
            is SessionState.SignedIn -> if (session.user.mustChangePassword) {
                ChangePasswordScreen(
                    forced = true,
                    onBack = { },
                    onDone = { }, // the session changes by itself after success
                    viewModel = viewModel(key = "forced-password-${session.user.id}"),
                )
            } else {
                MainShell(
                    user = session.user,
                    message = state.message,
                    onMessageShown = viewModel::messageShown,
                )
            }
        }
    }
}

/** Screens that replace each other; a new profile of the same account keeps the shell (and its back stack). */
private fun gateOf(session: SessionState): Any = when (session) {
    SessionState.Loading -> "loading"
    is SessionState.SignedOut -> "login"
    is SessionState.SignedIn -> if (session.user.mustChangePassword) "password-${session.user.id}" else "shell-${session.user.id}"
}
