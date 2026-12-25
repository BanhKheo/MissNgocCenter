package com.missngoc.mobile.feature.answerkeys

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.AnswerKeySource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AnswerKeyUiState(
    /** EXAM.AD; GRD.USER alone only views. */
    val canEdit: Boolean = false,
    val exam: ExamDto? = null,
    val keys: List<AnswerKeyGridDto>? = null,
    val error: String? = null,
    /** "" for "Mã đề chung", a code, or [NEW_VERSION]. */
    val version: String = "",
    /** "Mã đề mới" as typed. */
    val newCode: String = "",
    val grid: List<Cell> = emptyList(),
    /** [fingerprint] of the grid as saved. */
    val saved: String = "",
    val paste: String = "",
    val showPaste: Boolean = false,
    /** "Cho phép nhiều đáp án đúng". */
    val multi: Boolean = false,
    /** Saving or deleting. */
    val saving: Boolean = false,
    /** A version chosen while there were unsaved edits: "Đổi mã đề" asks first. */
    val askVersion: String? = null,
    val askDelete: Boolean = false,
    /** Back with unsaved edits: "Rời trang" / "Ở lại". */
    val askLeave: Boolean = false,
) {
    val existingCodes: List<String> get() = keys.orEmpty().map { it.versionCode }
    val options: String get() = exam?.options ?: "ABCD"
    val dirty: Boolean get() = grid.isNotEmpty() && fingerprint(grid) != saved
    val filled: Int get() = grid.count(::isFilled)

    /** The code a save goes to. */
    val code: String get() = if (version == NEW_VERSION) normalizeCode(newCode) else version
    val groups: List<KeyGroup> get() = keyGroups(grid.size, exam?.structure)
    val canSave: Boolean get() = canEdit && !saving && (dirty || version == NEW_VERSION)

    /** "Xoá đáp án mã đề này" for a version that is saved. */
    val canDelete: Boolean get() = canEdit && version != NEW_VERSION && version in existingCodes

    /** Unsaved edits that leaving would lose (web: useUnsavedGuard(canEdit && dirty)). */
    val guarded: Boolean get() = canEdit && dirty
}

sealed interface AnswerKeyEvent {
    data class Message(val text: UiText, val long: Boolean = false) : AnswerKeyEvent
    data object Leave : AnswerKeyEvent
}

/**
 * Đáp án of an AI exam (web: AnswerKeyPanel.tsx): one version at a time, edited in place and saved whole. The draft,
 * the version, the typed code and the paste box live in [handle], so rotation and process death keep them; leaving
 * Bài kiểm tra through the bottom bar keeps this ViewModel, so the draft is there on return.
 */
