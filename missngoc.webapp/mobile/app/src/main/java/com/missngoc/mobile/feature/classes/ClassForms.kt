package com.missngoc.mobile.feature.classes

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
import com.missngoc.mobile.core.designsystem.components.MultiChoiceChips
import com.missngoc.mobile.core.designsystem.components.SelectField
import com.missngoc.mobile.core.designsystem.components.TimeRangeField
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.core.util.WEEKDAY_LABEL
import com.missngoc.mobile.core.util.ymd
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.remote.StudentDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.ClassInput
import com.missngoc.mobile.data.repository.ClassroomSource
import com.missngoc.mobile.data.repository.StudentInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A form finished: [message] for the Snackbar ("Đã tạo lớp"); [classId] of a new class, which then opens. */
data class FormSaved(val message: UiText, val classId: String? = null)

// ───── Thêm lớp học / Sửa lớp (web: ClassFormModal.tsx) ─────

data class ClassFormUiState(
    val editing: Boolean,
    /** Sửa lớp: the class is loading. */
    val loading: Boolean = false,
    val loadError: String? = null,
    val code: String = "",
    val name: String = "",
    val teacherId: String? = null,
    val days: List<Int> = emptyList(),
    val start: String? = null,
    val end: String? = null,
    val teachers: List<OptionDto> = emptyList(),
    /** "Lưu" was pressed once: errors show, then follow the typing. */
    val submitted: Boolean = false,
    val saving: Boolean = false,
    /** The server refused: shown in the form, the input stays. */
    val error: String? = null,
) {
    val nameMissing: Boolean get() = submitted && name.isBlank()
}

/** Fields live in [handle], so they survive rotation and process death. */
class ClassFormViewModel(
    private val classId: String?,
    private val handle: SavedStateHandle,
    private val source: ClassroomSource,
) : ViewModel() {
    private val _state = MutableStateFlow(
        ClassFormUiState(
            editing = classId != null,
            loading = classId != null && handle.get<Boolean>(KEY_FILLED) != true,
            code = handle[KEY_CODE] ?: "",
            name = handle[KEY_NAME] ?: "",
            teacherId = handle[KEY_TEACHER],
            days = handle.get<IntArray>(KEY_DAYS)?.toList().orEmpty(),
            start = handle[KEY_START],
            end = handle[KEY_END],
        )
    )
    val uiState: StateFlow<ClassFormUiState> = _state.asStateFlow()

    private val _events = Channel<FormSaved>(Channel.BUFFERED)
    val events: Flow<FormSaved> = _events.receiveAsFlow()

    init {
        viewModelScope.launch { runCatching { source.teacherOptions() }.onSuccess { list -> _state.update { it.copy(teachers = list) } } }
        if (_state.value.loading) load() else handle[KEY_FILLED] = true
    }

    fun load() {
        val id = classId ?: return
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            try {
                val c = source.classDetail(id)
                setCode(c.code.orEmpty())
                setName(c.name)
                setTeacher(c.teacher?.id)
                setDays(c.scheduleDays)
                setHours(c.scheduleStart, c.scheduleEnd)
                handle[KEY_FILLED] = true
                _state.update { it.copy(loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, loadError = e.toUserMessage()) }
            }
        }
    }

    fun setCode(text: String) = classCodeInput(text).let { v -> handle[KEY_CODE] = v; _state.update { it.copy(code = v) } }

    fun setName(text: String) = text.take(100).let { v -> handle[KEY_NAME] = v; _state.update { it.copy(name = v) } }

    fun setTeacher(id: String?) {
        handle[KEY_TEACHER] = id
        _state.update { it.copy(teacherId = id) }
    }

    fun toggleDay(day: Int) = setDays(_state.value.days.let { if (day in it) it - day else (it + day).sorted() })

    private fun setDays(days: List<Int>) {
        handle[KEY_DAYS] = days.toIntArray()
        _state.update { it.copy(days = days) }
    }

    fun setHours(start: String?, end: String?) {
        handle[KEY_START] = start
        handle[KEY_END] = end
        _state.update { it.copy(start = start, end = end) }
    }

    fun save() {
        val s = _state.value
        _state.update { it.copy(submitted = true) }
        if (s.name.isBlank() || s.saving || s.loading) return
        val input = ClassInput(s.code, s.name, s.teacherId, s.days, s.start, s.end)
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                val saved: ClassDto = if (classId == null) source.createClass(input) else source.updateClass(classId, input)
                _events.send(
                    if (classId == null) FormSaved(UiText.Res(R.string.class_created), saved.id) else FormSaved(UiText.Res(R.string.class_saved))
                )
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
        const val KEY_CODE = "code"
        const val KEY_NAME = "name"
        const val KEY_TEACHER = "teacher"
        const val KEY_DAYS = "days"
        const val KEY_START = "start"
        const val KEY_END = "end"
    }
}

