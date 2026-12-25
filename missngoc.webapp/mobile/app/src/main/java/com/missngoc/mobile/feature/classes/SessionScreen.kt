package com.missngoc.mobile.feature.classes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AdaptiveList
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.CheckboxRow
import com.missngoc.mobile.core.designsystem.components.CodeChip
import com.missngoc.mobile.core.designsystem.components.CodeChips
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.SaveBar
import com.missngoc.mobile.core.designsystem.components.SearchField
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.components.UnsavedGuard
import com.missngoc.mobile.core.designsystem.components.editedLine
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.serverColor
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.core.util.todayDate
import com.missngoc.mobile.core.util.weekdayLabel
import com.missngoc.mobile.core.util.ymd
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.remote.ScoreCell
import com.missngoc.mobile.data.remote.SessionDetailDto
import com.missngoc.mobile.data.remote.SessionExam
import com.missngoc.mobile.data.remote.SessionStudent
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.AttendanceItem
import com.missngoc.mobile.data.repository.ClassroomSource
import com.missngoc.mobile.util.formatDate
import com.missngoc.mobile.util.formatScore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SessionUiState(
    val canEdit: Boolean = false,
    val today: String = "",
    val detail: SessionDetailDto? = null,
    val template: GradebookTemplateDto? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    /** New attendance codes by student; a null value clears the code. */
    val statusEdits: Map<String, String?> = emptyMap(),
    val homeworkEdits: Map<String, String?> = emptyMap(),
    val restPresent: Boolean = false,
    val restHomework: Boolean = false,
    val search: String = "",
    val saving: Boolean = false,
    /** "Còn thay đổi chưa lưu" is open. */
    val askLeave: Boolean = false,
) {
    private val students: List<SessionStudent> get() = detail?.students.orEmpty()
    private val codes: GradebookTemplateDto get() = template ?: GradebookTemplateDto()
    val counts: AttendanceCounts get() = attendanceCounts(students, statusEdits, codes)
    val changes: List<AttendanceItem> get() = attendanceChanges(students, statusEdits, homeworkEdits, restPresent, restHomework, codes)
    val dirty: Boolean get() = changes.isNotEmpty()
    val shown: List<SessionStudent> get() = shownStudents(students, search)
    fun statusOf(st: SessionStudent): String? = codeOf(st.status, statusEdits, st.studentId)
    fun homeworkOf(st: SessionStudent): String? = codeOf(st.homework, homeworkEdits, st.studentId)
    fun edited(st: SessionStudent): Boolean = isEdited(st.studentId, statusEdits, homeworkEdits)
}

sealed interface SessionEvent {
    data class Message(val text: UiText) : SessionEvent
}

/**
 * Buổi học (web: SessionPage.tsx): attendance and homework of every student, one tap per code, saved together;
 * "Lưu" sends only the students that changed. Edits live in [handle], so rotation and process death keep them.
 * Without EDIT_SESSIONS ([canEdit] false) the codes are only shown.
 */
