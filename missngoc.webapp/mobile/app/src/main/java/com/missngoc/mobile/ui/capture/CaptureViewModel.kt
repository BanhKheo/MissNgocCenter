package com.missngoc.mobile.ui.capture

import android.app.Application
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.util.Event
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class CaptureViewModel(application: Application, private val savedState: SavedStateHandle) : AndroidViewModel(application) {
    private val repository = application.appContainer.submissionRepository
    private val examId: String = checkNotNull(savedState["examId"])
    private val studentId: String = checkNotNull(savedState["studentId"])

    val uploads: LiveData<List<PendingUpload>> = repository.pendingForStudent(examId, studentId)

    private val _serverImageCount = MutableLiveData(savedState.get<Int>("serverImageCount") ?: 0)
    val serverImageCount: LiveData<Int> = _serverImageCount

    private val _saving = MutableLiveData(false)
    val saving: LiveData<Boolean> = _saving

    private val _message = MutableLiveData<Event<String>>()
    val message: LiveData<Event<String>> = _message

    /** Where the camera app writes the full-size photo. Kept in SavedStateHandle in case Android kills the app meanwhile. */
    fun newCameraUri(): Uri {
        val app = getApplication<Application>()
        val file = File(File(app.cacheDir, "camera"), "${UUID.randomUUID()}.jpg").apply { parentFile?.mkdirs() }
        savedState[KEY_CAMERA_FILE] = file.path
        return FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
    }

    fun onPhotoTaken(success: Boolean) {
        val path = savedState.get<String>(KEY_CAMERA_FILE) ?: return
        savedState.remove<String>(KEY_CAMERA_FILE)
        val file = File(path)
        viewModelScope.launch {
            if (success) save(Uri.fromFile(file))
            withContext(Dispatchers.IO) { file.delete() }
        }
    }

    fun onPhotoPicked(uri: Uri?) {
        if (uri != null) viewModelScope.launch { save(uri) }
    }

    /** Called when a photo leaves the queue, which usually means it reached the server. */
    fun refreshServerCount() {
        viewModelScope.launch {
            try {
                repository.submissionRows(examId).find { it.studentId == studentId }?.let {
                    _serverImageCount.value = it.imageCount
                }
            } catch (e: Exception) {
                // Offline: keep the last known count
            }
        }
    }

    fun retry(upload: PendingUpload) {
        viewModelScope.launch { repository.retry(upload) }
    }

    fun discard(upload: PendingUpload) {
        viewModelScope.launch { repository.discard(upload) }
    }

    private suspend fun save(uri: Uri) {
        _saving.value = true
        try {
            repository.addPhoto(uri, examId, studentId)
            _message.value = Event(getApplication<Application>().getString(R.string.photo_saved))
        } catch (e: Exception) {
            _message.value = Event(e.message ?: "Không lưu được ảnh")
        } finally {
            _saving.value = false
        }
    }

    private companion object {
        const val KEY_CAMERA_FILE = "cameraFile"
    }
}
