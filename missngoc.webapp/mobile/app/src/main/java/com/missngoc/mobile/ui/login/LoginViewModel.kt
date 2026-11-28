package com.missngoc.mobile.ui.login

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.remote.AuthUser
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.util.Event
import kotlinx.coroutines.launch

class LoginViewModel(application: Application) : AndroidViewModel(application) {
    enum class Destination { CLASSES, CHANGE_PASSWORD }

    private val auth = application.appContainer.authRepository
    private val submissions = application.appContainer.submissionRepository

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _destination = MutableLiveData<Event<Destination>>()
    val destination: LiveData<Event<Destination>> = _destination

    init {
        resumeSession()
    }

    /**
     * A saved token opens the cached classes at once, even offline. If the server has since rejected the
     * token, the first refresh gets a 401 and MainActivity brings the user back here.
     */
    private fun resumeSession() {
        viewModelScope.launch {
            if (auth.hasSession()) {
                submissions.enqueueUploads()
                _destination.value = Event(Destination.CLASSES)
            }
        }
    }

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isEmpty()) {
            _error.value = getApplication<Application>().getString(R.string.login_required)
            return
        }
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try {
                goTo(auth.login(username, password))
            } catch (e: Exception) {
                _error.value = e.toUserMessage()
            } finally {
                _loading.value = false
            }
        }
    }

    private fun goTo(user: AuthUser) {
        if (user.mustChangePassword) {
            _destination.value = Event(Destination.CHANGE_PASSWORD)
        } else {
            submissions.enqueueUploads() // photos saved before a logout or token expiry
            _destination.value = Event(Destination.CLASSES)
        }
    }
}
