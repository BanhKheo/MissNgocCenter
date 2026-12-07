package com.missngoc.mobile.core.designsystem.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The shell's Snackbar, for results of actions. It runs in the shell's scope, so a message stays when the screen
 * that sent it is replaced ("Đã lưu ảnh cho …" while the next student opens).
 */
class Messenger(private val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(text: String, long: Boolean = false) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            host.showSnackbar(text, duration = if (long) SnackbarDuration.Long else SnackbarDuration.Short)
        }
    }

    /** With one action ("Chia sẻ" after "Đã lưu …"); stays long enough to be reached. */
    fun show(text: String, actionLabel: String, onAction: () -> Unit) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val result = host.showSnackbar(text, actionLabel = actionLabel, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }
}

/** Null in previews and screen tests: messages are then dropped. */
val LocalMessenger = staticCompositionLocalOf<Messenger?> { null }
