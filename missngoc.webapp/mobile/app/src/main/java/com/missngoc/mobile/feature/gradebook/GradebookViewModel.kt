package com.missngoc.mobile.feature.gradebook

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.core.util.todayDate
import com.missngoc.mobile.data.remote.GbCellDto
import com.missngoc.mobile.data.remote.GbColumnDto
import com.missngoc.mobile.data.remote.GbRowDto
import com.missngoc.mobile.data.remote.GradebookDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.CodeItem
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
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The open cell sheet: a student's row and a column. */
data class GbSheet(val rowKey: String, val colKey: String)

/** "Thêm buổi học": Ngày học and Ghi chú. */
data class SessionDraft(val date: String, val note: String = "")

data class GradebookUiState(
    /** EDIT_SESSIONS: attendance, homework, manual scores, sessions. */
    val canEdit: Boolean = false,
    /** ATT.USER or EXAM.AD: "Thêm cột điểm". */
    val canAddExam: Boolean = false,
    val today: String = "",
    /** False: "Cả khoá"; true: "Theo tháng" with [month] ("yyyy-MM"). */
    val monthMode: Boolean = false,
    val month: String = "",
    val gradebook: GradebookDto? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    /** The last load failed: shown over what is already on screen. */
    val error: String? = null,
    val sheet: GbSheet? = null,
    /** The score being typed in the sheet. */
    val scoreText: String = "",
    val confirmDelete: GbColumnDto? = null,
    val sessionDraft: SessionDraft? = null,
    val addingSession: Boolean = false,
    val exporting: Boolean = false,
) {
    /** from and to of a month; null for the whole course. */
    val range: Pair<String, String>? get() = if (monthMode) monthRange(month) else null
    val sheetColumn: GbColumnDto? get() = sheet?.let { s -> gradebook?.columns?.firstOrNull { it.key == s.colKey } }
    val sheetRow: GbRowDto? get() = sheet?.let { s -> gradebook?.rows?.firstOrNull { it.key == s.rowKey } }
    val sheetCell: GbCellDto? get() = sheetColumn?.let { col -> sheetRow?.cells?.get(col.key) }
    val previousRow: String? get() = neighbor(-1)
    val nextRow: String? get() = neighbor(1)

    private fun neighbor(step: Int): String? {
        val g = gradebook ?: return null
        val s = sheet ?: return null
        val col = sheetColumn ?: return null
        return neighborRow(g, col, s.rowKey, step, canEdit)
    }
}

sealed interface GradebookEvent {
    data class Message(val text: UiText) : GradebookEvent
    data class OpenReview(val examId: String, val submissionId: String) : GradebookEvent
    data class OpenExam(val examId: String) : GradebookEvent
    /** "Thêm cột điểm": a manual exam; [date] null keeps the form's default (today). */
    data class AddExam(val date: String?) : GradebookEvent
    data class Exported(val file: ExportedFile) : GradebookEvent
}

/**
 * Sổ điểm (web: GradebookPage.tsx). Codes change on screen at once, then the gradebook reloads so totals, averages
 * and ranks are counted again by the server. The period and the open sheet live in [handle].
 */
