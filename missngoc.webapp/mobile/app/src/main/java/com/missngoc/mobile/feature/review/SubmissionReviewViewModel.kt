package com.missngoc.mobile.feature.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.SubmissionDetailDto
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.data.remote.httpCode
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.ReviewSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReviewUiState(
    val submissionId: String,
    val detail: SubmissionDetailDto? = null,
    /** Failed to load: kept with the old paper as a warning, alone as an error. */
    val error: String? = null,
    val refreshing: Boolean = false,
    val saving: Boolean = false,
    val canEdit: Boolean = false,
    val onlyUncertain: Boolean = true,
    /** The question whose correction sheet is open. */
    val openQ: Int? = null,
    /** What is typed in "Chữ học sinh viết", kept across rotation. */
    val draft: String = "",
) {
    val shown get() = detail?.let { shownAnswers(it.answers, onlyUncertain) }.orEmpty()
    val openAnswer get() = openQ?.let { q -> detail?.answers?.firstOrNull { it.q == q } }
}

sealed interface ReviewEvent {
    data class Message(val text: UiText, val warning: Boolean = false) : ReviewEvent

    /** No paper left: leave Duyệt bài. */
    data object Finished : ReviewEvent
}

/**
 * Duyệt bài (web: SubmissionReviewPage.tsx): one paper, corrected one answer at a time; "Duyệt xong" keeps the
 * rest as read and opens the next paper. Each change sends If-Match with the paper's version; on 412 the paper is
 * reloaded. Without GRD.USER ([canEdit] false) the paper is only shown.
 */
class SubmissionReviewViewModel(
    private val examId: String,
    firstSubmissionId: String,
    private val handle: SavedStateHandle,
    private val source: ReviewSource,
    canEdit: Boolean,
) : ViewModel() {
    private val _state = MutableStateFlow(
        ReviewUiState(
            submissionId = handle[KEY_CURRENT] ?: firstSubmissionId,
            canEdit = canEdit,
            onlyUncertain = handle[KEY_ONLY] ?: true,
            openQ = handle[KEY_OPEN],
            draft = handle[KEY_DRAFT] ?: "",
        )
    )
    val uiState: StateFlow<ReviewUiState> = _state.asStateFlow()

    private val _events = Channel<ReviewEvent>(Channel.BUFFERED)
    val events: Flow<ReviewEvent> = _events.receiveAsFlow()

    private var rows: List<SubmissionRowDto> = emptyList()

    init {
        viewModelScope.launch { source.rows(examId).filterNotNull().collect { rows = it } }
        viewModelScope.launch { runCatching { source.refreshRows(examId) } }
        viewModelScope.launch { load() }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val id = _state.value.submissionId
        try {
            val detail = source.detail(id)
            if (_state.value.submissionId == id) _state.update { it.copy(detail = detail, error = null, refreshing = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = e.toUserMessage(), refreshing = false) }
        }
    }

    fun setOnlyUncertain(on: Boolean) {
        handle[KEY_ONLY] = on
        _state.update { it.copy(onlyUncertain = on) }
    }

    fun openCell(q: Int) {
        val state = _state.value
        if (!state.canEdit || state.saving) return
        val answer = state.detail?.answers?.firstOrNull { it.q == q } ?: return
        val draft = answer.finalChoice.orEmpty()
        handle[KEY_OPEN] = q
        handle[KEY_DRAFT] = draft
        _state.update { it.copy(openQ = q, draft = draft) }
    }

    fun closeSheet() {
        handle[KEY_OPEN] = null
        _state.update { it.copy(openQ = null) }
    }

    fun setDraft(text: String) {
        val clipped = text.take(MAX_TEXT_ANSWER)
        handle[KEY_DRAFT] = clipped
        _state.update { it.copy(draft = clipped) }
    }

    /** A choice letter, or null for "–". One tap saves and closes the sheet. */
    fun choose(q: Int, choice: String?) = change { detail -> source.setAnswer(detail.id, detail.version, q, choice) }

    /** "Lưu" of a text answer: what the student wrote, spelling mistakes included; empty is blank. */
    fun saveText(q: Int) {
        val value = normalizeTextAnswer(_state.value.draft)
        change { detail -> source.setAnswer(detail.id, detail.version, q, value) }
    }

    fun setVersionCode(code: String) {
        if (code == _state.value.detail?.versionCode) return
        change { detail -> source.setVersionCode(detail.id, detail.version, code) }
    }

    private fun change(send: suspend (SubmissionDetailDto) -> SubmissionDetailDto) {
        val state = _state.value
        val detail = state.detail ?: return
        if (!state.canEdit || state.saving) return
        closeSheet()
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                val updated = send(detail)
                _state.update { it.copy(detail = updated, saving = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(saving = false) }
                handleError(e)
            }
        }
    }

    /** "Duyệt xong": "Đã duyệt bài của {name}", then the next paper, or "Đã duyệt hết bài cần duyệt". */
    fun confirm() {
        val state = _state.value
        val detail = state.detail ?: return
        if (!state.canEdit || state.saving || !canConfirm(detail)) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                val done = source.confirm(detail.id, detail.version)
                _state.update { it.copy(detail = done) }
                _events.send(ReviewEvent.Message(UiText.Res(R.string.review_done_for, listOf(done.student?.fullName ?: detail.student?.fullName.orEmpty()))))
                val fresh = runCatching { source.refreshRows(examId) }.getOrDefault(rows)
                _state.update { it.copy(saving = false) }
                val next = nextToReview(fresh, detail.id)
                if (next != null) {
                    open(next)
                } else {
                    _events.send(ReviewEvent.Message(UiText.Res(R.string.review_all_done)))
                    _events.send(ReviewEvent.Finished)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(saving = false) }
                handleError(e)
            }
        }
    }

    /** "Bỏ qua": the next paper waiting, without changing this one. */
    fun skip() {
        if (_state.value.saving) return
        val next = nextToReview(rows, _state.value.submissionId)
        if (next != null) open(next) else viewModelScope.launch { _events.send(ReviewEvent.Finished) }
    }

    private fun open(id: String) {
        handle[KEY_CURRENT] = id
        handle[KEY_ONLY] = true
        handle[KEY_OPEN] = null
        _state.update { it.copy(submissionId = id, detail = null, error = null, onlyUncertain = true, openQ = null, draft = "") }
        viewModelScope.launch { load() }
    }

    private suspend fun handleError(e: Exception) {
        if (e.httpCode() == 412) {
            _events.send(ReviewEvent.Message(UiText.Res(R.string.review_conflict), warning = true))
            load()
        } else {
            _events.send(ReviewEvent.Message(UiText.Raw(e.toUserMessage()), warning = true))
        }
    }

    private companion object {
        const val KEY_CURRENT = "review.current"
        const val KEY_ONLY = "review.onlyUncertain"
        const val KEY_OPEN = "review.openQ"
        const val KEY_DRAFT = "review.draft"
    }
}
