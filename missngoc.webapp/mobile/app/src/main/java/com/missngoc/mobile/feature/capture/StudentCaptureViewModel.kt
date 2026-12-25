package com.missngoc.mobile.feature.capture

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.navigation.StudentCaptureRoute
import com.missngoc.mobile.core.util.CropRect
import com.missngoc.mobile.core.util.PhotoWarning
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.remote.SubmissionImage
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.PaperSource
import com.missngoc.mobile.data.repository.PhotoSender
import com.missngoc.mobile.data.repository.PhotoTarget
import com.missngoc.mobile.data.repository.PreparedPhoto
import com.missngoc.mobile.data.repository.SendResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class StudentCaptureUiState(
    val examId: String,
    val studentId: String,
    val exam: ExamEntity? = null,
    val rows: List<SubmissionRowDto>? = null,
    val pending: List<PendingUpload> = emptyList(),
    val lastSavedId: String? = null,
    val lastSavedName: String? = null,
    val loadError: String? = null,
    val preparing: Boolean = false,
    /** The check step: a photo taken or chosen, with its crop frame. */
    val photo: PreparedPhoto? = null,
    val crop: CropRect = CropRect.FULL,
    val sending: Boolean = false,
    val progress: Int = 0,
    /** The server's refusal, shown on the check step as on the web. */
    val refused: String? = null,
    val images: List<SubmissionImage> = emptyList(),
    /** Vắng, delete or move is being sent. */
    val working: Boolean = false,
    val moveImageId: String? = null,
    val moveTo: String? = null,
    val deleteImageId: String? = null,
) {
    val row: SubmissionRowDto? get() = rows?.firstOrNull { it.studentId == studentId }
    val absent: Boolean get() = row?.status == SubmissionStatus.ABSENT
    val busy: Boolean get() = row?.let { photoBusy(it.status) } == true

    /** Photo buttons are off while the paper is graded and for an absent student. */
    val canShoot: Boolean get() = row != null && !busy && !absent && !sending
    val hasWaitingPhoto: Boolean get() = pending.any { it.examId == examId && it.studentId == studentId }
    val showLastSaved: Boolean get() = lastSavedId != null && lastSavedId != studentId
    val others: List<SubmissionRowDto> get() = rows.orEmpty().filter { it.studentId != studentId }
}

sealed interface StudentCaptureEvent {
    data class Message(val text: UiText) : StudentCaptureEvent

    /** Replace this screen with another student, keeping "Vừa lưu ảnh cho" from [lastSavedId]. */
    data class Open(val studentId: String, val lastSavedId: String?, val lastSavedName: String?) : StudentCaptureEvent

    /** Nobody left: back to the list. */
    data object Back : StudentCaptureEvent
}

/**
 * Chụp một học sinh (web: StudentCapture.tsx). The camera `Uri`, the photo on the check step and its crop frame are
 * kept in [handle], so rotation and process death keep them.
 */
