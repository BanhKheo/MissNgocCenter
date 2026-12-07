package com.missngoc.mobile.feature.classes

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AdaptiveList
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.CheckboxRow
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.DateField
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.FieldHint
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MenuAction
import com.missngoc.mobile.core.designsystem.components.MissNgocTabs
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.MultiChoiceChips
import com.missngoc.mobile.core.designsystem.components.OptionSheet
import com.missngoc.mobile.core.designsystem.components.OverflowMenu
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.SearchField
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.SegmentedChoice
import com.missngoc.mobile.core.designsystem.components.StatTile
import com.missngoc.mobile.core.designsystem.components.StatTileRow
import com.missngoc.mobile.core.designsystem.components.StatTone
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.components.TimeRangeField
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.formatSchedule
import com.missngoc.mobile.core.util.weekdayLabel
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.SessionDto
import com.missngoc.mobile.data.remote.StudentDto
import com.missngoc.mobile.feature.exams.ExamStatusTag
import com.missngoc.mobile.feature.exams.count
import com.missngoc.mobile.feature.exams.isManual
import com.missngoc.mobile.feature.exams.total
import com.missngoc.mobile.util.formatDate
import com.missngoc.mobile.util.formatScore

/** Where Lớp leads; the navigation decides the routes. */
data class ClassLinks(
    val back: () -> Unit = {},
    val edit: () -> Unit = {},
    val addStudent: () -> Unit = {},
    /** "Nhập từ Excel" (CLS.AD). */
    val importStudents: () -> Unit = {},
    val editStudent: (StudentDto) -> Unit = {},
    val openSession: (SessionDto) -> Unit = {},
    val openExam: (String) -> Unit = {},
    val createExam: () -> Unit = {},
    val editExam: (String) -> Unit = {},
    val openGradebook: () -> Unit = {},
)

/** What the tabs do; one object so the content can be shown in tests without a ViewModel. */
data class ClassActions(
    val refresh: () -> Unit = {},
    val askArchive: () -> Unit = {},
    val searchStudents: (String) -> Unit = {},
    val showLeft: (Boolean) -> Unit = {},
    val askRemove: (StudentDto) -> Unit = {},
    val openTransfer: (StudentDto) -> Unit = {},
    val toggleDay: (Int) -> Unit = {},
    val setHours: (String?, String?) -> Unit = { _, _ -> },
    val saveSchedule: () -> Unit = {},
    val generate: (String) -> Unit = {},
    val setExtraDate: (String?) -> Unit = {},
    val addExtra: () -> Unit = {},
    val setOrder: (SessionOrder) -> Unit = {},
    val showMore: () -> Unit = {},
    val askDelete: (SessionDto) -> Unit = {},
)

@Composable
fun ClassScreen(viewModel: ClassViewModel, links: ClassLinks) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ClassEvent.Message -> messenger?.show(event.text.resolve(context))
            }
        }
    }
    ClassContent(
        state = state,
        links = links,
        actions = ClassActions(
            refresh = viewModel::refresh,
            askArchive = viewModel::askArchive,
            searchStudents = viewModel::searchStudents,
            showLeft = viewModel::setShowLeft,
            askRemove = viewModel::askRemove,
            openTransfer = viewModel::openTransfer,
            toggleDay = viewModel::toggleDay,
            setHours = viewModel::setHours,
            saveSchedule = viewModel::saveSchedule,
            generate = viewModel::generate,
            setExtraDate = viewModel::setExtraDate,
            addExtra = viewModel::addExtra,
            setOrder = viewModel::setOrder,
            showMore = viewModel::showMoreSessions,
            askDelete = viewModel::askDelete,
        ),
    )

    val cls = state.cls
    if (state.confirmArchive && cls != null) {
        val archived = cls.status == "ARCHIVED"
        ConfirmDialog(
            title = stringResource(if (archived) R.string.class_restore_confirm else R.string.class_archive_confirm_detail),
            text = "",
            confirmLabel = stringResource(if (archived) R.string.restore else R.string.archive),
            onConfirm = viewModel::confirmArchive,
            onDismiss = viewModel::dismissArchive,
        )
    }
    state.confirmRemove?.let { st ->
        ConfirmDialog(
            title = stringResource(R.string.student_leave_title, st.fullName),
            text = stringResource(R.string.student_leave_text),
            confirmLabel = stringResource(R.string.student_leave),
            onConfirm = viewModel::confirmRemove,
            onDismiss = viewModel::dismissRemove,
            destructive = true,
        )
    }
    state.confirmDelete?.let { s ->
        ConfirmDialog(
            title = stringResource(R.string.session_delete_title, s.number),
            text = stringResource(R.string.session_delete_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete,
            destructive = true,
        )
    }
    state.transfer?.let { st ->
        OptionSheet(
            title = stringResource(R.string.transfer_title, st.fullName),
            choices = state.transferChoices.map { Choice(it.id, it.label) },
            selected = state.transferTo,
            onSelect = viewModel::chooseTransfer,
            onDismiss = viewModel::closeTransfer,
            footer = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                    FieldHint(stringResource(R.string.transfer_note))
                    PrimaryButton(
                        stringResource(R.string.transfer_action), viewModel::confirmTransfer, Modifier.fillMaxWidth(),
                        enabled = state.transferTo != null, loading = state.busy == st.id, icon = R.drawable.ic_swap,
                    )
                }
            },
        )
    }
}