@Composable
fun ClassFormScreen(viewModel: ClassFormViewModel, onClose: () -> Unit, onSaved: (FormSaved) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect {
            messenger?.show(it.message.resolve(context))
            onSaved(it)
        }
    }
    ClassFormContent(state, ClassFormActions(viewModel::setCode, viewModel::setName, viewModel::setTeacher, viewModel::toggleDay, viewModel::setHours, viewModel::save, viewModel::load), onClose)
}

data class ClassFormActions(
    val code: (String) -> Unit = {},
    val name: (String) -> Unit = {},
    val teacher: (String?) -> Unit = {},
    val day: (Int) -> Unit = {},
    val hours: (String?, String?) -> Unit = { _, _ -> },
    val save: () -> Unit = {},
    val retry: () -> Unit = {},
)

@Composable
fun ClassFormContent(state: ClassFormUiState, actions: ClassFormActions, onClose: () -> Unit) {
    FormScaffold(
        title = stringResource(if (state.editing) R.string.class_edit_title else R.string.class_add_title),
        onClose = onClose,
        onSave = actions.save,
        saving = state.saving,
        saveEnabled = !state.loading && state.loadError == null,
        error = state.error,
    ) {
        val loadError = state.loadError
        when {
            loadError != null ->
                Banner(stringResource(R.string.load_failed_class, loadError), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retry)
            state.loading -> LoadingCards(stringResource(R.string.loading_class), count = 2)
            else -> {
                LabeledField(
                    state.code, actions.code, stringResource(R.string.class_code),
                    hint = stringResource(R.string.class_code_hint),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                )
                LabeledField(
                    state.name, actions.name, stringResource(R.string.class_name),
                    error = if (state.nameMissing) stringResource(R.string.class_name_required) else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                )
                FieldGroup(stringResource(R.string.class_teacher_field)) {
                    SelectField(
                        label = stringResource(R.string.class_teacher_field),
                        choices = listOf(Choice<String?>(null, stringResource(R.string.no_teacher))) + state.teachers.map { Choice<String?>(it.id, it.label) },
                        selected = state.teacherId,
                        onSelect = actions.teacher,
                        placeholder = stringResource(R.string.choose_teacher),
                        searchable = true,
                    )
                }
                FieldGroup(stringResource(R.string.class_days)) {
                    MultiChoiceChips((1..7).map { Choice(it, WEEKDAY_LABEL.getValue(it)) }, state.days, actions.day)
                }
                FieldGroup(stringResource(R.string.class_hours)) {
                    TimeRangeField(stringResource(R.string.class_hours), state.start, state.end, actions.hours)
                }
            }
        }
    }
}

// ───── Thêm học sinh / Sửa học sinh (web: StudentFormModal.tsx) ─────

data class StudentFormUiState(
    val editing: Boolean,
    val fullName: String = "",
    val code: String = "",
    val dob: String? = null,
    val phone: String = "",
    val submitted: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
) {
    val nameMissing: Boolean get() = submitted && fullName.isBlank()
    val phoneInvalid: Boolean get() = submitted && !validParentPhone(phone)
}

