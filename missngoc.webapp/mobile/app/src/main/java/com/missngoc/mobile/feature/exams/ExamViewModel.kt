package com.missngoc.mobile.feature.exams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.GradingRunDto
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.data.repository.ExportedFile
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.GradingSource
import com.missngoc.mobile.data.repository.PaperSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Starting { New, Regrade }

data class ExamUiState(
    val exam: ExamDto? = null,
    val rows: List<SubmissionRowDto>? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val run: GradingRunDto? = null,
    val starting: Starting? = null,
    val confirmRegrade: Boolean = false,
    val search: String = "",
    val status: String = ALL_STATUSES,
    val sort: PaperSort = PaperSort.Name,
    val confirmAbsent: SubmissionRowDto? = null,
    val confirmClear: SubmissionRowDto? = null,
    /** The student whose row action is being sent. */
    val working: String? = null,
    /** "Xuất Excel" of the score report is being downloaded. */
    val exporting: Boolean = false,
) {
    val running: Boolean get() = run?.finished == false
    val shown: List<SubmissionRowDto> get() = shownRows(rows.orEmpty(), search, status, sort)
}

sealed interface ExamEvent {
    data class Message(val text: UiText) : ExamEvent

    /** Grading was started: the screen may ask for the notification permission. */
    data object GradingStarted : ExamEvent

    /** "Xuất Excel": the file is in the cache; the screen asks where to save it. */
    data class Exported(val file: ExportedFile) : ExamEvent
}

/**
 * Bài kiểm tra → Bài làm (web: ExamDetailPage.tsx, GeneratePanel.tsx, SubmissionsTab.tsx): the exam, its papers,
 * and grading with progress every 2 s while shown. A watcher notifies when the run ends with the screen closed.
 */