class SessionViewModel(
    private val sessionId: String,
    private val handle: SavedStateHandle,
    private val source: ClassroomSource,
    canEdit: Boolean,
    private val today: () -> String = ::todayDate,
) : ViewModel() {
    private val _state = MutableStateFlow(
        SessionUiState(
            canEdit = canEdit,
            today = today(),
            statusEdits = handle.get<HashMap<String, String?>>(KEY_STATUS).orEmpty(),
            homeworkEdits = handle.get<HashMap<String, String?>>(KEY_HOMEWORK).orEmpty(),
            restPresent = handle[KEY_REST_PRESENT] ?: false,
            restHomework = handle[KEY_REST_HOMEWORK] ?: false,
            search = handle[KEY_SEARCH] ?: "",
        )
    )
    val uiState: StateFlow<SessionUiState> = _state.asStateFlow()

    private val _events = Channel<SessionEvent>(Channel.BUFFERED)
    val events: Flow<SessionEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch { load() }
    }

    private suspend fun load() = coroutineScope {
        val detail = async { runCatching { source.session(sessionId) } }
        val template = async { runCatching { source.template() } }
        val failure = detail.await().exceptionOrNull() ?: template.await().exceptionOrNull()
        if (failure is CancellationException) throw failure
        _state.update { s ->
            s.copy(
                today = today(),
                detail = detail.await().getOrNull() ?: s.detail,
                template = template.await().getOrNull() ?: s.template,
                error = failure?.toUserMessage(),
                loading = false,
                refreshing = false,
            )
        }
    }

    /** Tapping a code: the selected one clears it. */
    fun tapStatus(studentId: String, code: String) {
        val s = _state.value
        if (!s.canEdit) return
        val st = s.detail?.students?.firstOrNull { it.studentId == studentId } ?: return
        setStatusEdits(s.statusEdits + (studentId to tapCode(s.statusOf(st), code)))
    }

    fun tapHomework(studentId: String, code: String) {
        val s = _state.value
        if (!s.canEdit) return
        val st = s.detail?.students?.firstOrNull { it.studentId == studentId } ?: return
        setHomeworkEdits(s.homeworkEdits + (studentId to tapCode(s.homeworkOf(st), code)))
    }

    fun setRestPresent(on: Boolean) {
        handle[KEY_REST_PRESENT] = on
        _state.update { it.copy(restPresent = on) }
    }

    fun setRestHomework(on: Boolean) {
        handle[KEY_REST_HOMEWORK] = on
        _state.update { it.copy(restHomework = on) }
    }

    fun search(text: String) {
        handle[KEY_SEARCH] = text
        _state.update { it.copy(search = text) }
    }

    /** "Bỏ thay đổi". */
    fun discard() {
        setStatusEdits(emptyMap())
        setHomeworkEdits(emptyMap())
        setRestPresent(false)
        setRestHomework(false)
    }

    fun save() {
        val s = _state.value
        if (s.saving) return
        val items = s.changes
        if (items.isEmpty()) {
            viewModelScope.launch { _events.send(SessionEvent.Message(UiText.Res(R.string.nothing_to_save))) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                source.saveAttendance(sessionId, items)
                // Fresh codes first, then the edits go: the rows never show the old codes in between
                load()
                discard()
                _events.send(SessionEvent.Message(UiText.Res(R.string.attendance_saved, listOf(items.size))))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(SessionEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    /** Back with changes: ask first. Returns whether the screen may close now. */
    fun requestLeave(): Boolean {
        if (!_state.value.dirty) return true
        _state.update { it.copy(askLeave = true) }
        return false
    }

    fun stay() = _state.update { it.copy(askLeave = false) }

    private fun setStatusEdits(edits: Map<String, String?>) {
        handle[KEY_STATUS] = HashMap(edits)
        _state.update { it.copy(statusEdits = edits) }
    }

    private fun setHomeworkEdits(edits: Map<String, String?>) {
        handle[KEY_HOMEWORK] = HashMap(edits)
        _state.update { it.copy(homeworkEdits = edits) }
    }

    private companion object {
        const val KEY_STATUS = "statusEdits"
        const val KEY_HOMEWORK = "homeworkEdits"
        const val KEY_REST_PRESENT = "restPresent"
        const val KEY_REST_HOMEWORK = "restHomework"
        const val KEY_SEARCH = "search"
    }
}

/** What the screen does; one object so the content can be shown in tests without a ViewModel. */
data class SessionActions(
    val back: () -> Unit = {},
    val refresh: () -> Unit = {},
    val search: (String) -> Unit = {},
    val tapStatus: (String, String) -> Unit = { _, _ -> },
    val tapHomework: (String, String) -> Unit = { _, _ -> },
    val restPresent: (Boolean) -> Unit = {},
    val restHomework: (Boolean) -> Unit = {},
    val discard: () -> Unit = {},
    val save: () -> Unit = {},
    val openExam: (String) -> Unit = {},
)

@Composable
fun SessionScreen(viewModel: SessionViewModel, onBack: () -> Unit, onOpenExam: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SessionEvent.Message -> messenger?.show(event.text.resolve(context))
            }
        }
    }
    UnsavedGuard(
        dirty = state.dirty,
        asking = state.askLeave,
        onAsk = { viewModel.requestLeave() },
        onStay = viewModel::stay,
        onLeave = {
            viewModel.stay()
            onBack()
        },
    )
    SessionContent(
        state,
        SessionActions(
            back = { if (viewModel.requestLeave()) onBack() },
            refresh = viewModel::refresh,
            search = viewModel::search,
            tapStatus = viewModel::tapStatus,
            tapHomework = viewModel::tapHomework,
            restPresent = viewModel::setRestPresent,
            restHomework = viewModel::setRestHomework,
            discard = viewModel::discard,
            save = viewModel::save,
            openExam = onOpenExam,
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionContent(state: SessionUiState, actions: SessionActions) {
    val detail = state.detail
    val template = state.template
    val attCodes = remember(template) { template?.attendanceCodes.orEmpty().map { CodeChip(it.code, it.label, serverColor(it.fill), serverColor(it.font)) } }
    val hwCodes = remember(template) { template?.homeworkCodes.orEmpty().map { CodeChip(it.code, it.label, serverColor(it.fill), serverColor(it.font)) } }
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(
            title = detail?.let { stringResource(R.string.session_title, it.number, formatDate(it.date)) } ?: stringResource(R.string.title_session),
            subtitle = detail?.let { listOfNotNull(weekdayLabel(it.date), it.className, it.note).joinToString(" · ") },
            onBack = actions.back,
            actions = {
                if (detail != null) {
                    if (ymd(detail.date) > state.today) StatusTag(stringResource(R.string.session_planned), TagTone.Neutral)
                    else StatusTag(stringResource(R.string.session_held), TagTone.Green)
                }
            },
        )
        RefreshBox(state.refreshing, actions.refresh, Modifier.weight(1f).fillMaxWidth()) {
            AdaptiveList(
                items = if (detail != null && template != null) state.shown else emptyList(),
                key = { it.studentId },
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        val error = state.error
                        when {
                            error != null && (detail == null || template == null) ->
                                Banner(stringResource(R.string.load_failed_session, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.refresh)
                            error != null ->
                                Banner(stringResource(R.string.refresh_failed_session), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = actions.refresh)
                            state.loading -> LoadingCards(stringResource(R.string.loading_session))
                        }
                        if (detail != null && template != null) SessionHeader(state, detail, actions)
                    }
                },
            ) { st -> StudentAttendance(st, state, detail?.exams.orEmpty(), attCodes, hwCodes, actions) }
        }
        if (state.canEdit) {
            SaveBar(
                text = if (state.dirty) stringResource(R.string.unsaved_students, state.changes.size) else stringResource(R.string.no_changes),
                dirty = state.dirty,
                onDiscard = actions.discard,
                onSave = actions.save,
                saving = state.saving,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionHeader(state: SessionUiState, detail: SessionDetailDto, actions: SessionActions) {
    val colors = MissNgocTheme.colors
    val template = state.template ?: return
    if (detail.exams.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space6), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.session_exams), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            detail.exams.forEach { ExamLink(it.title) { actions.openExam(it.id) } }
        }
    }
    val counts = state.counts
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space20), verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        Count(stringResource(R.string.count_size), counts.total, colors.heading)
        Count(stringResource(R.string.count_here), counts.here, colors.success)
        Count(stringResource(R.string.count_away), counts.away, colors.danger)
        Count(stringResource(R.string.count_none), counts.none, colors.muted)
    }
    SearchField(state.search, actions.search, stringResource(R.string.session_search))
    if (state.canEdit) {
        FlowRow {
            CheckboxRow(stringResource(R.string.rest_present), state.restPresent, actions.restPresent, enabled = presentCode(template) != null)
            CheckboxRow(
                stringResource(R.string.rest_homework, template.homeworkCodes.firstOrNull()?.label ?: stringResource(R.string.homework_done_default)),
                state.restHomework, actions.restHomework, enabled = doneCode(template) != null,
            )
        }
    }
    if (state.shown.isEmpty()) EmptyState(stringResource(R.string.session_no_match))
}