@Composable
fun ClassContent(state: ClassUiState, links: ClassLinks, actions: ClassActions) {
    val cls = state.cls
    val tabs = classTabs(state.abilities)
    var tabName by rememberSaveable { mutableStateOf(firstClassTab(state.abilities).name) }
    val tab = ClassTab.valueOf(tabName).takeIf { it in tabs } ?: firstClassTab(state.abilities)
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(
            title = cls?.name ?: stringResource(R.string.title_class),
            subtitle = cls?.let { classSubtitle(it) },
            onBack = links.back,
            actions = {
                if (cls != null) {
                    ClassStatusTag(cls)
                    if (state.abilities.canEditClass) {
                        val archived = cls.status == "ARCHIVED"
                        OverflowMenu(
                            stringResource(R.string.class_actions),
                            listOf(
                                MenuAction(stringResource(R.string.edit), R.drawable.ic_edit, onClick = links.edit),
                                MenuAction(
                                    stringResource(if (archived) R.string.restore else R.string.archive),
                                    if (archived) R.drawable.ic_undo else R.drawable.ic_inbox,
                                    enabled = state.busy == null,
                                    onClick = actions.askArchive,
                                ),
                            ),
                        )
                    }
                }
            },
        )
        MissNgocTabs(tabs.map { stringResource(it.title) }, tabs.indexOf(tab), { tabName = tabs[it].name })
        RefreshBox(state.refreshing, actions.refresh, Modifier.fillMaxSize()) {
            val status = @Composable { LoadStatus(state, actions.refresh) }
            when (tab) {
                ClassTab.Info -> InfoTab(state, status)
                ClassTab.Students -> StudentsTab(state, links, actions, status)
                ClassTab.Schedule -> ScheduleTab(state, links, actions, status)
                ClassTab.Tracking -> TrackingTab(state, links, status)
                ClassTab.Exams -> ExamsTab(state, links, status)
            }
        }
    }
}

private val ClassTab.title: Int
    get() = when (this) {
        ClassTab.Info -> R.string.tab_class_info
        ClassTab.Students -> R.string.tab_class_students
        ClassTab.Schedule -> R.string.tab_class_schedule
        ClassTab.Tracking -> R.string.tab_class_tracking
        ClassTab.Exams -> R.string.tab_class_exams
    }

/** "GV: Nguyễn Lan · Lịch: T3 + T5 (18h00-19h30)". */
@Composable
private fun classSubtitle(cls: ClassDto): String? {
    val schedule = formatSchedule(cls.scheduleDays, cls.scheduleStart, cls.scheduleEnd)
    return listOfNotNull(
        cls.teacher?.let { stringResource(R.string.class_subtitle_teacher, it.fullName) },
        schedule.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.class_subtitle_schedule, it) },
    ).joinToString(" · ").ifEmpty { null }
}

@Composable
private fun ClassStatusTag(cls: ClassDto) {
    if (cls.status == "ACTIVE") StatusTag(stringResource(R.string.class_active), TagTone.Green)
    else StatusTag(stringResource(R.string.class_archived), TagTone.Blue)
}

