package com.missngoc.mobile.data.remote

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Tells the auth repository that the server rejected the saved token (HTTP 401), from any thread. */
class SessionEvents {
    private val _expired = MutableStateFlow(false)
    val expired: StateFlow<Boolean> = _expired.asStateFlow()

    fun onExpired() {
        _expired.value = true
    }

    fun handled() {
        _expired.value = false
    }
}