class AnswerKeyViewModel(
    private val examId: String,
    private val handle: SavedStateHandle,
    private val source: AnswerKeySource,
    canEdit: Boolean,
    exam: Flow<ExamDto?>,
) : ViewModel() {
    private val _state = MutableStateFlow(
        AnswerKeyUiState(
            canEdit = canEdit,
            version = handle[KEY_VERSION] ?: "",
            newCode = handle[KEY_NEW_CODE] ?: "",
            paste = handle[KEY_PASTE] ?: "",
            showPaste = handle[KEY_SHOW_PASTE] ?: false,
            multi = handle[KEY_MULTI] ?: false,
        ),
    )
    val uiState: StateFlow<AnswerKeyUiState> = _state.asStateFlow()

    private val _events = Channel<AnswerKeyEvent>(Channel.BUFFERED)
    val events: Flow<AnswerKeyEvent> = _events.receiveAsFlow()

    private var loadJob: Job? = null

    /** Points per question of the version shown (or the first one), sent back on save. */
    private var points: Map<Int, Double> = emptyMap()

    init {
        viewModelScope.launch {
            exam.filterNotNull().collect { fresh ->
                val before = _state.value.exam
                _state.update { it.copy(exam = fresh) }
                // A new question count (AI) makes a new grid; the first exam builds the one waiting for it
                if (before == null || before.questionCount != fresh.questionCount) rebuild(force = before != null)
            }
        }
        // Keys written elsewhere (AI, import) replace the grid; a save here reloads by itself when done
        viewModelScope.launch { source.changes.drop(1).collect { if (!_state.value.saving) reload(force = true) } }
    }

    /** On start and on each return to the front; a draft of the version shown stays while its saved key is the same. */
    fun reload() = reload(force = false)

    private fun reload(force: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val keys = source.keys(examId)
                applyKeys(keys, force)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.toUserMessage()) }
            }
        }
    }

    private fun applyKeys(keys: List<AnswerKeyGridDto>, force: Boolean) {
        val codes = keys.map { it.versionCode }
        var version = _state.value.version
        // The version shown was deleted, or none was chosen yet: the first one
        if (version != NEW_VERSION && keys.isNotEmpty() && version !in codes) version = codes.first()
        _state.update { it.copy(keys = keys, version = version, error = null) }
        handle[KEY_VERSION] = version
        rebuild(force)
    }

    /**
     * The grid of the version shown, as the web's effect on (version, keys, questionCount). Unless [force], a draft
     * in [handle] for this version, edited from the same saved key, comes back instead.
     */
    private fun rebuild(force: Boolean) {
        val state = _state.value
        val exam = state.exam ?: return
        val keys = state.keys ?: return
        val version = state.version
        val key = if (version == NEW_VERSION) null else keys.firstOrNull { it.versionCode == version }
        // Just saved a new version and the list is not back yet: keep the grid
        if (version.isNotEmpty() && version != NEW_VERSION && key == null) return
        val built = gridOf(exam.questionCount, key, keys)
        points = (key ?: keys.firstOrNull())?.items.orEmpty().mapNotNull { item -> item.points?.let { item.q to it } }.toMap()
        val base = fingerprint(built)
        val draft = if (!force && handle.get<String>(KEY_DRAFT_VERSION) == version && handle.get<String>(KEY_DRAFT_OF) == base) {
            handle.get<ArrayList<String>>(KEY_DRAFT)?.let(::decodeGrid)?.takeIf { it.size == built.size }
        } else null
        _state.update { it.copy(grid = draft ?: built, saved = base) }
        if (draft == null) clearDraft()
    }

    // ───── Version ─────

    /** Changing version loads its grid, so unsaved edits ask first ("Đổi mã đề"). */
    fun changeVersion(value: String) {
        val state = _state.value
        if (value == state.version) return
        if (state.canEdit && state.dirty) _state.update { it.copy(askVersion = value) } else setVersion(value)
    }

    fun confirmVersion() {
        val value = _state.value.askVersion ?: return
        _state.update { it.copy(askVersion = null) }
        setVersion(value)
    }

    fun dismissVersion() = _state.update { it.copy(askVersion = null) }

    private fun setVersion(value: String) {
        _state.update { it.copy(version = value) }
        handle[KEY_VERSION] = value
        clearDraft()
        rebuild(force = true)
    }

    fun setNewCode(text: String) {
        val code = text.take(MAX_CODE)
        _state.update { it.copy(newCode = code) }
        handle[KEY_NEW_CODE] = code
    }

    // ───── Grid ─────

    private fun edit(qi: Int, change: (Cell) -> Cell) {
        val state = _state.value
        if (!state.canEdit || qi !in state.grid.indices) return
        val grid = state.grid.toMutableList().also { it[qi] = change(it[qi]) }
        setGrid(grid)
    }

    private fun setGrid(grid: List<Cell>) {
        _state.update { it.copy(grid = grid) }
        val state = _state.value
        handle[KEY_DRAFT] = encodeGrid(grid)
        handle[KEY_DRAFT_OF] = state.saved
        handle[KEY_DRAFT_VERSION] = state.version
    }

    private fun clearDraft() {
        handle.remove<ArrayList<String>>(KEY_DRAFT)
        handle.remove<String>(KEY_DRAFT_OF)
        handle.remove<String>(KEY_DRAFT_VERSION)
    }

    fun toggle(qi: Int, letter: String) = edit(qi) { com.missngoc.mobile.feature.answerkeys.toggle(it, letter, _state.value.multi) }

    fun switchKind(qi: Int) = edit(qi) { com.missngoc.mobile.feature.answerkeys.switchKind(it) }

    /** A spelling of a text question, typed in its own field. */
    fun setPart(qi: Int, pi: Int, value: String) = edit(qi) { cur ->
        val parts = partsOf(cur.text)
        if (pi !in parts.indices) cur else cur.copy(text = joinParts(parts.mapIndexed { k, p -> if (k == pi) value else p }))
    }

    /** "+ đáp án đúng khác". */
    fun addPart(qi: Int) = edit(qi) { cur -> cur.copy(text = joinParts(partsOf(cur.text) + "")) }

    /** The ✕ of a spelling after the first. */
    fun removePart(qi: Int, pi: Int) = edit(qi) { cur -> cur.copy(text = joinParts(partsOf(cur.text).filterIndexed { k, _ -> k != pi })) }

    fun toggleMulti() {
        val on = !_state.value.multi
        _state.update { it.copy(multi = on) }
        handle[KEY_MULTI] = on
    }

    // ───── Dán nhanh đáp án ─────

    fun togglePaste() {
        val on = !_state.value.showPaste
        _state.update { it.copy(showPaste = on) }
        handle[KEY_SHOW_PASTE] = on
    }

    fun setPaste(text: String) {
        _state.update { it.copy(paste = text) }
        handle[KEY_PASTE] = text
    }

    /** "Điền": answers read fill their questions; the others stay. */
    fun applyPaste() {
        val state = _state.value
        if (!state.canEdit) return
        val parsed = parseKeyString(state.paste, state.grid.size, state.options)
        val n = parsed.count { it != null }
        if (n == 0) {
            message(UiText.Res(R.string.paste_nothing_read))
            return
        }
        setGrid(state.grid.mapIndexed { i, cur -> parsed[i]?.let(::fromAnswer) ?: cur })
        setPaste("")
        message(UiText.Res(R.string.paste_filled, listOf(n)))
    }

    // ───── Save, delete ─────

    /** "Lưu đáp án", after the web's checks: every question filled, a valid and new code for a new version. */
    fun save() {
        val state = _state.value
        if (!state.canSave) return
        val missing = missingQuestions(state.grid)
        if (missing.isNotEmpty()) {
            message(UiText.Res(R.string.keys_missing, listOf(missingList(missing))))
            return
        }
        val code = state.code
        if (state.version == NEW_VERSION && !isValidVersionCode(code)) {
            message(UiText.Res(R.string.keys_code_invalid))
            return
        }
        // The same code as a saved version would overwrite it
        if (state.version == NEW_VERSION && code in state.existingCodes) {
            message(UiText.Res(R.string.keys_code_exists, listOf(code)))
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                val res = source.save(examId, code, itemsOf(state.grid, points))
                when {
                    res.needRegrade > 0 -> message(UiText.Res(R.string.keys_saved_regrade, listOf(res.needRegrade)), long = true)
                    res.rescored > 0 -> message(UiText.Res(R.string.keys_saved_rescored, listOf(res.rescored)))
                    else -> message(UiText.Res(R.string.keys_saved))
                }
                _state.update { it.copy(saved = fingerprint(state.grid)) }
                if (state.version == NEW_VERSION) {
                    _state.update { it.copy(version = code) }
                    handle[KEY_VERSION] = code
                    setNewCode("")
                }
                clearDraft()
                _state.update { it.copy(saving = false) }
                reload(force = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(saving = false) }
                message(UiText.Raw(e.toUserMessage()))
            }
        }
    }

    fun askDelete() = _state.update { it.copy(askDelete = it.canDelete) }

    fun dismissDelete() = _state.update { it.copy(askDelete = false) }

    /** "Xoá đáp án mã đề này?" → "Xoá": then another version, or "Mã đề chung" when none is left. */
    fun confirmDelete() {
        val state = _state.value
        _state.update { it.copy(askDelete = false) }
        if (!state.canDelete || state.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                source.delete(examId, state.version)
                message(UiText.Res(R.string.keys_deleted))
                val next = state.existingCodes.firstOrNull { it != state.version } ?: ""
                _state.update { it.copy(version = next, saving = false) }
                handle[KEY_VERSION] = next
                clearDraft()
                reload(force = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(saving = false) }
                message(UiText.Raw(e.toUserMessage()))
            }
        }
    }

    // ───── Leaving ─────

    /** Back: leaves at once without unsaved edits; otherwise asks "Rời trang" / "Ở lại". */
    fun requestLeave() {
        if (_state.value.guarded) _state.update { it.copy(askLeave = true) } else viewModelScope.launch { _events.send(AnswerKeyEvent.Leave) }
    }

    fun stay() = _state.update { it.copy(askLeave = false) }

    /** "Rời trang": the draft goes, as on the web. */
    fun leave() {
        _state.update { it.copy(askLeave = false) }
        clearDraft()
        rebuild(force = true)
        viewModelScope.launch { _events.send(AnswerKeyEvent.Leave) }
    }

    private fun message(text: UiText, long: Boolean = false) {
        viewModelScope.launch { _events.send(AnswerKeyEvent.Message(text, long)) }
    }

    companion object {
        private const val KEY_VERSION = "keys.version"
        private const val KEY_NEW_CODE = "keys.newCode"
        private const val KEY_PASTE = "keys.paste"
        private const val KEY_SHOW_PASTE = "keys.showPaste"
        private const val KEY_MULTI = "keys.multi"
        private const val KEY_DRAFT = "keys.draft"
        private const val KEY_DRAFT_OF = "keys.draftOf"
        private const val KEY_DRAFT_VERSION = "keys.draftVersion"
        const val MAX_CODE = 10
    }
}