/** First load, and a failed load: an error alone, a warning over data already shown. */
@Composable
private fun LoadStatus(state: ClassUiState, onRetry: () -> Unit) {
    val error = state.error
    when {
        error != null && state.cls == null ->
            Banner(stringResource(R.string.load_failed_class, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = onRetry)
        error != null -> Banner(stringResource(R.string.refresh_failed_class), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = onRetry)
        state.loading && state.cls == null -> LoadingCards(stringResource(R.string.loading_class))
    }
}

// ───── Chung ─────

@Composable
private fun InfoTab(state: ClassUiState, status: @Composable () -> Unit) {
    val cls = state.cls
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.screenPadding), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
        status()
        if (cls == null) return@Column
        val facts: List<Pair<String, @Composable () -> Unit>> = listOf(
            stringResource(R.string.fact_code) to { FactText(cls.code ?: "—") },
            stringResource(R.string.fact_name) to { FactText(cls.name) },
            stringResource(R.string.fact_level) to { FactText(cls.level ?: "—") },
            stringResource(R.string.fact_teacher) to { FactText(cls.teacher?.fullName ?: "—") },
            stringResource(R.string.fact_schedule) to { FactText(formatSchedule(cls.scheduleDays, cls.scheduleStart, cls.scheduleEnd).ifEmpty { "—" }) },
            stringResource(R.string.fact_status) to { ClassStatusTag(cls) },
            stringResource(R.string.fact_start) to { FactText(cls.startDate?.let(::formatDate) ?: "—") },
            stringResource(R.string.fact_end) to { FactText(cls.endDate?.let(::formatDate) ?: "—") },
            stringResource(R.string.fact_size) to { FactText(cls.studentCount.toString()) },
            stringResource(R.string.fact_exams) to { FactText(cls.examCount.toString()) },
        )
        // Two columns when wide, as the web's Descriptions
        facts.chunked(if (isCompactWidth) 1 else 2).forEach { row ->
            Row(Modifier.fillMaxWidth().widthIn(max = Dimens.maxTextWidth * 2), horizontalArrangement = Arrangement.spacedBy(Dimens.space16)) {
                row.forEach { (label, value) ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = MissNgocTheme.colors.muted, modifier = Modifier.widthIn(min = 120.dp).padding(end = Dimens.space12))
                        value()
                    }
                }
                if (row.size == 1 && !isCompactWidth) Row(Modifier.weight(1f)) {}
            }
        }
    }
}

@Composable
private fun FactText(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MissNgocTheme.colors.text)

// ───── Học sinh ─────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentsTab(state: ClassUiState, links: ClassLinks, actions: ClassActions, status: @Composable () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val canEdit = state.abilities.canEditClass
    val students = state.visibleStudents
    AdaptiveList(
        items = students,
        key = { it.id },
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                status()
                SearchField(state.studentSearch, actions.searchStudents, stringResource(R.string.student_search))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                    if (canEdit) PrimaryButton(stringResource(R.string.add_student), links.addStudent, icon = R.drawable.ic_user_add)
                    if (canEdit) SecondaryButton(stringResource(R.string.import_excel), links.importStudents, icon = R.drawable.ic_file_excel)
                    SecondaryButton(
                        if (state.students != null) stringResource(R.string.left_count, state.leftCount) else stringResource(R.string.left_students),
                        { actions.showLeft(!state.showLeft) },
                        icon = R.drawable.ic_user_delete,
                    )
                }
                CheckboxRow(stringResource(R.string.show_left_students), state.showLeft, actions.showLeft)
                when {
                    state.students == null -> if (state.loading) LoadingCards(stringResource(R.string.loading_students))
                    students.isEmpty() && state.studentSearch.isNotBlank() -> EmptyState(stringResource(R.string.no_matching_students))
                    students.isEmpty() -> EmptyState(stringResource(R.string.capture_no_students))
                }
            }
        },
    ) { st ->
        val open = expanded == st.id
        val details = if (open) {
            listOf(
                stringResource(R.string.student_dob_line, st.dob?.let(::formatDate) ?: "—"),
                stringResource(R.string.parent_phone_line, st.parentPhone ?: "—"),
                stringResource(R.string.joined_line, st.joinedAt?.let(::formatDate) ?: "—"),
            )
        } else emptyList()
        ListCard(
            title = st.fullName,
            onClick = { expanded = if (open) null else st.id },
            meta = (listOf(st.studentCode) + details).joinToString("\n"),
            dimmed = st.leftAt != null,
            menu = if (canEdit && st.leftAt == null) {
                {
                    OverflowMenu(
                        stringResource(R.string.row_actions, st.fullName),
                        listOf(
                            MenuAction(stringResource(R.string.edit), R.drawable.ic_edit) { links.editStudent(st) },
                            MenuAction(stringResource(R.string.transfer_class), R.drawable.ic_swap) { actions.openTransfer(st) },
                            MenuAction(stringResource(R.string.student_leave), R.drawable.ic_user_delete, danger = true) { actions.askRemove(st) },
                        ),
                        enabled = state.busy == null,
                    )
                }
            } else null,
            tags = if (st.leftAt != null) ({ StatusTag(stringResource(R.string.student_left_tag), TagTone.Neutral) }) else null,
        )
    }
}

