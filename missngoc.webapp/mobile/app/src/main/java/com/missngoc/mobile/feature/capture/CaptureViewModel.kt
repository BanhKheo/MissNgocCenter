package com.missngoc.mobile.feature.capture

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.core.util.matches
import com.missngoc.mobile.data.local.entity.ClassEntity
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.SessionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CaptureUiState(
    val userId: String? = null,
    /** False until the first download of the classes has ended (or saved ones exist). */
    val classesLoaded: Boolean = false,
    val classes: List<ClassEntity> = emptyList(),
    val classesError: String? = null,
    val classId: String? = null,
    val exams: List<ExamEntity> = emptyList(),
    val examsLoaded: Boolean = false,
    val examId: String? = null,
    /** Null before the first download for this exam. */
    val rows: List<SubmissionRowDto>? = null,
    /** The rows are the saved names, status not known ("Chưa rõ"). */
    val offline: Boolean = false,
    val rowsError: String? = null,
    val refreshing: Boolean = false,
    /** Photos of this account still on the phone, every exam. */
    val pending: List<PendingUpload> = emptyList(),
    val search: String = "",
    val confirmDiscard: PendingUpload? = null,
    /** The upload worker is sending right now ("Thử ngay" shows it). */
    val sending: Boolean = false,
) {
    val exam: ExamEntity? get() = exams.firstOrNull { it.id == examId }

    fun hasImage(row: SubmissionRowDto): Boolean = examId != null && hasImage(row, pending, examId)

    fun phone(row: SubmissionRowDto): PhoneState = if (examId == null) PhoneState.None else phoneState(pending, examId, row.studentId)

    val progress: CaptureProgress get() = captureProgress(rows.orEmpty(), ::hasImage)

    val shown: List<SubmissionRowDto> get() = rows.orEmpty().filter { matches(search, it.fullName, it.studentCode) }

    val queue: QueueSummary get() = queueSummary(pending)
}