@Composable
private fun Count(label: String, value: Int, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space6)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MissNgocTheme.colors.text)
        Text(value.toString(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
    }
}

/** An exam of the session as a blue tag that opens the exam. */
@Composable
private fun ExamLink(title: String, onClick: () -> Unit) {
    val pair = MissNgocTheme.colors.tagBlue
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        color = pair.text,
        modifier = Modifier
            .clip(MissNgocTheme.shapes.card)
            .background(pair.background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    )
}

@Composable
private fun StudentAttendance(
    st: SessionStudent,
    state: SessionUiState,
    exams: List<SessionExam>,
    attCodes: List<CodeChip>,
    hwCodes: List<CodeChip>,
    actions: SessionActions,
) {
    val colors = MissNgocTheme.colors
    val edited = state.edited(st)
    val editedText = stringResource(R.string.edited)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.field)
            .background(colors.surface)
            .border(1.dp, colors.border, MissNgocTheme.shapes.field)
            .editedLine(edited, colors.primary)
            .semantics { if (edited) stateDescription = editedText }
            .padding(Dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            Text(st.fullName, style = MaterialTheme.typography.titleSmall, color = colors.heading, modifier = Modifier.weight(1f))
            Text(st.studentCode, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        CodeChips(stringResource(R.string.attendance_of_student, st.fullName), attCodes, state.statusOf(st), { actions.tapStatus(st.studentId, it) }, enabled = state.canEdit)
        CodeChips(stringResource(R.string.homework_of_student, st.fullName), hwCodes, state.homeworkOf(st), { actions.tapHomework(st.studentId, it) }, enabled = state.canEdit)
        exams.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                Text(e.title, style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.weight(1f))
                ScoreText(st.scores[e.id], e.maxScore)
            }
        }
    }
}

/** A score, "Vắng", "Đang chấm", or "—" when not graded (SessionPage.tsx `ScoreText`). */
@Composable
private fun ScoreText(cell: ScoreCell?, maxScore: Double) {
    val colors = MissNgocTheme.colors
    val score = cell?.score
    when {
        cell == null || cell.status == SubmissionStatus.NO_IMAGE -> Text("—", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        cell.status == SubmissionStatus.ABSENT -> StatusTag(stringResource(R.string.status_absent), TagTone.Neutral)
        score == null -> Text(stringResource(R.string.grading_now), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        else -> Row {
            Text(formatScore(score), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = colors.text)
            Text("/${formatScore(maxScore)}", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
    }
}