// ───── Lịch học ─────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleTab(state: ClassUiState, links: ClassLinks, actions: ClassActions, status: @Composable () -> Unit) {
    val sessions = state.orderedSessions.take(state.shownSessions)
    val canSessions = state.abilities.canSessions
    val saved = state.savedSchedule
    AdaptiveList(
        items = sessions,
        key = { it.id },
        onNearEnd = actions.showMore,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
                status()
                if (state.cls != null) ScheduleCard(state, actions)
                if (canSessions && state.cls != null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        PrimaryButton(
                            stringResource(R.string.generate_sessions), { actions.generate("create") },
                            enabled = saved.isNotEmpty() && state.busy == null, loading = state.busy == "create", icon = R.drawable.ic_calendar,
                        )
                        SecondaryButton(
                            stringResource(R.string.sync_sessions), { actions.generate("sync") },
                            enabled = saved.isNotEmpty() && state.busy == null, loading = state.busy == "sync", icon = R.drawable.ic_sync,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalAlignment = Alignment.CenterVertically) {
                        DateField(
                            stringResource(R.string.extra_session_date), state.extraDate, actions.setExtraDate, Modifier.weight(1f),
                            placeholder = stringResource(R.string.add_session), clearable = true,
                        )
                        SecondaryButton(
                            stringResource(R.string.create), actions.addExtra,
                            enabled = state.extraDate != null && state.busy == null, loading = state.busy == "extra", icon = R.drawable.ic_plus,
                        )
                    }
                }
                SegmentedChoice(
                    listOf(Choice(SessionOrder.Recent, stringResource(R.string.order_recent)), Choice(SessionOrder.Number, stringResource(R.string.order_number))),
                    state.order,
                    actions.setOrder,
                )
                when {
                    state.sessions == null -> if (state.loading) LoadingCards(stringResource(R.string.loading_sessions))
                    sessions.isEmpty() -> EmptyState(stringResource(R.string.no_sessions))
                }
            }
        },
    ) { s -> SessionCard(s, state, links, actions) }
}

@Composable
private fun ScheduleCard(state: ClassUiState, actions: ClassActions) {
    val colors = MissNgocTheme.colors
    val canEdit = state.abilities.canEditClass
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, colors.border, MissNgocTheme.shapes.card)
            .padding(Dimens.space16),
        verticalArrangement = Arrangement.spacedBy(Dimens.space12),
    ) {
        Text(stringResource(R.string.weekly_schedule), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.heading)
        Text(
            if (state.savedSchedule.isNotEmpty()) stringResource(R.string.schedule_now, state.savedSchedule) else stringResource(R.string.schedule_none),
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
        )
        if (state.scheduleDirty && canEdit) Banner(stringResource(R.string.schedule_unsaved), BannerTone.Info)
        MultiChoiceChips(DAY_NAMES.mapIndexed { i, name -> Choice(i + 1, name) }, state.days, actions.toggleDay, enabled = canEdit)
        Text(stringResource(R.string.schedule_hours), style = MaterialTheme.typography.bodyMedium, color = colors.text)
        TimeRangeField(stringResource(R.string.schedule_hours), state.start, state.end, actions.setHours, enabled = canEdit)
        if (canEdit) {
            PrimaryButton(
                stringResource(R.string.save_schedule), actions.saveSchedule,
                enabled = state.scheduleDirty && state.busy == null, loading = state.busy == "save", icon = R.drawable.ic_save,
            )
        }
    }
}

