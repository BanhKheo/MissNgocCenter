package com.missngoc.mobile.feature.classes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.core.util.formatSchedule
import com.missngoc.mobile.core.util.todayDate
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.remote.SessionDto
import com.missngoc.mobile.data.remote.StudentDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.ClassroomSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the account may do on Lớp, from its permissions (WEB-PARITY.md section 2). */
data class ClassAbilities(
    /** CLS.AD: Sửa, Lưu trữ, students, "Lưu lịch". */
    val canEditClass: Boolean = false,
    /** The student list: every class viewer but ATT.USER alone, whom the server refuses (phase 4, decision 1). */
    val canStudents: Boolean = true,
    /** EDIT_SESSIONS: create, sync, add and delete sessions. */
    val canSessions: Boolean = false,
    /** EXAM.AD: "Tạo bài kiểm tra", "Sửa bài kiểm tra". */
    val canExam: Boolean = false,
)

enum class ClassTab { Info, Students, Schedule, Tracking, Exams }

/** The tabs the account sees, and the one Lớp opens on: Học sinh, or Lịch học without the student list. */
fun classTabs(abilities: ClassAbilities): List<ClassTab> =
    ClassTab.entries.filter { it != ClassTab.Students || abilities.canStudents }

fun firstClassTab(abilities: ClassAbilities): ClassTab = if (abilities.canStudents) ClassTab.Students else ClassTab.Schedule

data class ClassUiState(
    val abilities: ClassAbilities = ClassAbilities(),
    val today: String = "",
    val cls: ClassDto? = null,
    val students: List<StudentDto>? = null,
    val sessions: List<SessionDto>? = null,
    val exams: List<ExamDto>? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    /** The last load failed: shown over what is already on screen. */
    val error: String? = null,
    /** The action being sent: "save", "create", "sync", "extra", "archive", or a student or session id. */
    val busy: String? = null,
    val confirmArchive: Boolean = false,
    // Học sinh
    val studentSearch: String = "",
    val showLeft: Boolean = false,
    val confirmRemove: StudentDto? = null,
    val transfer: StudentDto? = null,
    val transferTo: String? = null,
    val classOptions: List<OptionDto>? = null,
    // Lịch học
    val days: List<Int> = emptyList(),
    val start: String? = null,
    val end: String? = null,
    val order: SessionOrder = SessionOrder.Recent,
    val shownSessions: Int = SESSIONS_STEP,
    val extraDate: String? = null,
    val confirmDelete: SessionDto? = null,
) {
    val visibleStudents: List<StudentDto> get() = visibleStudents(students.orEmpty(), showLeft, studentSearch)
    val leftCount: Int get() = leftCount(students.orEmpty())
    val orderedSessions: List<SessionDto> get() = sessionsInOrder(sessions.orEmpty(), order, today)
    val nextSessionId: String? get() = nextSessionId(sessions.orEmpty(), today)
    val savedSchedule: String get() = cls?.let { formatSchedule(it.scheduleDays, it.scheduleStart, it.scheduleEnd) }.orEmpty()
    val scheduleDirty: Boolean get() = cls?.let { scheduleDirty(days, start, end, it) } ?: false
    /** "Sĩ số": students still in class; without the list, the class's own count. */
    val classSize: Int? get() = students?.count { it.leftAt == null } ?: cls?.studentCount
    val transferChoices: List<OptionDto> get() = classOptions.orEmpty().filter { it.id != cls?.id }

    companion object {
        /** Sessions show 15 at a time (UI-SCREENS.md section 3). */
        const val SESSIONS_STEP = 15
    }
}

sealed interface ClassEvent {
    data class Message(val text: UiText) : ClassEvent
}

/**
 * Lớp (web: ClassDetailPage.tsx with its tabs): the class, its students, sessions and exams. Each write goes to the
 * server, then everything reloads, as the web invalidates its queries. Search, filters, the schedule being edited
 * and the sort order live in [handle].
 */
