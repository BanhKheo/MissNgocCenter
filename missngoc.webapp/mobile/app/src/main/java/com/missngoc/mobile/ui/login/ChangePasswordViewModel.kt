package com.missngoc.mobile.ui.login

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.util.Event
import kotlinx.coroutines.launch

class ChangePasswordViewModel(application: Application) : AndroidViewModel(application) {
    private val auth = application.appContainer.authRepository
    private val submissions = application.appContainer.submissionRepository

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _done = MutableLiveData<Event<Unit>>()
    val done: LiveData<Event<Unit>> = _done

    fun save(current: String, new: String, confirm: String) {
        val app = getApplication<Application>()
        when {
            new.length < MIN_LENGTH -> _error.value = app.getString(R.string.password_too_short)
            new != confirm -> _error.value = app.getString(R.string.password_mismatch)
            else -> viewModelScope.launch {
                _loading.value = true
                _error.value = null
                try {
                    auth.changePassword(current, new)
                    submissions.enqueueUploads()
                    _done.value = Event(Unit)
                } catch (e: Exception) {
                    _error.value = e.toUserMessage()
                } finally {
                    _loading.value = false
                }
            }
        }
    }

    private companion object {
        const val MIN_LENGTH = 8 // PASSWORD_MIN_LENGTH in the API
    }
}
