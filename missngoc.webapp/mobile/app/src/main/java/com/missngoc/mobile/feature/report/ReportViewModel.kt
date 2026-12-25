package com.missngoc.mobile.feature.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.QuestionStatsVersionDto
import com.missngoc.mobile.data.remote.ReportDto
import com.missngoc.mobile.data.remote.ReportRowDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.ExportedFile
import com.missngoc.mobile.data.repository.GradebookSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReportUiState(
    /** GRD.USER: a row opens Duyệt bài. */
    val canReview: Boolean = false,
    val report: ReportDto? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val exporting: Boolean = false,
)

sealed interface ReportEvent {
    data class Message(val text: UiText) : ReportEvent
    data class OpenPaper(val submissionId: String) : ReportEvent
    data class Exported(val file: ExportedFile) : ReportEvent
}

/** Bảng điểm (web: ReportPage.tsx): the grid the Excel file is drawn from, its summary, and "Xuất Excel". */
class ReportViewModel(
    private val examId: String,
    private val source: GradebookSource,
    canReview: Boolean,
) : ViewModel() {
    private val _state = MutableStateFlow(ReportUiState(canReview = canReview))
    val uiState: StateFlow<ReportUiState> = _state.asStateFlow()

    private val _events = Channel<ReportEvent>(Channel.BUFFERED)
    val events: Flow<ReportEvent> = _events.receiveAsFlow()

    private var loadJob: Job? = null

    /** On start and on each return to the front (a paper reviewed meanwhile changes the grid). */
    fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val report = source.report(examId)
                _state.update { it.copy(report = report, error = null, loading = false, refreshing = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.toUserMessage(), loading = false, refreshing = false) }
            }
        }
    }

    fun refresh() {
        _state.update { it.copy(refreshing = true) }
        reload()
    }

    fun openRow(row: ReportRowDto) {
        if (!canOpenRow(row, _state.value.canReview)) return
        val id = row.submissionId ?: return
        viewModelScope.launch { _events.send(ReportEvent.OpenPaper(id)) }
    }

    fun export() {
        if (_state.value.exporting) return
        _state.update { it.copy(exporting = true) }
        viewModelScope.launch {
            try {
                _events.send(ReportEvent.Exported(source.reportFile(examId)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(ReportEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(exporting = false) }
            }
        }
    }
}

data class StatsUiState(
    val versions: List<QuestionStatsVersionDto>? = null,
    val error: String? = null,
)

/**
 * Thống kê câu sai (web: QuestionStats.tsx), on Bài kiểm tra and in Bảng điểm. It loads when its tab is first shown,
 * as the web's `enabled={tab === 'stats'}`, and again on each return to the front.
 */
class StatsViewModel(
    private val examId: String,
    private val source: GradebookSource,
    /** Answer keys saved on Đáp án: the statistics change, so they reload once loaded. */
    keyChanges: Flow<Int> = emptyFlow(),
) : ViewModel() {
    private val _state = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch { keyChanges.drop(1).collect { if (_state.value.versions != null || _state.value.error != null) reload() } }
    }

    fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val list = source.stats(examId)
                _state.update { it.copy(versions = list, error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.toUserMessage()) }
            }
        }
    }
}