class ClassViewModel(
    private val classId: String,
    private val handle: SavedStateHandle,
    private val source: ClassroomSource,
    abilities: ClassAbilities,
    private val today: () -> String = ::todayDate,
) : ViewModel() {
    private val _state = MutableStateFlow(
        ClassUiState(
            abilities = abilities,
            today = today(),
            studentSearch = handle[KEY_SEARCH] ?: "",
            showLeft = handle[KEY_SHOW_LEFT] ?: false,
            days = handle.get<IntArray>(KEY_DAYS)?.toList().orEmpty(),
            start = handle[KEY_START],
            end = handle[KEY_END],
            order = handle.get<String>(KEY_ORDER)?.let(SessionOrder::valueOf) ?: SessionOrder.Recent,
            shownSessions = handle[KEY_SHOWN] ?: ClassUiState.SESSIONS_STEP,
            extraDate = handle[KEY_EXTRA],
        )
    )
    val uiState: StateFlow<ClassUiState> = _state.asStateFlow()

    private val _events = Channel<ClassEvent>(Channel.BUFFERED)
    val events: Flow<ClassEvent> = _events.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        reload()
        // Saved here or on another screen (a form, Buổi học): show the new data
        viewModelScope.launch { source.changes.drop(1).collect { reload() } }
    }

    fun refresh() {
        _state.update { it.copy(refreshing = true) }
        reload()
    }

    private fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load() }
    }

    private suspend fun load() = coroutineScope {
        val canStudents = _state.value.abilities.canStudents
        val cls = async { runCatching { source.classDetail(classId) } }
        val students = if (canStudents) async { runCatching { source.students(classId) } } else null
        val sessions = async { runCatching { source.sessions(classId) } }
        val exams = async { runCatching { source.examsOfClass(classId) } }
        val results = listOfNotNull(cls.await(), students?.await(), sessions.await(), exams.await())
        val failure = results.firstNotNullOfOrNull { it.exceptionOrNull() }
        if (failure is CancellationException) throw failure
        val fresh = cls.await().getOrNull()
        _state.update { s ->
            s.copy(
                today = today(),
                cls = fresh ?: s.cls,
                students = students?.await()?.getOrNull() ?: s.students,
                sessions = sessions.await().getOrNull() ?: s.sessions,
                exams = exams.await().getOrNull() ?: s.exams,
                error = failure?.toUserMessage(),
                loading = false,
                refreshing = false,
            )
        }
        if (fresh != null) takeSchedule(fresh)
    }

    /**
     * The schedule card starts from the saved schedule, and starts again when the saved one changes (saved here or
     * elsewhere), as the web's effect does. A draft of the same saved schedule is kept, also after process death.
     */
    private fun takeSchedule(cls: ClassDto) {
        val saved = "${cls.scheduleDays.sorted()}|${cls.scheduleStart}|${cls.scheduleEnd}"
        if (handle.get<String>(KEY_DRAFT_OF) == saved) return
        handle[KEY_DRAFT_OF] = saved
        setDays(cls.scheduleDays)
        setHours(cls.scheduleStart, cls.scheduleEnd)
    }

    // ───── Lớp: Lưu trữ / Mở lại ─────

    fun askArchive() = _state.update { it.copy(confirmArchive = true) }

    fun dismissArchive() = _state.update { it.copy(confirmArchive = false) }

    fun confirmArchive() {
        val cls = _state.value.cls ?: return
        _state.update { it.copy(confirmArchive = false) }
        run("archive", UiText.Res(R.string.updated)) { source.setClassArchived(cls.id, cls.status != "ARCHIVED") }
    }

    // ───── Học sinh ─────

    fun searchStudents(text: String) {
        handle[KEY_SEARCH] = text
        _state.update { it.copy(studentSearch = text) }
    }

    fun setShowLeft(on: Boolean) {
        handle[KEY_SHOW_LEFT] = on
        _state.update { it.copy(showLeft = on) }
    }

    fun askRemove(student: StudentDto) = _state.update { it.copy(confirmRemove = student) }

    fun dismissRemove() = _state.update { it.copy(confirmRemove = null) }

    fun confirmRemove() {
        val st = _state.value.confirmRemove ?: return
        _state.update { it.copy(confirmRemove = null) }
        run(st.id, UiText.Res(R.string.student_left_class, listOf(st.fullName))) { source.removeStudent(classId, st.id) }
    }

    /** "Chuyển lớp": the sheet opens; the classes load the first time. */
    fun openTransfer(student: StudentDto) {
        _state.update { it.copy(transfer = student, transferTo = null) }
        if (_state.value.classOptions == null) {
            viewModelScope.launch {
                try {
                    val list = source.classOptions()
                    _state.update { it.copy(classOptions = list) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _events.send(ClassEvent.Message(UiText.Raw(e.toUserMessage())))
                }
            }
        }
    }

    fun chooseTransfer(classId: String) = _state.update { it.copy(transferTo = classId) }

    fun closeTransfer() = _state.update { it.copy(transfer = null, transferTo = null) }

    fun confirmTransfer() {
        val s = _state.value
        val st = s.transfer ?: return
        val to = s.transferTo ?: return
        if (s.busy != null) return
        _state.update { it.copy(busy = st.id) }
        viewModelScope.launch {
            try {
                source.transferStudent(classId, st.id, to)
                _state.update { it.copy(transfer = null, transferTo = null) }
                _events.send(ClassEvent.Message(UiText.Res(R.string.transferred)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(ClassEvent.Message(UiText.Raw(e.toUserMessage()))) // the sheet stays, as the web's dialog
            } finally {
                _state.update { it.copy(busy = null) }
            }
        }
    }

    // ───── Lịch học ─────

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

    fun saveSchedule() {
        val s = _state.value
        if (!s.scheduleDirty) return
        run("save", UiText.Res(R.string.schedule_saved)) { source.saveSchedule(classId, s.days, s.start, s.end) }
    }

    /** "Tạo buổi theo lịch" ("create") and "Cập nhật buổi tương lai theo lịch" ("sync"). */
    fun generate(mode: String) {
        if (_state.value.savedSchedule.isEmpty()) return
        run(mode, null) { generateMessage(source.generateSessions(classId, mode)) }
    }

    fun setExtraDate(date: String?) {
        handle[KEY_EXTRA] = date
        _state.update { it.copy(extraDate = date) }
    }

    fun addExtra() {
        val date = _state.value.extraDate ?: return
        run("extra", UiText.Res(R.string.session_added)) {
            source.addSession(classId, date)
            setExtraDate(null)
        }
    }

    fun setOrder(order: SessionOrder) {
        handle[KEY_ORDER] = order.name
        handle[KEY_SHOWN] = ClassUiState.SESSIONS_STEP
        _state.update { it.copy(order = order, shownSessions = ClassUiState.SESSIONS_STEP) }
    }

    /** The next 15 sessions, when the list nears its end. */
    fun showMoreSessions() {
        val s = _state.value
        if (s.shownSessions >= s.sessions.orEmpty().size) return
        val next = s.shownSessions + ClassUiState.SESSIONS_STEP
        handle[KEY_SHOWN] = next
        _state.update { it.copy(shownSessions = next) }
    }

    fun askDelete(session: SessionDto) = _state.update { it.copy(confirmDelete = session) }

    fun dismissDelete() = _state.update { it.copy(confirmDelete = null) }

    fun confirmDelete() {
        val session = _state.value.confirmDelete ?: return
        _state.update { it.copy(confirmDelete = null) }
        run(session.id, UiText.Res(R.string.session_deleted, listOf(session.number))) { source.deleteSession(session.id) }
    }

    /**
     * Sends one action at a time (the web's `busy`). Success shows [done], or the message the action returns;
     * a refusal shows the server's words. The reload follows from [ClassroomSource.changes].
     */
    private fun run(key: String, done: UiText?, action: suspend () -> Any?) {
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = key) }
        viewModelScope.launch {
            try {
                val result = action()
                (done ?: result as? UiText)?.let { _events.send(ClassEvent.Message(it)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(ClassEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(busy = null) }
            }
        }
    }

    private companion object {
        const val KEY_SEARCH = "studentSearch"
        const val KEY_SHOW_LEFT = "showLeft"
        const val KEY_DAYS = "days"
        const val KEY_START = "start"
        const val KEY_END = "end"
        const val KEY_DRAFT_OF = "draftOf"
        const val KEY_ORDER = "order"
        const val KEY_SHOWN = "shownSessions"
        const val KEY_EXTRA = "extraDate"
    }
}
