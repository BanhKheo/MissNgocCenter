package com.missngoc.mobile.ui.exams

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.ui.refreshErrorMessage
import com.missngoc.mobile.util.Event
import kotlinx.coroutines.launch

class ExamListViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {
    private val repository = application.appContainer.classRepository
    private val classId: String = checkNotNull(savedState["classId"]) // Safe Args argument

    val exams: LiveData<List<ExamEntity>> = repository.exams(classId)

    private val _refreshing = MutableLiveData(false)
    val refreshing: LiveData<Boolean> = _refreshing

    private val _message = MutableLiveData<Event<String>>()
    val message: LiveData<Event<String>> = _message

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _refreshing.value = true
            try {
                repository.refreshExams(classId)
            } catch (e: Exception) {
                getApplication<Application>().refreshErrorMessage(e)?.let { _message.value = Event(it) }
            } finally {
                _refreshing.value = false
            }
        }
    }
}