class StudentCaptureViewModel(
    private val args: StudentCaptureRoute,
    private val handle: SavedStateHandle,
    private val photos: PhotoSender,
    private val papers: PaperSource,
    exam: Flow<ExamEntity?>,
    pending: Flow<List<PendingUpload>>,
) : ViewModel() {
    private val _state = MutableStateFlow(
        StudentCaptureUiState(
            examId = args.examId,
            studentId = args.studentId,
            lastSavedId = args.lastSavedId,
            lastSavedName = args.lastSavedName,
            photo = restoredPhoto(),
            crop = handle.get<FloatArray>(KEY_CROP)?.let { CropRect(it[0], it[1], it[2], it[3]) } ?: CropRect.FULL,
        )
    )
    val uiState: StateFlow<StudentCaptureUiState> = _state.asStateFlow()

    private val _events = Channel<StudentCaptureEvent>(Channel.BUFFERED)
    val events: Flow<StudentCaptureEvent> = _events.receiveAsFlow()

    /** Where the camera app writes the photo; the screen makes it, this keeps it across process death. */
    var cameraUri: Uri?
        get() = handle.get<String>(KEY_CAMERA)?.let(Uri::parse)
        set(value) {
            handle[KEY_CAMERA] = value?.toString()
        }

    init {
        viewModelScope.launch { exam.collect { e -> _state.update { it.copy(exam = e) } } }
        viewModelScope.launch { pending.collect { p -> _state.update { it.copy(pending = p) } } }
        viewModelScope.launch {
            papers.rows(args.examId).filterNotNull().collect { rows -> _state.update { it.copy(rows = rows, loadError = null) } }
        }
        // The uploaded pages: again whenever the number of pages changes
        viewModelScope.launch {
            _state.map { it.row?.let { r -> r.submissionId to r.imageCount } }
                .distinctUntilChanged()
                .collect { key -> loadImages(key?.first, key?.second ?: 0) }
        }
    }

    private fun restoredPhoto(): PreparedPhoto? {
        val path = handle.get<String>(KEY_PHOTO) ?: return null
        val warnings = handle.get<Array<String>>(KEY_WARNINGS).orEmpty().mapNotNull { name -> PhotoWarning.entries.firstOrNull { it.name == name } }
        return PreparedPhoto(path, warnings)
    }

    /** Runs while the screen is shown: the class's status every 15 s, as Chụp bài. */
    suspend fun keepFresh() {
        while (true) {
            refreshRows()
            delay(POLL_MS)
        }
    }

    private suspend fun refreshRows() {
        try {
            papers.refreshRows(args.examId, classId())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = e.toUserMessage()
            val classId = classId()
            if (_state.value.rows == null && classId != null) {
                val saved = papers.savedStudents(classId)
                if (saved.isNotEmpty()) _state.update { it.copy(rows = offlineRows(saved)) }
            }
            _state.update { it.copy(loadError = if (it.rows == null) message else null) }
        }
    }

    /** The saved exam has the class; it may still be loading from Room. */
    private suspend fun classId(): String? =
        _state.value.exam?.classId ?: withTimeoutOrNull(500) { _state.map { it.exam }.filterNotNull().first() }?.classId

    private suspend fun loadImages(submissionId: String?, count: Int) {
        if (submissionId == null || count == 0) {
            _state.update { it.copy(images = emptyList()) }
            return
        }
        try {
            val detail = papers.detail(submissionId)
            _state.update { it.copy(images = detail.images.sortedBy { image -> image.pageNo }) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline: the pages show again with the next refresh
        }
    }

    // ───── Taking a photo ─────

    /** The camera wrote its photo to [cameraUri], or the picker gave one. */
    fun usePhoto(source: Uri) {
        if (_state.value.preparing) return
        _state.update { it.copy(preparing = true, refused = null) }
        viewModelScope.launch {
            try {
                val prepared = photos.prepare(source)
                _state.value.photo?.let(photos::discardPrepared)
                keep(prepared, CropRect.FULL)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                send(StudentCaptureEvent.Message(UiText.Res(R.string.unreadable_photo)))
            } finally {
                _state.update { it.copy(preparing = false) }
            }
        }
    }

    private fun keep(photo: PreparedPhoto?, crop: CropRect) {
        handle[KEY_PHOTO] = photo?.path
        handle[KEY_WARNINGS] = photo?.warnings?.map { it.name }?.toTypedArray()
        handle[KEY_CROP] = floatArrayOf(crop.x, crop.y, crop.w, crop.h)
        _state.update { it.copy(photo = photo, crop = crop) }
    }

    fun setCrop(crop: CropRect) {
        handle[KEY_CROP] = floatArrayOf(crop.x, crop.y, crop.w, crop.h)
        _state.update { it.copy(crop = crop) }
    }

    /** "Chụp lại": drop the photo and go back to the buttons. */
    fun retake() {
        if (_state.value.sending) return
        _state.value.photo?.let(photos::discardPrepared)
        keep(null, CropRect.FULL)
        _state.update { it.copy(refused = null) }
    }

    /** "Dùng ảnh này": saved on the phone first, then sent with a progress bar (UI-SCREENS.md section 8). */
    fun send() {
        val state = _state.value
        val photo = state.photo ?: return
        if (state.sending) return
        val name = state.row?.fullName.orEmpty()
        val target = PhotoTarget(args.examId, state.exam?.title, args.studentId, name)
        _state.update { it.copy(sending = true, progress = 0, refused = null) }
        viewModelScope.launch {
            val result = try {
                photos.saveAndSend(photo, state.crop, target) { p -> _state.update { it.copy(progress = p) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SendResult.Refused(e.toUserMessage())
            } finally {
                _state.update { it.copy(sending = false) }
            }
            when (result) {
                SendResult.Accepted -> afterSaved(UiText.Res(R.string.saved_for, listOf(name)), name)
                SendResult.Queued -> afterSaved(UiText.Res(R.string.queued_offline), name)
                is SendResult.Refused -> _state.update { it.copy(refused = result.message) }
            }
        }
    }

    private suspend fun afterSaved(message: UiText, name: String) {
        keep(null, CropRect.FULL)
        send(StudentCaptureEvent.Message(message))
        // This student now has a photo; the next one is the next without
        val next = next()
        send(if (next == null) StudentCaptureEvent.Back else StudentCaptureEvent.Open(next.studentId, args.studentId, name))
        viewModelScope.launch { runCatching { papers.refreshRows(args.examId, _state.value.exam?.classId) } }
    }

    private fun next(): SubmissionRowDto? {
        val state = _state.value
        return nextAfter(state.rows.orEmpty(), args.studentId) { hasImage(it, state.pending, args.examId) }
    }

    /** "Học sinh tiếp theo": skip, keeping the last saved banner. */
    fun skip() {
        val next = next()
        viewModelScope.launch {
            send(if (next == null) StudentCaptureEvent.Back else StudentCaptureEvent.Open(next.studentId, args.lastSavedId, args.lastSavedName))
        }
    }

    /** "Thêm trang": back to the student just saved. */
    fun addPage() {
        val id = args.lastSavedId ?: return
        viewModelScope.launch { send(StudentCaptureEvent.Open(id, args.lastSavedId, args.lastSavedName)) }
    }

    /** "Vắng" / "Bỏ đánh vắng"; marking absent moves on, as on the web. */
    fun toggleAbsent() {
        val state = _state.value
        if (state.working || state.row == null) return
        val absent = !state.absent
        _state.update { it.copy(working = true) }
        viewModelScope.launch {
            try {
                papers.setAbsent(args.examId, args.studentId, absent)
                runCatching { papers.refreshRows(args.examId, state.exam?.classId) }
                if (absent) skip()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                send(StudentCaptureEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(working = false) }
            }
        }
    }

    // ───── Uploaded pages ─────

    fun askMove(imageId: String) = _state.update { it.copy(moveImageId = imageId, moveTo = null) }

    fun chooseMoveTarget(studentId: String) = _state.update { it.copy(moveTo = studentId) }

    fun dismissMove() = _state.update { it.copy(moveImageId = null, moveTo = null) }

    fun confirmMove() {
        val state = _state.value
        val imageId = state.moveImageId ?: return
        val to = state.moveTo ?: return
        _state.update { it.copy(moveImageId = null, moveTo = null) }
        changeImages(R.string.photo_moved) { papers.moveImage(imageId, to) }
    }

    fun askDelete(imageId: String) = _state.update { it.copy(deleteImageId = imageId) }

    fun dismissDelete() = _state.update { it.copy(deleteImageId = null) }

    fun confirmDelete() {
        val imageId = _state.value.deleteImageId ?: return
        _state.update { it.copy(deleteImageId = null) }
        changeImages(R.string.photo_deleted) { papers.deleteImage(imageId) }
    }

    private fun changeImages(done: Int, action: suspend () -> Unit) {
        if (_state.value.working) return
        _state.update { it.copy(working = true) }
        viewModelScope.launch {
            try {
                action()
                send(StudentCaptureEvent.Message(UiText.Res(done)))
                runCatching { papers.refreshRows(args.examId, _state.value.exam?.classId) }
                val row = _state.value.row
                loadImages(row?.submissionId, row?.imageCount ?: 0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                send(StudentCaptureEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(working = false) }
            }
        }
    }

    private suspend fun send(event: StudentCaptureEvent) = _events.send(event)

    /** Leaving for good (not a rotation): a photo still on the check step is not wanted. */
    override fun onCleared() {
        if (!_state.value.sending) _state.value.photo?.let(photos::discardPrepared)
    }

    companion object {
        private const val KEY_CAMERA = "cameraUri"
        private const val KEY_PHOTO = "photoPath"
        private const val KEY_WARNINGS = "photoWarnings"
        private const val KEY_CROP = "crop"
        private const val POLL_MS = 15_000L
    }
}
