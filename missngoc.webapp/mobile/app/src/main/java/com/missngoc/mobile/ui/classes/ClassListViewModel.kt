package com.missngoc.mobile.ui.classes

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.local.entity.ClassEntity
import com.missngoc.mobile.ui.refreshErrorMessage
import com.missngoc.mobile.util.Event
import kotlinx.coroutines.launch

class ClassListViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = application.appContainer.classRepository
    private val auth = application.appContainer.authRepository

    /** From Room: shows the last saved list immediately, and updates itself when refresh() writes new rows. */
    val classes: LiveData<List<ClassEntity>> = repository.classes

    private val _refreshing = MutableLiveData(false)
    val refreshing: LiveData<Boolean> = _refreshing

    private val _message = MutableLiveData<Event<String>>()
    val message: LiveData<Event<String>> = _message

    private val _loggedOut = MutableLiveData<Event<Unit>>()
    val loggedOut: LiveData<Event<Unit>> = _loggedOut

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _refreshing.value = true
            try {
                repository.refreshClasses()
            } catch (e: Exception) {
                getApplication<Application>().refreshErrorMessage(e)?.let { _message.value = Event(it) }
            } finally {
                _refreshing.value = false
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            auth.logout()
            _loggedOut.value = Event(Unit)
        }
    }
}
