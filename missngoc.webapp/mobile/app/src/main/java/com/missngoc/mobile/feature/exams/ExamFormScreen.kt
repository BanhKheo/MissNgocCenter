package com.missngoc.mobile.feature.exams

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.DateField
import com.missngoc.mobile.core.designsystem.components.FieldGroup
import com.missngoc.mobile.core.designsystem.components.FormScaffold
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.SegmentedChoice
import com.missngoc.mobile.core.designsystem.components.SelectField
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.core.util.todayDate
import com.missngoc.mobile.core.util.ymd
import com.missngoc.mobile.data.remote.CategoryDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.remote.SessionDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.ClassroomSource
import com.missngoc.mobile.data.repository.ExamInput
import com.missngoc.mobile.util.formatScore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExamFormUiState(
    val editing: Boolean,
    /** Lớp is hidden when the class is already known (opened from Lớp, or editing). */
    val classKnown: Boolean,
    /** Without EXAM.AD only manual exams are created. */
    val canAi: Boolean,
    val today: String,
    val exam: ExamDto? = null,
    val loading: Boolean = false,
    val loadError: String? = null,
    val classes: List<OptionDto> = emptyList(),
    val sessions: List<SessionDto> = emptyList(),
    val sessionsLoading: Boolean = false,
    val categories: List<CategoryDto> = emptyList(),
    val classId: String? = null,
    val title: String = "",
    val date: String = "",
    val maxScore: String = "10",
    /** Null: "Không gắn buổi học". */
    val sessionId: String? = null,
    /** Null: "Không chọn (trọng số 1)". */
    val categoryId: String? = null,
    val questionCount: String = "",
    val options: String = "ABCD",
    val submitted: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
) {
    val classMissing: Boolean get() = submitted && classId == null
    val titleMissing: Boolean get() = submitted && title.isBlank()
    val maxMissing: Boolean get() = submitted && maxScore.trim().replace(',', '.').toDoubleOrNull() == null
    /** Editing an AI exam adds Số câu and Bộ lựa chọn. */
    val aiFields: Boolean get() = exam != null && !exam.isManual
    /** Locked once papers have results. */
    val graded: Boolean get() = exam?.let(::examGraded) ?: false
    val sessionChoices: List<SessionDto> get() = sessionOptions(sessions, today)
}

/**
 * "Tạo bài kiểm tra" / "Sửa bài kiểm tra" (web: ExamFormModal.tsx). Date and session follow each other: choosing
 * a session sets its date, a date with a session links it, a date without one unlinks. Fields live in [handle].
 */
