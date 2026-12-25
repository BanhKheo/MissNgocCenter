package com.missngoc.mobile.data.repository

import androidx.annotation.StringRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The result of an action that outlives its screen, such as "Đã đổi mật khẩu" after the forced change closes.
 * The shell shows it in its Snackbar, then calls [shown].
 */
class UserMessages {
    private val _current = MutableStateFlow<Int?>(null)
    val current: StateFlow<Int?> = _current.asStateFlow()

    fun show(@StringRes message: Int) {
        _current.value = message
    }

    fun shown() {
        _current.value = null
    }
}
