package com.missngoc.mobile.data.remote

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

/** Tells MainActivity that the server rejected the saved token, from any thread. */
class SessionEvents {
    private val _expired = MutableLiveData(false)
    val expired: LiveData<Boolean> = _expired

    fun onExpired() = _expired.postValue(true)

    fun handled() {
        _expired.value = false
    }
}