@Composable
private fun SessionCard(s: SessionDto, state: ClassUiState, links: ClassLinks, actions: ClassActions) {
    val size = state.cls?.studentCount ?: 0
    ListCard(
        title = "${weekdayLabel(s.date)} ${formatDate(s.date)}",
        onClick = { links.openSession(s) },
        meta = listOfNotNull(stringResource(R.string.session_number, s.number), s.note).joinToString(" · "),
        menu = {
            OverflowMenu(
                stringResource(R.string.session_actions, s.number),
                listOfNotNull(
                    MenuAction(stringResource(R.string.take_attendance), R.drawable.ic_calendar) { links.openSession(s) },
                    if (state.abilities.canSessions) MenuAction(stringResource(R.string.delete_session), R.drawable.ic_delete, danger = true, enabled = state.busy == null) { actions.askDelete(s) } else null,
                ),
            )
        },
    ) {
        if (s.id == state.nextSessionId) {
            StatusTag(stringResource(if (s.date.take(10) == state.today) R.string.today else R.string.next_session), TagTone.Blue)
        }
        if (isPlanned(s, state.today)) StatusTag(stringResource(R.string.session_planned), TagTone.Neutral)
        else StatusTag(stringResource(R.string.session_held), TagTone.Green)
        StatusTag(
            if (s.attendanceCount > 0) stringResource(R.string.attendance_of, s.attendanceCount, size) else stringResource(R.string.no_attendance),
            TagTone.Neutral,
        )
        s.exams.forEach { StatusTag(stringResource(R.string.session_exam, it.title), TagTone.Blue) }
    }
}

// ───── Theo dõi ─────

@Composable
private fun TrackingTab(state: ClassUiState, links: ClassLinks, status: @Composable () -> Unit) {
    val sessions = state.sessions
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.screenPadding), verticalArrangement = Arrangement.spacedBy(Dimens.space16)) {
        status()
        StatTileRow {
            StatTile(stringResource(R.string.tile_class_size), state.classSize?.toString() ?: "—")
            StatTile(stringResource(R.string.tile_held), sessions?.let { "${heldCount(it, state.today)}/${it.size}" } ?: "—")
            StatTile(stringResource(R.string.tile_recorded), sessions?.let { recordedCount(it).toString() } ?: "—", tone = StatTone.Good)
        }
        Text(stringResource(R.string.tracking_note), style = MaterialTheme.typography.bodyMedium, color = MissNgocTheme.colors.muted)
        Row { PrimaryButton(stringResource(R.string.open_gradebook), links.openGradebook, icon = R.drawable.ic_table) }
    }
}

// ───── Kiểm tra ─────

@Composable
private fun ExamsTab(state: ClassUiState, links: ClassLinks, status: @Composable () -> Unit) {
    val exams = state.exams.orEmpty()
    AdaptiveList(
        items = exams,
        key = { it.id },
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                status()
                if (state.abilities.canExam) {
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        PrimaryButton(stringResource(R.string.create_exam), links.createExam, icon = R.drawable.ic_plus)
                    }
                }
                when {
                    state.exams == null -> if (state.loading) LoadingCards(stringResource(R.string.loading_exams))
                    exams.isEmpty() -> EmptyState(stringResource(R.string.class_no_exams))
                }
            }
        },
    ) { exam -> ClassExamCard(exam, state.abilities.canExam, links) }
}

@Composable
private fun ClassExamCard(exam: ExamDto, canExam: Boolean, links: ClassLinks) {
    val date = listOfNotNull(formatDate(exam.examDate), exam.category?.name).joinToString(" · ")
    ListCard(
        title = exam.title,
        onClick = { links.openExam(exam.id) },
        meta = stringResource(R.string.class_exam_meta, date, formatScore(exam.maxScore)),
        dimmed = exam.status != "OPEN",
        menu = if (canExam) {
            { OverflowMenu(stringResource(R.string.row_actions, exam.title), listOf(MenuAction(stringResource(R.string.edit_exam), R.drawable.ic_edit) { links.editExam(exam.id) })) }
        } else null,
    ) {
        StatusTag(stringResource(R.string.graded_of, exam.count(SubmissionStatus.GRADED), exam.total), TagTone.Neutral)
        if (exam.isManual) StatusTag(stringResource(R.string.manual_exam), TagTone.Purple)
        ExamStatusTag(exam)
    }
}