class ExamViewModel(
    private val examId: String,
    private val loadExam: suspend (String) -> ExamDto,
    private val papers: PaperSource,
    private val grading: GradingSource,
    /** "Lưu trữ bài" / "Mở lại bài": PATCH exams/:id { status }. */
    private val setArchived: suspend (examId: String, archived: Boolean) -> Unit = { _, _ -> },
    /** "Xuất Excel" (VIEW_REPORT, AI exams): GET exams/:id/report?format=xlsx, streamed to the cache. */
    private val exportReport: suspend (examId: String) -> ExportedFile = { throw IllegalStateException() },
    /** Answer keys saved (Đáp án, AI, import): the exam and its papers reload, as the web's `refresh`. */
    keyChanges: Flow<Int> = emptyFlow(),
) : ViewModel() {
    private val _state = MutableStateFlow(ExamUiState())
    val uiState: StateFlow<ExamUiState> = _state.asStateFlow()

    private val _events = Channel<ExamEvent>(Channel.BUFFERED)
    val events: Flow<ExamEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch { keyChanges.drop(1).collect { refresh(quiet = true) } }
        viewModelScope.launch {
            papers.rows(examId).filterNotNull().collect { rows -> _state.update { it.copy(rows = rows) } }
        }
        viewModelScope.launch {
            runCatching { grading.latest(examId) }.getOrNull()?.let { run ->
                _state.update { it.copy(run = run) }
                if (_state.value.exam != null) watchIfRunning()
            }
        }
    }

    /** Runs while the screen is shown: the run's progress every 2 s while grading, the papers every 15 s. */
    suspend fun keepFresh() {
        refresh(quiet = true)
        var since = 0L
        while (true) {
            delay(RUN_POLL_MS)
            since += RUN_POLL_MS
            if (_state.value.running) {
                pollRun()
            } else if (since >= PAPERS_POLL_MS) {
                since = 0
                refresh(quiet = true)
            }
        }
    }

    private suspend fun pollRun() {
        val run = _state.value.run ?: return
        val fresh = try {
            grading.progress(examId, run.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return // the network may come back; ask again in 2 s
        }
        _state.update { it.copy(run = fresh) }
        if (fresh.finished) refresh(quiet = true)
    }

    /** "Lưu trữ bài" / "Mở lại bài", without a confirmation, as on the web; then the exam reloads. */
    fun toggleArchive() {
        val exam = _state.value.exam ?: return
        viewModelScope.launch {
            try {
                setArchived(examId, exam.isOpen)
                refresh(quiet = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(ExamEvent.Message(UiText.Raw(e.toUserMessage())))
            }
        }
    }

    fun export() {
        if (_state.value.exporting) return
        _state.update { it.copy(exporting = true) }
        viewModelScope.launch {
            try {
                _events.send(ExamEvent.Exported(exportReport(examId)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(ExamEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(exporting = false) }
            }
        }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch { refresh(quiet = false) }
    }

    private suspend fun refresh(quiet: Boolean) {
        try {
            val exam = loadExam(examId)
            val first = _state.value.exam == null
            _state.update { it.copy(exam = exam) }
            if (first) watchIfRunning()
            papers.refreshRows(examId, exam.classRef?.id)
            _state.update { it.copy(error = null) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = e.toUserMessage()) }
        } finally {
            _state.update { it.copy(loading = false, refreshing = if (quiet) it.refreshing else false) }
        }
    }

    private fun watchIfRunning() {
        val state = _state.value
        val run = state.run ?: return
        if (!run.finished) grading.watch(examId, state.exam?.title.orEmpty(), run.id)
    }

    // ───── Grading ─────

    /** "Chấm N bài mới". */
    fun gradeNew() = start(Starting.New)

    fun askRegrade() = _state.update { it.copy(confirmRegrade = true) }

    fun dismissRegrade() = _state.update { it.copy(confirmRegrade = false) }

    fun confirmRegrade() {
        _state.update { it.copy(confirmRegrade = false) }
        start(Starting.Regrade)
    }

    private fun start(kind: Starting) {
        val state = _state.value
        if (state.starting != null || state.running) return
        _state.update { it.copy(starting = kind) }
        viewModelScope.launch {
            try {
                val run = grading.start(examId, regrade = kind == Starting.Regrade)
                _state.update { it.copy(run = run) }
                grading.watch(examId, state.exam?.title.orEmpty(), run.id)
                _events.send(ExamEvent.Message(UiText.Res(R.string.grading_queued, listOf(run.total))))
                _events.send(ExamEvent.GradingStarted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(ExamEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(starting = null) }
            }
        }
    }

    // ───── Papers ─────

    fun search(text: String) = _state.update { it.copy(search = text) }

    fun setStatus(status: String) = _state.update { it.copy(status = status) }

    fun setSort(sort: PaperSort) = _state.update { it.copy(sort = sort) }

    fun clearFilters() = _state.update { it.copy(search = "", status = ALL_STATUSES) }

    /** "Đánh vắng" asks first; "Bỏ đánh vắng" does not, as on the web. */
    fun askAbsent(row: SubmissionRowDto) = _state.update { it.copy(confirmAbsent = row) }

    fun dismissAbsent() = _state.update { it.copy(confirmAbsent = null) }

    fun confirmAbsent() {
        val row = _state.value.confirmAbsent ?: return
        _state.update { it.copy(confirmAbsent = null) }
        setAbsent(row, true)
    }

    fun unmarkAbsent(row: SubmissionRowDto) = setAbsent(row, false)

    private fun setAbsent(row: SubmissionRowDto, absent: Boolean) = act(row) {
        papers.setAbsent(examId, row.studentId, absent)
        UiText.Res(if (absent) R.string.marked_absent else R.string.unmarked_absent, listOf(row.fullName))
    }

    fun askClear(row: SubmissionRowDto) = _state.update { it.copy(confirmClear = row) }

    fun dismissClear() = _state.update { it.copy(confirmClear = null) }

    /** "Xoá ảnh bài làm": every photo, one by one as the web; the result goes too. */
    fun confirmClear() {
        val row = _state.value.confirmClear ?: return
        _state.update { it.copy(confirmClear = null) }
        val submissionId = row.submissionId ?: return
        act(row) {
            papers.clearImages(submissionId)
            UiText.Res(R.string.images_cleared, listOf(row.fullName))
        }
    }

    private fun act(row: SubmissionRowDto, action: suspend () -> UiText) {
        if (_state.value.working != null) return
        _state.update { it.copy(working = row.studentId) }
        viewModelScope.launch {
            try {
                val done = action()
                _events.send(ExamEvent.Message(done))
                refresh(quiet = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(ExamEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(working = null) }
            }
        }
    }

    companion object {
        const val RUN_POLL_MS = 2_000L
        const val PAPERS_POLL_MS = 15_000L
    }
}

/** "Lượt chấm gần nhất: N bài, x đã chấm, y cần duyệt, z lỗi" (web: GeneratePanel.tsx). */
fun runSummaryParts(run: GradingRunDto): Triple<Int, Int, Int> =
    Triple(run.counts[SubmissionStatus.GRADED] ?: 0, run.counts[SubmissionStatus.NEEDS_REVIEW] ?: 0, run.counts[SubmissionStatus.FAILED] ?: 0)