class ExamFormViewModel(
    private val examId: String?,
    defaultClassId: String?,
    private val handle: SavedStateHandle,
    private val source: ClassroomSource,
    canAi: Boolean,
    /** "Thêm cột điểm" in Sổ điểm: a manual exam even with EXAM.AD (web: `defaultMode="MANUAL"`). */
    private val manual: Boolean = false,
    /** The date a new exam starts on instead of today (web: `defaultDate`). */
    defaultDate: String? = null,
    today: () -> String = ::todayDate,
) : ViewModel() {
    private val filled = handle.get<Boolean>(KEY_FILLED) == true
    private val _state = MutableStateFlow(
        ExamFormUiState(
            editing = examId != null,
            classKnown = examId != null || defaultClassId != null,
            canAi = canAi,
            today = today(),
            loading = examId != null,
            classId = if (filled) handle[KEY_CLASS] else defaultClassId,
            title = handle[KEY_TITLE] ?: "",
            date = handle[KEY_DATE] ?: defaultDate ?: today(),
            maxScore = handle[KEY_MAX] ?: "10",
            sessionId = handle[KEY_SESSION],
            categoryId = handle[KEY_CATEGORY],
            questionCount = handle[KEY_COUNT] ?: "",
            options = handle[KEY_OPTIONS] ?: "ABCD",
        )
    )
    val uiState: StateFlow<ExamFormUiState> = _state.asStateFlow()

    private val _events = Channel<ExamSaved>(Channel.BUFFERED)
    val events: Flow<ExamSaved> = _events.receiveAsFlow()

    private var sessionsJob: Job? = null

    init {
        if (!filled && examId == null) {
            handle[KEY_FILLED] = true
            handle[KEY_CLASS] = defaultClassId
            handle[KEY_DATE] = _state.value.date
        }
        viewModelScope.launch {
            runCatching { source.categories() }.onSuccess { list ->
                _state.update { it.copy(categories = sortedCategories(list)) }
                // A new exam starts with the first category, once
                if (examId == null && handle.get<Boolean>(KEY_CATEGORY_SET) != true) list.let(::sortedCategories).firstOrNull()?.let { setCategory(it.id) }
            }
        }
        if (!_state.value.classKnown) {
            viewModelScope.launch { runCatching { source.classOptions() }.onSuccess { list -> _state.update { it.copy(classes = list) } } }
        }
        if (examId != null) loadExam() else _state.value.classId?.let(::loadSessions)
    }

    fun loadExam() {
        val id = examId ?: return
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            try {
                val exam = source.exam(id)
                if (handle.get<Boolean>(KEY_FILLED) != true) {
                    handle[KEY_FILLED] = true
                    handle[KEY_CATEGORY_SET] = true
                    put(KEY_CLASS, exam.classRef?.id) { s, v -> s.copy(classId = v) }
                    setTitle(exam.title)
                    put(KEY_DATE, ymd(exam.examDate)) { s, v -> s.copy(date = v) }
                    setMaxScore(formatScore(exam.maxScore))
                    put(KEY_SESSION, exam.session?.id) { s, v -> s.copy(sessionId = v) }
                    setCategory(exam.category?.id)
                    setQuestionCount(exam.questionCount.toString())
                    setOptions(exam.options ?: "ABCD")
                }
                _state.update { it.copy(exam = exam, loading = false) }
                _state.value.classId?.let(::loadSessions)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, loadError = e.toUserMessage()) }
            }
        }
    }

    private fun loadSessions(classId: String) {
        sessionsJob?.cancel()
        _state.update { it.copy(sessionsLoading = true) }
        sessionsJob = viewModelScope.launch {
            val list = runCatching { source.sessions(classId) }.getOrElse { if (it is CancellationException) throw it else emptyList() }
            _state.update { it.copy(sessions = list, sessionsLoading = false) }
            // A new exam with no session yet: a date that has a session links it
            val s = _state.value
            if (examId == null && s.sessionId == null) sessionOnDate(list, s.date)?.let { id -> put(KEY_SESSION, id) { st, v -> st.copy(sessionId = v) } }
        }
    }

    fun setClass(id: String) {
        put(KEY_CLASS, id) { s, v -> s.copy(classId = v) }
        put<String?>(KEY_SESSION, null) { s, v -> s.copy(sessionId = v) }
        _state.update { it.copy(sessions = emptyList()) }
        loadSessions(id)
    }

    fun setTitle(text: String) = put(KEY_TITLE, text.take(150)) { s, v -> s.copy(title = v) }

    /** A date with a session links it; a date without one unlinks. */
    fun setDate(date: String) {
        put(KEY_DATE, date) { s, v -> s.copy(date = v) }
        put(KEY_SESSION, sessionOnDate(_state.value.sessions, date)) { s, v -> s.copy(sessionId = v) }
    }

    fun setMaxScore(text: String) = put(KEY_MAX, text.take(8)) { s, v -> s.copy(maxScore = v) }

    /** Choosing a session sets the date to the session's. */
    fun setSession(id: String?) {
        put(KEY_SESSION, id) { s, v -> s.copy(sessionId = v) }
        dateOfSession(_state.value.sessions, id)?.let { d -> put(KEY_DATE, d) { s, v -> s.copy(date = v) } }
    }

    fun setCategory(id: String?) {
        handle[KEY_CATEGORY_SET] = true
        put(KEY_CATEGORY, id) { s, v -> s.copy(categoryId = v) }
    }

    fun setQuestionCount(text: String) = put(KEY_COUNT, text.filter(Char::isDigit).take(3)) { s, v -> s.copy(questionCount = v) }

    fun setOptions(options: String) = put(KEY_OPTIONS, options) { s, v -> s.copy(options = v) }

    private fun <T> put(key: String, value: T, change: (ExamFormUiState, T) -> ExamFormUiState) {
        handle[key] = value
        _state.update { change(it, value) }
    }

    fun save() {
        _state.update { it.copy(submitted = true) }
        val s = _state.value
        val classId = s.classId
        if (classId == null || s.title.isBlank() || s.maxMissing || s.saving || s.loading) return
        // Kept in range like antd's InputNumber
        val max = clampNumber(s.maxScore, 1.0, 1000.0) ?: return
        setMaxScore(formatScore(max))
        val count = if (s.aiFields) (clampNumber(s.questionCount, 1.0, 200.0)?.toInt() ?: s.exam?.questionCount) else null
        if (count != null) setQuestionCount(count.toString())
        val input = ExamInput(
            title = s.title,
            examDate = s.date,
            maxScore = max,
            sessionId = s.sessionId,
            categoryId = s.categoryId,
            questionCount = count,
            options = if (s.aiFields) s.options else null,
        )
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                val saved = if (examId == null) {
                    source.createExam(classId, if (s.canAi && !manual) "AI" else "MANUAL", input)
                } else {
                    source.updateExam(examId, input)
                }
                _events.send(ExamSaved(saved.id, created = examId == null, UiText.Res(if (examId == null) R.string.exam_created else R.string.saved)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.toUserMessage()) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    private companion object {
        const val KEY_FILLED = "filled"
        const val KEY_CLASS = "classId"
        const val KEY_TITLE = "title"
        const val KEY_DATE = "date"
        const val KEY_MAX = "maxScore"
        const val KEY_SESSION = "sessionId"
        const val KEY_CATEGORY = "categoryId"
        const val KEY_CATEGORY_SET = "categorySet"
        const val KEY_COUNT = "questionCount"
        const val KEY_OPTIONS = "options"
    }
}

/** The form finished: a new exam opens its Bài kiểm tra screen; an edited one returns. */
data class ExamSaved(val examId: String, val created: Boolean, val message: UiText)

@Composable
fun ExamFormScreen(viewModel: ExamFormViewModel, onClose: () -> Unit, onSaved: (ExamSaved) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect {
            messenger?.show(it.message.resolve(context))
            onSaved(it)
        }
    }
    ExamFormContent(
        state,
        ExamFormActions(
            classId = viewModel::setClass,
            title = viewModel::setTitle,
            date = viewModel::setDate,
            maxScore = viewModel::setMaxScore,
            session = viewModel::setSession,
            category = viewModel::setCategory,
            questionCount = viewModel::setQuestionCount,
            options = viewModel::setOptions,
            save = viewModel::save,
            retry = viewModel::loadExam,
        ),
        onClose,
    )
}