/**
 * Chụp bài (web: CapturePage.tsx): class and exam from Room (so it works offline), the exam's students from the
 * server every 15 s while shown, and the photos still on the phone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CaptureViewModel(application: Application) : AndroidViewModel(application) {
    private val container = application.appContainer
    private val classes = container.classRepository
    private val exams = container.examRepository
    private val papers = container.submissionRepository
    private val uploads = container.uploadRepository
    private val preferences = container.preferences
    private val links = container.links

    private val _state = MutableStateFlow(CaptureUiState())
    val uiState: StateFlow<CaptureUiState> = _state.asStateFlow()

    private val _openStudent = Channel<Pair<String, String>>(Channel.BUFFERED)

    /** Exam and student to open at once, asked by Bài làm's "Chụp bài". */
    val openStudent: Flow<Pair<String, String>> = _openStudent.receiveAsFlow()

    private var examsJob: Job? = null
    private var rowsJob: Job? = null

    /** A request from an exam ("Tải cả xấp ảnh", a notification) is being opened: no default choice meanwhile. */
    private var opening = false

    init {
        val user = container.authRepository.state.map { (it as? SessionState.SignedIn)?.user?.id }.distinctUntilChanged()
        viewModelScope.launch {
            user.flatMapLatest { id ->
                _state.update { it.copy(userId = id) }
                if (id == null) emptyFlow() else uploads.observe(id)
            }.collect { pending -> _state.update { it.copy(pending = pending) } }
        }
        viewModelScope.launch {
            uploads.workStatus().asFlow().collect { infos ->
                _state.update { s -> s.copy(sending = infos.any { it.state == WorkInfo.State.RUNNING }) }
            }
        }
        viewModelScope.launch {
            classes.observeClasses().collect { list ->
                _state.update { it.copy(classes = list, classesLoaded = it.classesLoaded || list.isNotEmpty()) }
                chooseClass(list)
            }
        }
        viewModelScope.launch {
            links.captureExam.filterNotNull().collect { examId -> openExam(examId) }
        }
        viewModelScope.launch { refreshClasses() }
    }

    private suspend fun refreshClasses() {
        try {
            classes.refreshClasses()
            _state.update { it.copy(classesError = null) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(classesError = e.toUserMessage()) }
        } finally {
            _state.update { it.copy(classesLoaded = true) }
        }
    }

    /** Last used on this phone, else the first. */
    private suspend fun chooseClass(list: List<ClassEntity>) {
        if (opening || list.isEmpty()) return
        val current = _state.value.classId
        if (current != null && list.any { it.id == current }) return
        val saved = preferences.captureClass()
        selectClass(list.firstOrNull { it.id == saved }?.id ?: list.first().id)
    }

    fun selectClass(classId: String) {
        if (classId == _state.value.classId) return
        _state.update { it.copy(classId = classId, exams = emptyList(), examsLoaded = false, examId = null, rows = null, rowsError = null, offline = false) }
        rowsJob?.cancel()
        examsJob?.cancel()
        examsJob = viewModelScope.launch {
            launch {
                runCatching { classes.refreshExams(classId) }.onFailure { if (it is CancellationException) throw it }
                _state.update { it.copy(examsLoaded = true) }
            }
            classes.observeExams(classId).map(::capturable).collect { list ->
                _state.update { it.copy(exams = list, examsLoaded = it.examsLoaded || list.isNotEmpty()) }
                if (!opening) chooseExam(classId, list)
            }
        }
        viewModelScope.launch { preferences.rememberCapture(classId, null) }
    }

    private suspend fun chooseExam(classId: String, list: List<ExamEntity>) {
        val current = _state.value.examId
        if (current != null && list.any { it.id == current }) return
        val choice = defaultExam(list, preferences.captureExam(classId)) ?: return
        selectExam(choice.id)
    }

    fun selectExam(examId: String) {
        val classId = _state.value.classId ?: return
        if (examId == _state.value.examId) return
        _state.update { it.copy(examId = examId, rows = null, rowsError = null, offline = false, search = "") }
        viewModelScope.launch { preferences.rememberCapture(classId, examId) }
        rowsJob?.cancel()
        rowsJob = viewModelScope.launch {
            papers.rows(examId).filterNotNull().collect { rows ->
                _state.update { if (it.examId == examId) it.copy(rows = rows, offline = false, rowsError = null) else it }
            }
        }
        viewModelScope.launch { refreshRows() }
    }

    /** Chụp bài for one exam (web: `/capture?examId=`): its class and the exam, whatever was chosen before. */
    private suspend fun openExam(examId: String) {
        opening = true
        try {
            val classId = runCatching { exams.exam(examId).classRef?.id }.getOrNull()
                ?: exams.observeSaved(examId).first()?.classId
            if (classId != null) {
                runCatching { classes.refreshExams(classId) }
                selectClass(classId)
                _state.update { it.copy(examsLoaded = true) }
                val list = classes.observeExams(classId).map(::capturable).first()
                if (list.any { it.id == examId }) {
                    selectExam(examId)
                    links.takeCaptureStudent()?.let { _openStudent.send(examId to it) }
                } else {
                    chooseExam(classId, list)
                }
            }
        } finally {
            opening = false
            links.captureHandled()
        }
    }

    /** Runs while the screen is shown: the students' status every 15 s, as the web. */
    suspend fun keepFresh() {
        while (true) {
            refreshRows()
            delay(POLL_MS)
        }
    }

    private suspend fun refreshRows() {
        val state = _state.value
        val examId = state.examId ?: return
        try {
            papers.refreshRows(examId, state.classId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = e.toUserMessage()
            val classId = state.classId
            val saved = if (_state.value.rows == null && classId != null) papers.savedStudents(classId) else emptyList()
            _state.update {
                if (it.examId != examId) it
                else if (it.rows == null && saved.isNotEmpty()) it.copy(rows = offlineRows(saved), offline = true, rowsError = message)
                else it.copy(rowsError = message)
            }
        }
    }

    /** Pull to refresh: classes, exams and students. */
    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            refreshClasses()
            _state.value.classId?.let { id -> runCatching { classes.refreshExams(id) } }
            refreshRows()
            _state.update { it.copy(refreshing = false) }
        }
    }

    fun search(text: String) = _state.update { it.copy(search = text) }

    /** "Thử ngay": refused photos go back to the queue and the queue runs now. */
    fun retryAll() {
        val userId = _state.value.userId ?: return
        viewModelScope.launch { uploads.retryAll(userId) }
    }

    fun askDiscard(upload: PendingUpload) = _state.update { it.copy(confirmDiscard = upload) }

    fun dismissDiscard() = _state.update { it.copy(confirmDiscard = null) }

    /** "Bỏ ảnh này": the photo exists nowhere else, so the screen asked first. */
    fun confirmDiscard() {
        val upload = _state.value.confirmDiscard ?: return
        _state.update { it.copy(confirmDiscard = null) }
        viewModelScope.launch { uploads.discard(upload) }
    }

    private companion object {
        const val POLL_MS = 15_000L
    }
}
