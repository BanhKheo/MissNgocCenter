package com.missngoc.mobile.ui.students

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.local.entity.StudentEntity
import com.missngoc.mobile.data.local.entity.UploadStatus
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.ui.refreshErrorMessage
import com.missngoc.mobile.util.Event
import kotlinx.coroutines.launch

class StudentListViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {
    private val repository = application.appContainer.submissionRepository
    private val examId: String = checkNotNull(savedState["examId"])
    private val classId: String = checkNotNull(savedState["classId"])

    private val students: LiveData<List<StudentEntity>> = repository.students(classId)
    private val pending: LiveData<List<PendingUpload>> = repository.pendingForExam(examId)
    private val serverRows = MutableLiveData<Map<String, SubmissionRowDto>>(emptyMap())

    /** Room's students + the server's status for each + photos still waiting on this phone. */
    val items = MediatorLiveData<List<StudentItem>>().apply {
        val update = { value = combine(students.value.orEmpty(), serverRows.value.orEmpty(), pending.value.orEmpty()) }
        addSource(students) { update() }
        addSource(serverRows) { update() }
        addSource(pending) { update() }
    }

    private val _refreshing = MutableLiveData(false)
    val refreshing: LiveData<Boolean> = _refreshing

    private val _message = MutableLiveData<Event<String>>()
    val message: LiveData<Event<String>> = _message

    fun refresh() {
        viewModelScope.launch {
            _refreshing.value = true
            try {
                serverRows.value = repository.submissions(examId, classId).associateBy { it.studentId }
            } catch (e: Exception) {
                getApplication<Application>().refreshErrorMessage(e)?.let { _message.value = Event(it) }
            } finally {
                _refreshing.value = false
            }
        }
    }

    private fun combine(
        students: List<StudentEntity>,
        rows: Map<String, SubmissionRowDto>,
        pending: List<PendingUpload>,
    ): List<StudentItem> {
        val byStudent = pending.groupBy { it.studentId }
        return students.map { student ->
            val row = rows[student.id]
            val uploads = byStudent[student.id].orEmpty()
            StudentItem(
                studentId = student.id,
                studentCode = student.studentCode,
                fullName = student.fullName,
                serverStatus = row?.status,
                score = row?.score,
                imageCount = row?.imageCount ?: 0,
                waitingUploads = uploads.count { it.status == UploadStatus.PENDING },
                failedUploads = uploads.count { it.status == UploadStatus.FAILED },
            )
        }
    }
}