class GradebookViewModel(
    private val classId: String,
    private val handle: SavedStateHandle,
    private val source: GradebookSource,
    canEdit: Boolean,
    canAddExam: Boolean,
    private val today: () -> String = ::todayDate,
) : ViewModel() {
    private val _state = MutableStateFlow(
        GradebookUiState(
            canEdit = canEdit,
            canAddExam = canAddExam,
            today = today(),
            monthMode = handle[KEY_MONTH_MODE] ?: false,
            month = handle[KEY_MONTH] ?: monthOf(today()),
            sheet = handle.get<String>(KEY_SHEET_ROW)?.let { row -> handle.get<String>(KEY_SHEET_COL)?.let { GbSheet(row, it) } },
            scoreText = handle[KEY_SCORE] ?: "",
        )
    )
    val uiState: StateFlow<GradebookUiState> = _state.asStateFlow()

    private val _events = Channel<GradebookEvent>(Channel.BUFFERED)
    val events: Flow<GradebookEvent> = _events.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        reload()
        // Saved here or elsewhere (Buổi học, an exam added from here): count again
        viewModelScope.launch { source.changes.drop(1).collect { reload() } }
    }

    fun refresh() {
        _state.update { it.copy(refreshing = true) }
        reload()
    }

    private fun reload() {
        loadJob?.cancel()
        _state.update { it.copy(loading = true) }
        val range = _state.value.range
        loadJob = viewModelScope.launch {
            try {
                val g = source.gradebook(classId, range?.first, range?.second)
                _state.update { it.copy(gradebook = g, error = null, loading = false, refreshing = false, today = today()) }
                keepSheetValid()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.toUserMessage(), loading = false, refreshing = false) }
            }
        }
    }

    // ───── Period ─────

    /** "Cả khoá" / "Theo tháng"; Theo tháng starts on this month, as the web. */
    fun setMonthMode(on: Boolean) {
        if (on == _state.value.monthMode) return
        val month = monthOf(today())
        handle[KEY_MONTH_MODE] = on
        handle[KEY_MONTH] = month
        _state.update { it.copy(monthMode = on, month = month) }
        closeSheet()
        reload()
    }

    fun setMonth(month: String) {
        if (month == _state.value.month) return
        handle[KEY_MONTH] = month
        _state.update { it.copy(month = month) }
        closeSheet()
        reload()
    }

    // ───── Cells ─────

    /** An editable cell opens its sheet; an AI score with a result opens Duyệt bài; anything else does nothing. */
    fun tapCell(rowKey: String, colKey: String) {
        val s = _state.value
        val g = s.gradebook ?: return
        val col = g.columns.firstOrNull { it.key == colKey } ?: return
        val row = g.rows.firstOrNull { it.key == rowKey } ?: return
        val cell = row.cells[colKey]
        when {
            isEditable(col, row, s.canEdit) -> openSheet(GbSheet(rowKey, colKey), cell)
            opensReview(col, cell) -> {
                val examId = col.examId ?: return
                val submissionId = cell?.submissionId ?: return
                viewModelScope.launch { _events.send(GradebookEvent.OpenReview(examId, submissionId)) }
            }
        }
    }

    /** The sheet's arrows: the previous or next student in the same column. */
    fun moveSheet(step: Int) {
        val s = _state.value
        val target = if (step < 0) s.previousRow else s.nextRow
        val col = s.sheetColumn ?: return
        if (target == null) return
        openSheet(GbSheet(target, col.key), s.gradebook?.rows?.firstOrNull { it.key == target }?.cells?.get(col.key))
    }

    private fun openSheet(sheet: GbSheet, cell: GbCellDto?) {
        handle[KEY_SHEET_ROW] = sheet.rowKey
        handle[KEY_SHEET_COL] = sheet.colKey
        setScoreText(scoreTextOf(cell))
        _state.update { it.copy(sheet = sheet) }
    }

    fun closeSheet() {
        handle.remove<String>(KEY_SHEET_ROW)
        handle.remove<String>(KEY_SHEET_COL)
        _state.update { it.copy(sheet = null) }
    }

    /** After a reload, a sheet whose student left or whose column went (another period) closes. */
    private fun keepSheetValid() {
        val s = _state.value
        val sheet = s.sheet ?: return
        val col = s.sheetColumn
        val row = s.sheetRow
        if (col == null || row == null || !isEditable(col, row, s.canEdit)) closeSheet()
    }

    /** A code in the sheet; null is "Xoá". The sheet stays open, so the arrows can go on down the column. */
    fun pickCode(code: String?) {
        val s = _state.value
        val col = s.sheetColumn ?: return
        val row = s.sheetRow ?: return
        if (code != null && cellText(row.cells[col.key]?.value) == code) return
        saveCodes(col, listOf(CodeItem(row.studentId, code)))
    }

    /** Session header menu: "Học sinh chưa điểm danh: {code}" fills every empty cell of students still in class. */
    fun fillUnrecorded(colKey: String) {
        val s = _state.value
        if (!s.canEdit) return
        val g = s.gradebook ?: return
        val col = g.columns.firstOrNull { it.key == colKey } ?: return
        val code = presentCode(g) ?: return
        val empty = unrecorded(g, col)
        if (empty.isEmpty()) return
        saveCodes(col, empty.map { CodeItem(it, code) })
    }

    private fun saveCodes(col: GbColumnDto, items: List<CodeItem>) {
        val sessionId = col.sessionId ?: return
        _state.update { s -> s.copy(gradebook = s.gradebook?.let { patchCodes(it, col, items) }) }
        viewModelScope.launch {
            try {
                source.setCodes(sessionId, col.kind == GbKind.HOMEWORK, items)
                // The reload follows from [GradebookSource.changes]
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(GradebookEvent.Message(UiText.Raw(e.toUserMessage())))
                reload() // puts the server's values back
            }
        }
    }

    fun setScoreText(text: String) {
        val clean = scoreInput(text)
        handle[KEY_SCORE] = clean
        _state.update { it.copy(scoreText = clean) }
    }

    /** The sheet's − and + buttons. */
    fun stepScoreBy(delta: Double) {
        val max = _state.value.sheetColumn?.maxScore ?: 10.0
        setScoreText(stepScore(_state.value.scoreText, delta, max))
    }

    /** "Lưu": the typed score, brought into 0–max with 2 decimals; empty clears it, as on the web. */
    fun saveScore() {
        val col = _state.value.sheetColumn ?: return
        val score = parseScore(_state.value.scoreText, col.maxScore ?: 10.0)
        setScoreText(score?.let(::cellText).orEmpty())
        sendScore(score, absent = false)
    }

    fun markAbsent() {
        setScoreText("")
        sendScore(null, absent = true)
    }

    fun clearScore() {
        setScoreText("")
        sendScore(null, absent = false)
    }

    private fun sendScore(score: Double?, absent: Boolean) {
        val s = _state.value
        val col = s.sheetColumn ?: return
        val row = s.sheetRow ?: return
        val examId = col.examId ?: return
        viewModelScope.launch {
            try {
                source.setScore(examId, row.studentId, score, absent)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(GradebookEvent.Message(UiText.Raw(e.toUserMessage())))
                reload()
            }
        }
    }

    // ───── Headers ─────

    /** A score header opens its exam. */
    fun openColumn(colKey: String) {
        val col = _state.value.gradebook?.columns?.firstOrNull { it.key == colKey } ?: return
        val examId = col.examId ?: return
        if (col.kind == GbKind.SCORE) viewModelScope.launch { _events.send(GradebookEvent.OpenExam(examId)) }
    }

    fun askDeleteSession(colKey: String) {
        val col = _state.value.gradebook?.columns?.firstOrNull { it.key == colKey } ?: return
        _state.update { it.copy(confirmDelete = col) }
    }

    fun dismissDelete() = _state.update { it.copy(confirmDelete = null) }

    fun confirmDelete() {
        val col = _state.value.confirmDelete ?: return
        _state.update { it.copy(confirmDelete = null) }
        val sessionId = col.sessionId ?: return
        viewModelScope.launch {
            try {
                source.deleteSession(sessionId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(GradebookEvent.Message(UiText.Raw(e.toUserMessage())))
            }
        }
    }

    // ───── Menu ─────

    /** "Thêm buổi học": today, no note. */
    fun openAddSession() = _state.update { it.copy(sessionDraft = SessionDraft(today())) }

    fun setDraftDate(date: String?) {
        if (date == null) return
        _state.update { s -> s.copy(sessionDraft = s.sessionDraft?.copy(date = date)) }
    }

    fun setDraftNote(note: String) = _state.update { s -> s.copy(sessionDraft = s.sessionDraft?.copy(note = note.take(200))) }

    fun dismissAddSession() = _state.update { it.copy(sessionDraft = null) }

    /** "Thêm" → "Đã thêm buổi 24/11"; a refusal keeps the dialog open with the server's words. */
    fun addSession() {
        val s = _state.value
        val draft = s.sessionDraft ?: return
        if (s.addingSession) return
        _state.update { it.copy(addingSession = true) }
        viewModelScope.launch {
            try {
                source.addSession(classId, draft.date, draft.note.trim().ifEmpty { null })
                _state.update { it.copy(sessionDraft = null) }
                _events.send(GradebookEvent.Message(UiText.Res(R.string.session_added_on, listOf(dayMonth(draft.date)))))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(GradebookEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(addingSession = false) }
            }
        }
    }

    /** "Thêm cột điểm": a month other than this one starts the exam on its first day. */
    fun addExam() {
        val s = _state.value
        val date = defaultExamDate(s.monthMode, s.month, today())
        viewModelScope.launch { _events.send(GradebookEvent.AddExam(date)) }
    }

    /** "Xuất Excel": the same period, streamed to the cache; the screen then asks where to save it. */
    fun export() {
        val s = _state.value
        if (s.exporting || s.gradebook == null) return
        _state.update { it.copy(exporting = true) }
        val range = s.range
        viewModelScope.launch {
            try {
                val file = source.gradebookFile(classId, range?.first, range?.second)
                _events.send(GradebookEvent.Exported(file))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(GradebookEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(exporting = false) }
            }
        }
    }

    private companion object {
        const val KEY_MONTH_MODE = "monthMode"
        const val KEY_MONTH = "month"
        const val KEY_SHEET_ROW = "sheetRow"
        const val KEY_SHEET_COL = "sheetCol"
        const val KEY_SCORE = "scoreText"
    }
}

/** "2026-11-24" → "24/11", the web's `DD/MM`. */
fun dayMonth(date: String): String = date.take(10).split("-").let { if (it.size == 3) "${it[2]}/${it[1]}" else date }
