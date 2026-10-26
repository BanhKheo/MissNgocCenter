package com.missngoc.mobile.ui.results

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.remote.GradingRunDto
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.ui.refreshErrorMessage
import com.missngoc.mobile.ui.students.StudentItem
import com.missngoc.mobile.util.Event
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ResultsViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {
    private val repository = application.appContainer.submissionRepository
    private val examId: String = checkNotNull(savedState["examId"])

    private val _run = MutableLiveData<GradingRunDto?>()
    val run: LiveData<GradingRunDto?> = _run

    private val _rows = MutableLiveData<List<SubmissionRowDto>>(emptyList())
    val rows: LiveData<List<SubmissionRowDto>> = _rows

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    private val _message = MutableLiveData<Event<String>>()
    val message: LiveData<Event<String>> = _message

    private var polling: Job? = null

    fun refresh() {
        viewModelScope.launch {
            try {
                load()
            } catch (e: Exception) {
                getApplication<Application>().refreshErrorMessage(e)?.let { _message.value = Event(it) }
            }
        }
    }

    fun startGrading(regrade: Boolean) {
        viewModelScope.launch {
            _busy.value = true
            try {
                _run.value = repository.startGrading(examId, regrade)
                pollUntilFinished()
            } catch (e: Exception) {
                _message.value = Event(e.toUserMessage()) // e.g. answer key missing, nothing new to grade
            } finally {
                _busy.value = false
            }
        }
    }

    private suspend fun load() {
        _rows.value = repository.submissionRows(examId)
        _run.value = repository.latestRun(examId)
        if (_run.value?.finished == false) pollUntilFinished()
    }

    /** The worker grades in the background; ask for progress every 3 seconds until it's done. */
    private fun pollUntilFinished() {
        if (polling?.isActive == true) return
        polling = viewModelScope.launch {
            while (isActive) {
                delay(POLL_MS)
                try {
                    val run = repository.latestRun(examId)
                    _rows.value = repository.submissionRows(examId) // scores appear one by one
                    _run.value = run
                    if (run == null || run.finished) break
                } catch (e: Exception) {
                    break
                }
            }
        }
    }

    private companion object {
        const val POLL_MS = 3_000L
    }
}

fun SubmissionRowDto.toItem() = StudentItem(
    studentId = studentId,
    studentCode = studentCode,
    fullName = fullName,
    serverStatus = status,
    score = score,
    imageCount = imageCount,
)