data class ExamFormActions(
    val classId: (String) -> Unit = {},
    val title: (String) -> Unit = {},
    val date: (String) -> Unit = {},
    val maxScore: (String) -> Unit = {},
    val session: (String?) -> Unit = {},
    val category: (String?) -> Unit = {},
    val questionCount: (String) -> Unit = {},
    val options: (String) -> Unit = {},
    val save: () -> Unit = {},
    val retry: () -> Unit = {},
)

@Composable
fun ExamFormContent(state: ExamFormUiState, actions: ExamFormActions, onClose: () -> Unit) {
    FormScaffold(
        title = stringResource(if (state.editing) R.string.exam_edit_title else R.string.create_exam),
        onClose = onClose,
        onSave = actions.save,
        saving = state.saving,
        saveEnabled = !state.loading && state.loadError == null,
        error = state.error,
    ) {
        val loadError = state.loadError
        when {
            loadError != null ->
                Banner(stringResource(R.string.load_failed_exam, loadError), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retry)
            state.loading -> LoadingCards(stringResource(R.string.loading_exam), count = 2)
            else -> ExamFields(state, actions)
        }
    }
}

@Composable
private fun ExamFields(state: ExamFormUiState, actions: ExamFormActions) {
    if (!state.classKnown) {
        FieldGroup(stringResource(R.string.exam_class), error = if (state.classMissing) stringResource(R.string.choose_class_required) else null) {
            SelectField(
                label = stringResource(R.string.exam_class),
                choices = state.classes.map { Choice(it.id, it.label) },
                selected = state.classId,
                onSelect = actions.classId,
                placeholder = stringResource(R.string.choose_class),
                searchable = true,
            )
        }
    }
    LabeledField(
        state.title, actions.title, stringResource(R.string.exam_title_field),
        error = if (state.titleMissing) stringResource(R.string.exam_title_required) else null,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
    )
    FieldGroup(stringResource(R.string.exam_date_field)) {
        DateField(stringResource(R.string.exam_date_field), state.date, { it?.let(actions.date) })
    }
    LabeledField(
        state.maxScore, actions.maxScore, stringResource(R.string.exam_max_field),
        error = if (state.maxMissing) stringResource(R.string.exam_max_required) else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    )
    FieldGroup(stringResource(R.string.exam_session_field), hint = stringResource(R.string.exam_session_hint)) {
        SelectField(
            label = stringResource(R.string.exam_session_field),
            choices = listOf(Choice<String?>(null, stringResource(R.string.no_session))) + state.sessionChoices.map { Choice<String?>(it.id, sessionOptionLabel(it)) },
            selected = state.sessionId,
            onSelect = actions.session,
            enabled = state.classId != null,
            searchable = true,
        )
    }
    FieldGroup(stringResource(R.string.exam_category_field), hint = stringResource(R.string.exam_category_hint)) {
        SelectField(
            label = stringResource(R.string.exam_category_field),
            choices = listOf(Choice<String?>(null, stringResource(R.string.no_category))) +
                state.categories.map { Choice<String?>(it.id, stringResource(R.string.category_label, it.name, formatScore(it.weight))) },
            selected = state.categoryId,
            onSelect = actions.category,
        )
    }
    if (state.aiFields) {
        LabeledField(
            state.questionCount, actions.questionCount, stringResource(R.string.question_count_field),
            hint = stringResource(if (state.graded) R.string.question_count_locked else R.string.question_count_hint),
            enabled = !state.graded,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        )
        FieldGroup(stringResource(R.string.choice_set_field)) {
            SegmentedChoice(listOf(Choice("ABCD", "A–D"), Choice("ABCDE", "A–E")), state.options, actions.options, enabled = !state.graded)
        }
    }
}