/** [student] is the row being edited, or null for "Thêm học sinh vào lớp". */
class StudentFormViewModel(
    private val classId: String,
    private val student: StudentDto?,
    private val handle: SavedStateHandle,
    private val source: ClassroomSource,
) : ViewModel() {
    private val _state = MutableStateFlow(
        StudentFormUiState(
            editing = student != null,
            fullName = handle[KEY_NAME] ?: student?.fullName.orEmpty(),
            code = handle[KEY_CODE] ?: student?.studentCode.orEmpty(),
            dob = if (handle.contains(KEY_DOB)) handle[KEY_DOB] else student?.dob?.let(::ymd),
            phone = handle[KEY_PHONE] ?: student?.parentPhone.orEmpty(),
        )
    )
    val uiState: StateFlow<StudentFormUiState> = _state.asStateFlow()

    private val _events = Channel<FormSaved>(Channel.BUFFERED)
    val events: Flow<FormSaved> = _events.receiveAsFlow()

    fun setName(text: String) = text.take(100).let { v -> handle[KEY_NAME] = v; _state.update { it.copy(fullName = v) } }

    fun setCode(text: String) = studentCodeInput(text).let { v -> handle[KEY_CODE] = v; _state.update { it.copy(code = v) } }

    fun setDob(date: String?) {
        handle[KEY_DOB] = date
        _state.update { it.copy(dob = date) }
    }

    /** Digits only, 10 at most, as the web's tel field. */
    fun setPhone(text: String) = text.filter(Char::isDigit).take(10).let { v -> handle[KEY_PHONE] = v; _state.update { it.copy(phone = v) } }

    fun save() {
        val s = _state.value
        _state.update { it.copy(submitted = true) }
        if (s.fullName.isBlank() || !validParentPhone(s.phone) || s.saving) return
        val input = StudentInput(s.code, s.fullName, s.dob, s.phone)
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                if (student == null) source.addStudent(classId, input) else source.updateStudent(student.id, input)
                _events.send(FormSaved(UiText.Res(R.string.student_saved)))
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
        const val KEY_NAME = "name"
        const val KEY_CODE = "code"
        const val KEY_DOB = "dob"
        const val KEY_PHONE = "phone"
    }
}

@Composable
fun StudentFormScreen(viewModel: StudentFormViewModel, onClose: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect {
            messenger?.show(it.message.resolve(context))
            onClose()
        }
    }
    StudentFormContent(state, StudentFormActions(viewModel::setName, viewModel::setCode, viewModel::setDob, viewModel::setPhone, viewModel::save), onClose)
}

data class StudentFormActions(
    val name: (String) -> Unit = {},
    val code: (String) -> Unit = {},
    val dob: (String?) -> Unit = {},
    val phone: (String) -> Unit = {},
    val save: () -> Unit = {},
)

@Composable
fun StudentFormContent(state: StudentFormUiState, actions: StudentFormActions, onClose: () -> Unit) {
    FormScaffold(
        title = stringResource(if (state.editing) R.string.student_edit_title else R.string.student_add_title),
        onClose = onClose,
        onSave = actions.save,
        saving = state.saving,
        error = state.error,
    ) {
        LabeledField(
            state.fullName, actions.name, stringResource(R.string.student_full_name),
            error = if (state.nameMissing) stringResource(R.string.student_name_required) else null,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        LabeledField(
            state.code, actions.code, stringResource(R.string.student_code),
            hint = if (state.editing) null else stringResource(R.string.student_code_hint),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Next),
        )
        FieldGroup(stringResource(R.string.student_dob)) {
            DateField(stringResource(R.string.student_dob), state.dob, actions.dob, clearable = true)
        }
        LabeledField(
            state.phone, actions.phone, stringResource(R.string.parent_phone),
            error = if (state.phoneInvalid) stringResource(R.string.parent_phone_invalid) else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
        )
    }
}
