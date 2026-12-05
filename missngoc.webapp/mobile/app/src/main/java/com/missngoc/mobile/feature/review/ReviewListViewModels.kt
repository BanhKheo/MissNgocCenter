package com.missngoc.mobile.feature.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.OpenExamsSource
import com.missngoc.mobile.data.repository.ReviewSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A list loaded from the server: null before the first load; [error] with old data kept is a warning. */
data class LoadedList<T>(
    val items: List<T>? = null,
    val error: String? = null,
    val refreshing: Boolean = false,
)

/** Shared refresh logic: one call at a time, errors kept for the banner, data kept on failure. */
private suspend fun <T> MutableStateFlow<LoadedList<T>>.load(fetch: suspend () -> Unit) {
    try {
        fetch()
        update { it.copy(error = null, refreshing = false) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        update { it.copy(error = e.toUserMessage(), refreshing = false) }
    }
}

/** Cần duyệt tab (web: ReviewBell.tsx): open exams with papers to review. */
class ReviewInboxViewModel(private val source: OpenExamsSource) : ViewModel() {
    private val _state = MutableStateFlow(LoadedList<ExamDto>())
    val uiState: StateFlow<LoadedList<ExamDto>> = _state.asStateFlow()

    init {
        viewModelScope.launch { source.exams.filterNotNull().collect { list -> _state.update { it.copy(items = examsToReview(list)) } } }
    }

    /** On start and on return to the front. */
    suspend fun reload() = _state.load { source.refresh() }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch { reload() }
    }
}

data class ReviewQueueUiState(
    val examTitle: String? = null,
    val list: LoadedList<SubmissionRowDto> = LoadedList(),
) {
    val queue: List<SubmissionRowDto>? get() = list.items?.let(::reviewQueue)
}

/** Bài cần duyệt (web: ReviewQueuePage.tsx): the papers of one exam waiting for review. */
class ReviewQueueViewModel(
    private val examId: String,
    private val loadExam: suspend (String) -> ExamDto,
    private val source: ReviewSource,
) : ViewModel() {
    private val list = MutableStateFlow(LoadedList<SubmissionRowDto>())
    private val _state = MutableStateFlow(ReviewQueueUiState())
    val uiState: StateFlow<ReviewQueueUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { source.rows(examId).filterNotNull().collect { rows -> list.update { it.copy(items = rows) } } }
        viewModelScope.launch { list.collect { l -> _state.update { it.copy(list = l) } } }
        viewModelScope.launch { runCatching { loadExam(examId) }.onSuccess { exam -> _state.update { it.copy(examTitle = exam.title) } } }
    }

    /** On start and on return to the front (after a paper is reviewed). */
    suspend fun reload() = list.load { source.refreshRows(examId) }

    fun refresh() {
        if (list.value.refreshing) return
        list.update { it.copy(refreshing = true) }
        viewModelScope.launch { reload() }
    }
}
