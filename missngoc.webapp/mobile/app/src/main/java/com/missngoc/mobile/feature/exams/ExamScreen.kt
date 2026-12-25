package com.missngoc.mobile.feature.exams

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.work.WorkInfo
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.missngoc.mobile.core.designsystem.components.MenuAction
import com.missngoc.mobile.core.designsystem.components.OverflowMenu
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.core.designsystem.components.AccentButton
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.BubbleMeter
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.FilterMenu
import com.missngoc.mobile.core.designsystem.components.InkBlock
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTabs
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.ScoreBadge
import com.missngoc.mobile.core.designsystem.components.SearchField
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.StatTile
import com.missngoc.mobile.core.designsystem.components.StatTileRow
import com.missngoc.mobile.core.designsystem.components.StatTone
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.StudentRow
import com.missngoc.mobile.core.designsystem.components.SubmissionStatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.components.statusLook
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.rating
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.util.formatDate
import com.missngoc.mobile.util.formatScore
import kotlinx.coroutines.launch

/** What the account may do on this exam: grade and review (GRD.USER), view a graded paper (VIEW_SUBMISSION). */
data class ExamAbilities(
    val canGrade: Boolean,
    val canView: Boolean = canGrade,
    /** EXAM.AD; with [attendance] (ATT.USER) a manual exam can be edited too (ExamDetailPage.tsx). */
    val examAdmin: Boolean = false,
    val attendance: Boolean = false,
    /** VIEW_REPORT: Xuất Excel, Mở bảng điểm, Thống kê câu sai (the stats API refuses others). */
    val canReport: Boolean = false,
)

/**
 * Bài kiểm tra (UI-SCREENS.md section 14): Bài làm, Đáp án ([keysTab], only with EXAM.AD or GRD.USER), Thống kê câu
 * sai ([statsTab], only with VIEW_REPORT). A manual exam has Điểm and Thông tin.
 */
@Composable
fun ExamScreen(
    examId: String,
    viewModel: ExamViewModel,
    abilities: ExamAbilities,
    onBack: () -> Unit,
    onCapture: (examId: String, studentId: String?) -> Unit,
    onReview: () -> Unit = {},
    onOpenPaper: (submissionId: String) -> Unit = {},
    onEditExam: () -> Unit = {},
    onOpenReport: () -> Unit = {},
    /** "Nhập điểm trong sổ điểm" of a manual exam: Sổ điểm of the class. */
    onOpenGradebook: ((classId: String) -> Unit)? = null,
    statsTab: (@Composable () -> Unit)? = null,
    keysTab: (@Composable () -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val save = com.missngoc.mobile.feature.common.rememberFileSaver()
    val context = LocalContext.current
    val container = context.appContainer
    val messenger = LocalMessenger.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val watch by remember(examId) { container.gradingRepository.watchStatus(examId) }.observeAsState()
    val watching = watch.orEmpty().any { !it.state.isFinished && it.state != WorkInfo.State.CANCELLED }
    var askNotifications by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // Notifications are not posted for the exam in front (README, Notifications)
    DisposableEffect(examId, lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> container.notifier.examShown(examId)
                Lifecycle.Event.ON_STOP -> container.notifier.examHidden(examId)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            container.notifier.examHidden(examId)
        }
    }
    LaunchedEffect(viewModel) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.keepFresh() } }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ExamEvent.Message -> messenger?.show(event.text.resolve(context))
                is ExamEvent.Exported -> save(event.file)
                ExamEvent.GradingStarted -> {
                    // Asked once, the first time grading starts, on Android 13 and later
                    val needed = Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (needed && !container.preferences.notificationsAsked()) askNotifications = true
                }
            }
        }
    }

    ExamContent(
        state = state,
        abilities = abilities,
        watching = watching,
        onBack = onBack,
        actions = ExamActions(
            refresh = viewModel::refresh,
            gradeNew = viewModel::gradeNew,
            regrade = viewModel::askRegrade,
            uploadBatch = { onCapture(examId, null) },
            search = viewModel::search,
            status = viewModel::setStatus,
            sort = viewModel::setSort,
            clearFilters = viewModel::clearFilters,
            capture = { onCapture(examId, it.studentId) },
            markAbsent = viewModel::askAbsent,
            unmarkAbsent = viewModel::unmarkAbsent,
            clearImages = viewModel::askClear,
            review = onReview,
            openPaper = { row -> row.submissionId?.let(onOpenPaper) },
            editExam = onEditExam,
            toggleArchive = viewModel::toggleArchive,
            openReport = onOpenReport,
            export = viewModel::export,
            openGradebook = onOpenGradebook,
        ),
        statsTab = statsTab,
        keysTab = keysTab,
    )

    if (state.confirmRegrade) {
        val exam = state.exam
        ConfirmDialog(
            title = stringResource(R.string.regrade_title, if (exam != null) regradeCount(exam) else 0),
            text = stringResource(R.string.regrade_text),
            confirmLabel = stringResource(R.string.regrade),
            onConfirm = viewModel::confirmRegrade,
            onDismiss = viewModel::dismissRegrade,
            destructive = true,
        )
    }
    state.confirmAbsent?.let { row ->
        ConfirmDialog(
            title = stringResource(R.string.mark_absent_title, row.fullName),
            text = "",
            confirmLabel = stringResource(R.string.mark_absent_action),
            onConfirm = viewModel::confirmAbsent,
            onDismiss = viewModel::dismissAbsent,
        )
    }
    state.confirmClear?.let { row ->
        ConfirmDialog(
            title = stringResource(R.string.clear_images_title, row.imageCount, row.fullName),
            text = stringResource(R.string.clear_images_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = viewModel::confirmClear,
            onDismiss = viewModel::dismissClear,
            destructive = true,
        )
    }
    if (askNotifications) {
        val done: (Boolean) -> Unit = { allow ->
            askNotifications = false
            scope.launch { container.preferences.setNotificationsAsked() }
            if (allow && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        ConfirmDialog(
            title = stringResource(R.string.notify_permission_text),
            text = "",
            confirmLabel = stringResource(R.string.allow),
            dismissLabel = stringResource(R.string.later),
            onConfirm = { done(true) },
            onDismiss = { done(false) },
        )
    }
}

/** What the buttons of the screen do; one object so the content can be shown in tests without a ViewModel. */
data class ExamActions(
    val refresh: () -> Unit = {},
    val gradeNew: () -> Unit = {},
    val regrade: () -> Unit = {},
    val uploadBatch: () -> Unit = {},
    val search: (String) -> Unit = {},
    val status: (String) -> Unit = {},
    val sort: (PaperSort) -> Unit = {},
    val clearFilters: () -> Unit = {},
    val capture: (SubmissionRowDto) -> Unit = {},
    val markAbsent: (SubmissionRowDto) -> Unit = {},
    val unmarkAbsent: (SubmissionRowDto) -> Unit = {},
    val clearImages: (SubmissionRowDto) -> Unit = {},
    /** "Duyệt (N)": Bài cần duyệt. */
    val review: () -> Unit = {},
    /** Duyệt bài of one paper: row tap, "Xem bài đã chấm", "Sửa kết quả chấm". */
    val openPaper: (SubmissionRowDto) -> Unit = {},
    /** Menu "Sửa thông tin bài". */
    val editExam: () -> Unit = {},
    /** Menu "Lưu trữ bài" / "Mở lại bài". */
    val toggleArchive: () -> Unit = {},
    /** Menu "Mở bảng điểm". */
    val openReport: () -> Unit = {},
    /** "Xuất Excel" of the score report. */
    val export: () -> Unit = {},
    /** "Nhập điểm trong sổ điểm"; null hides it. */
    val openGradebook: ((classId: String) -> Unit)? = null,
)

@Composable
fun ExamContent(
    state: ExamUiState,
    abilities: ExamAbilities,
    watching: Boolean,
    onBack: () -> Unit,
    actions: ExamActions,
    statsTab: (@Composable () -> Unit)? = null,
    keysTab: (@Composable () -> Unit)? = null,
) {
    val exam = state.exam
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(
            title = stringResource(if (exam?.isManual == true) R.string.exam_title_manual else R.string.exam_title_ai),
            subtitle = exam?.let { subtitleOf(it) },
            onBack = onBack,
            actions = {
                if (exam != null && abilities.canReport && !exam.isManual) {
                    IconButton(onClick = actions.export, enabled = !state.exporting) {
                        Icon(
                            painterResource(R.drawable.ic_file_excel),
                            stringResource(R.string.export_excel),
                            Modifier.size(Dimens.barIcon),
                            tint = if (state.exporting) MissNgocTheme.colors.iconMuted else MissNgocTheme.colors.primary,
                        )
                    }
                }
                // As the web: "Mở bảng điểm" sits in Cài đặt, which needs EXAM.AD (or ATT.USER on a manual exam)
                if (exam != null && canEditExam(exam, abilities.examAdmin, abilities.attendance)) {
                    OverflowMenu(
                        stringResource(R.string.exam_settings),
                        listOfNotNull(
                            MenuAction(stringResource(R.string.edit_exam_info), R.drawable.ic_edit, onClick = actions.editExam),
                            if (abilities.canReport) MenuAction(stringResource(R.string.open_report), R.drawable.ic_book, onClick = actions.openReport) else null,
                            MenuAction(
                                stringResource(if (exam.isOpen) R.string.archive_exam else R.string.reopen_exam),
                                if (exam.isOpen) R.drawable.ic_inbox else R.drawable.ic_undo,
                                onClick = actions.toggleArchive,
                            ),
                        ),
                    )
                }
            },
        )
        if (state.exporting) {
            val label = stringResource(R.string.exporting_excel)
            androidx.compose.material3.LinearProgressIndicator(
                Modifier.fillMaxWidth().semantics { contentDescription = label },
                color = MissNgocTheme.colors.primary,
            )
        }
        if (exam == null) {
            Column(Modifier.padding(Dimens.screenPadding)) {
                val error = state.error
                if (error != null) {
                    Banner(stringResource(R.string.load_failed_exam, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.refresh)
                } else {
                    LoadingCards(stringResource(R.string.loading_papers))
                }
            }
            return@Column
        }
        val tabs = if (exam.isManual) {
            listOf(ExamTab.Papers, ExamTab.Info)
        } else {
            // Đáp án only for those the server shows keys to; Thống kê câu sai only with VIEW_REPORT
            listOfNotNull(ExamTab.Papers, if (keysTab != null) ExamTab.Keys else null, if (statsTab != null) ExamTab.Stats else null)
        }
        val titles = tabs.map { t ->
            when (t) {
                ExamTab.Papers -> if (exam.isManual) stringResource(R.string.tab_scores) else stringResource(R.string.tab_papers, "${exam.count(SubmissionStatus.GRADED)}/${exam.total}")
                ExamTab.Info -> stringResource(R.string.tab_info)
                ExamTab.Keys -> stringResource(R.string.tab_keys)
                ExamTab.Stats -> stringResource(R.string.tab_question_stats)
            }
        }
        val shown = tab.coerceAtMost(titles.lastIndex)
        MissNgocTabs(titles, shown, { tab = it })
        when (tabs[shown]) {
            ExamTab.Papers -> Papers(state, exam, abilities, watching, actions)
            ExamTab.Info -> Info(exam)
            ExamTab.Keys -> keysTab?.invoke()
            ExamTab.Stats -> statsTab?.invoke()
        }
    }
}

private enum class ExamTab { Papers, Info, Keys, Stats }

@Composable
private fun subtitleOf(exam: ExamDto): String {
    val weight = exam.category?.let { stringResource(R.string.exam_weight_category_line, formatScore(exam.effectiveWeight), it.name) }
        ?: stringResource(R.string.exam_weight_line, formatScore(exam.effectiveWeight))
    return listOfNotNull(
        exam.title,
        stringResource(R.string.exam_date_line, formatDate(exam.examDate)),
        stringResource(R.string.exam_max_line, formatScore(exam.maxScore)),
        weight,
        exam.session?.let { stringResource(R.string.exam_session_line, formatDate(it.date)) },
    ).joinToString(" · ")
}

@Composable
private fun Papers(state: ExamUiState, exam: ExamDto, abilities: ExamAbilities, watching: Boolean, actions: ExamActions) {
    val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    RefreshBox(state.refreshing, actions.refresh, Modifier.fillMaxSize()) {
        if (isCompactWidth) {
            LazyColumn(
                sides.fillMaxSize(),
                contentPadding = PaddingValues(Dimens.screenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.space8),
            ) {
                item(key = "head") {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space12)) { Overview(state, exam, abilities, watching, actions, scrollTiles = true) }
                }
                rows(state, exam, abilities, actions)
            }
        } else {
            Row(sides.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.space16)) {
                Column(
                    Modifier.widthIn(max = 380.dp).weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())
                        .padding(start = Dimens.screenPadding, top = Dimens.screenPadding, bottom = Dimens.screenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space12),
                ) { Overview(state, exam, abilities, watching, actions, scrollTiles = false) }
                LazyColumn(
                    Modifier.weight(1.4f).fillMaxHeight(),
                    contentPadding = PaddingValues(top = Dimens.screenPadding, bottom = Dimens.screenPadding, end = Dimens.screenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space8),
                ) { rows(state, exam, abilities, actions) }
            }
        }
    }
}

@Composable
private fun ColumnScope.Overview(
    state: ExamUiState,
    exam: ExamDto,
    abilities: ExamAbilities,
    watching: Boolean,
    actions: ExamActions,
    scrollTiles: Boolean,
) {
    val canAct = abilities.canGrade && exam.isOpen
    state.error?.let { Banner(stringResource(R.string.refresh_failed_exam), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = actions.refresh) }
    if (!exam.isOpen) Banner(stringResource(R.string.exam_archived_note), BannerTone.Info)
    if (!exam.isManual) GradingBlock(state, exam, canAct, watching, actions)
    StatTileRow(scroll = scrollTiles) {
        statTiles(exam, state.rows.orEmpty()).forEach { tile ->
            StatTile(
                label = tileLabel(tile.kind),
                value = tile.value,
                tone = when (tile.tone) {
                    TileTone.Plain -> StatTone.Plain
                    TileTone.Good -> StatTone.Good
                    TileTone.Warn -> StatTone.Warn
                },
            )
        }
    }
    if (exam.isManual) {
        val classId = exam.classRef?.id
        val open = actions.openGradebook
        if (open != null && classId != null) {
            PrimaryButton(stringResource(R.string.open_gradebook_manual), { open(classId) }, Modifier.fillMaxWidth(), icon = R.drawable.ic_book)
        }
        Text(stringResource(R.string.manual_scores_hint), style = MaterialTheme.typography.bodySmall, color = MissNgocTheme.colors.muted)
    } else if (canAct) {
        SecondaryButton(stringResource(R.string.upload_batch), actions.uploadBatch, Modifier.fillMaxWidth(), icon = R.drawable.ic_cloud_upload)
    }
    val toReview = state.rows.orEmpty().count { it.status == SubmissionStatus.NEEDS_REVIEW }
    if (!exam.isManual && abilities.canGrade && toReview > 0) {
        SecondaryButton(stringResource(R.string.review_action, toReview), actions.review, Modifier.fillMaxWidth(), icon = R.drawable.ic_edit)
    }
}

/** The ink block: "Đã chấm x/y bài" or the run's progress, and the grading buttons (web: GeneratePanel.tsx). */
@Composable
private fun GradingBlock(state: ExamUiState, exam: ExamDto, canAct: Boolean, watching: Boolean, actions: ExamActions) {
    val colors = MissNgocTheme.colors
    val run = state.run
    InkBlock(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
            if (state.running && run != null) {
                Text(stringResource(R.string.grading_running, run.done, run.total), style = MaterialTheme.typography.titleMedium, color = colors.inkText)
                BubbleMeter(run.done, run.total, Modifier.fillMaxWidth(), onInk = true)
                if (watching) Text(stringResource(R.string.grading_notify_hint), style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
            } else {
                val graded = gradedCount(exam)
                Text(stringResource(R.string.graded_papers, graded, exam.total), style = MaterialTheme.typography.titleMedium, color = colors.inkText)
                BubbleMeter(graded, exam.total, Modifier.fillMaxWidth(), onInk = true)
            }
            if (canAct) {
                val fresh = newCount(exam)
                AccentButton(
                    text = if (fresh > 0) stringResource(R.string.grade_n_new, fresh) else stringResource(R.string.grade_new),
                    onClick = actions.gradeNew,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = fresh > 0 && !state.running && state.starting == null,
                    loading = state.starting == Starting.New,
                    icon = R.drawable.ic_thunderbolt,
                )
                if (fresh == 0 && !state.running) {
                    Text(stringResource(R.string.nothing_new), style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
                }
                if (gradedCount(exam) > 0) {
                    SecondaryButton(
                        text = stringResource(R.string.regrade_all),
                        onClick = actions.regrade,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.running && state.starting == null,
                        loading = state.starting == Starting.Regrade,
                        icon = R.drawable.ic_redo,
                    )
                }
            }
        }
    }
    if (run != null && run.finished) {
        val (graded, review, failed) = runSummaryParts(run)
        val text = stringResource(R.string.run_summary, run.total, graded) +
            (if (review > 0) stringResource(R.string.run_summary_review, review) else "") +
            (if (failed > 0) stringResource(R.string.run_summary_failed, failed) else "")
        Banner(text, if (failed > 0) BannerTone.Warning else BannerTone.Success)
    }
}

@Composable
private fun tileLabel(kind: TileKind): String = stringResource(
    when (kind) {
        TileKind.WithImage -> R.string.tile_with_image
        TileKind.Waiting -> R.string.tile_waiting
        TileKind.Running -> R.string.tile_running
        TileKind.NeedsReview -> R.string.status_needs_review
        TileKind.Graded -> R.string.status_graded
        TileKind.Failed -> R.string.status_failed
        TileKind.Absent -> R.string.status_absent
        TileKind.Average -> R.string.tile_average
        TileKind.Range -> R.string.tile_range
        TileKind.NoScore -> R.string.tile_no_score
    }
)

private fun LazyListScope.rows(state: ExamUiState, exam: ExamDto, abilities: ExamAbilities, actions: ExamActions) {
    val rows = state.rows
    item(key = "filters") { Filters(state, actions) }
    when {
        rows == null -> item(key = "loading") { LoadingCards(stringResource(R.string.loading_papers), itemHeight = 64.dp, count = 5) }
        state.shown.isEmpty() -> item(key = "none") {
            EmptyState(stringResource(R.string.no_matching_papers), actionLabel = stringResource(R.string.clear_filters), onAction = actions.clearFilters)
        }
        else -> items(state.shown, key = { it.studentId }) { row ->
            PaperRow(row, exam, abilities, state.working == row.studentId, actions)
        }
    }
}

@Composable
private fun Filters(state: ExamUiState, actions: ExamActions) {
    val rows = state.rows.orEmpty()
    val statusChoices = statusOptions(rows).map { (status, count) ->
        if (status == ALL_STATUSES) Choice(status, stringResource(R.string.all_with_count, count))
        else Choice(status, stringResource(R.string.status_with_count, stringResource(statusLook(status).label), count))
    }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8), modifier = Modifier.padding(top = Dimens.space4)) {
        SearchField(state.search, actions.search, stringResource(R.string.paper_search))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            FilterMenu(stringResource(R.string.filter_paper_status), statusChoices, state.status, actions.status, isDefault = state.status == ALL_STATUSES)
            FilterMenu(
                stringResource(R.string.sort_papers),
                listOf(
                    Choice(PaperSort.Name, stringResource(R.string.sort_name)),
                    Choice(PaperSort.ScoreDesc, stringResource(R.string.sort_score_desc)),
                    Choice(PaperSort.ScoreAsc, stringResource(R.string.sort_score_asc)),
                ),
                state.sort,
                actions.sort,
                isDefault = state.sort == PaperSort.Name,
            )
        }
    }
}

@Composable
private fun PaperRow(row: SubmissionRowDto, exam: ExamDto, abilities: ExamAbilities, working: Boolean, actions: ExamActions) {
    val colors = MissNgocTheme.colors
    val canAct = abilities.canGrade && exam.isOpen && !exam.isManual
    val canOpen = !exam.isManual && abilities.canView && hasResult(row)
    StudentRow(
        name = row.fullName,
        code = row.studentCode,
        pages = row.imageCount,
        done = row.imageCount > 0,
        onClick = if (canOpen) ({ actions.openPaper(row) }) else null,
        error = if (row.status == SubmissionStatus.FAILED) row.lastError else null,
        extra = {
            val notes = buildList {
                if (row.correctCount != null && !exam.isManual) add(stringResource(R.string.correct_of, row.correctCount, exam.questionCount))
                when {
                    row.uncertainCount > 0 -> Unit
                    row.reviewedBy != null -> add(stringResource(R.string.reviewed_by, row.reviewedBy))
                }
                when (row.status) {
                    SubmissionStatus.GRADED -> add(stringResource(R.string.entered_gradebook))
                    SubmissionStatus.NEEDS_REVIEW -> add(stringResource(R.string.waiting_review))
                }
            }
            if (!row.inClass || row.nameMismatch || row.uncertainCount > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space6), modifier = Modifier.padding(top = 2.dp)) {
                    if (!row.inClass) StatusTag(stringResource(R.string.left_class), TagTone.Neutral)
                    if (row.nameMismatch) StatusTag(stringResource(R.string.name_mismatch), TagTone.Orange)
                    if (row.uncertainCount > 0) StatusTag(stringResource(R.string.uncertain_count, row.uncertainCount), TagTone.Gold)
                }
            }
            if (notes.isNotEmpty()) Text(notes.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        },
        menu = if (canAct || canOpen) {
            { RowMenu(row, canAct, canOpen, abilities.canGrade, working, actions) }
        } else null,
    ) {
        row.score?.let { score ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space6)) {
                ScoreBadge(score, exam.maxScore)
                Text(ratingLabel(rating(score, exam.maxScore)), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
        }
        SubmissionStatusTag(row.status)
    }
}

/**
 * Chụp bài, Xem bài đã chấm, Sửa kết quả chấm, Đánh vắng / Bỏ đánh vắng, Xoá ảnh bài làm, with the web's conditions
 * and order (SubmissionsTab.tsx). [canAct]: GRD.USER on an open AI exam; [canOpen]: the paper has a result.
 */
@Composable
private fun RowMenu(row: SubmissionRowDto, canAct: Boolean, canOpen: Boolean, canGrade: Boolean, working: Boolean, actions: ExamActions) {
    var open by remember { mutableStateOf(false) }
    val colors = MissNgocTheme.colors
    Box {
        IconButton(onClick = { open = true }, enabled = !working) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.row_actions, row.fullName), Modifier.size(Dimens.barIcon), tint = colors.iconMuted)
        }
        DropdownMenu(open, { open = false }, containerColor = colors.surface, shape = MissNgocTheme.shapes.panel) {
            if (canAct) MenuItem(stringResource(R.string.capture_shoot), R.drawable.ic_camera) { open = false; actions.capture(row) }
            if (canOpen) MenuItem(stringResource(R.string.view_graded), R.drawable.ic_eye) { open = false; actions.openPaper(row) }
            if (canOpen && canGrade) MenuItem(stringResource(R.string.edit_result), R.drawable.ic_edit) { open = false; actions.openPaper(row) }
            if (!canAct) return@DropdownMenu
            if (row.status != SubmissionStatus.ABSENT) {
                MenuItem(stringResource(R.string.mark_absent_action), R.drawable.ic_user_delete, enabled = row.imageCount == 0) { open = false; actions.markAbsent(row) }
            } else {
                MenuItem(stringResource(R.string.unmark_absent), R.drawable.ic_user_add) { open = false; actions.unmarkAbsent(row) }
            }
            if (row.imageCount > 0 && row.submissionId != null) {
                MenuItem(stringResource(R.string.clear_images), R.drawable.ic_delete, danger = true) { open = false; actions.clearImages(row) }
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, icon: Int, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) {
    val colors = MissNgocTheme.colors
    val tint = when {
        !enabled -> colors.iconMuted
        danger -> colors.danger
        else -> colors.text
    }
    DropdownMenuItem(
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, color = tint) },
        onClick = onClick,
        enabled = enabled,
        leadingIcon = { Icon(painterResource(icon), null, Modifier.size(Dimens.buttonIcon), tint = tint) },
        modifier = Modifier.padding(end = Dimens.space8),
    )
}

/** Thông tin of a manual exam: Cách chấm, Thang điểm. */
@Composable
private fun Info(exam: ExamDto) {
    val colors = MissNgocTheme.colors
    Column(Modifier.fillMaxWidth().padding(Dimens.screenPadding), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
        listOf(
            stringResource(R.string.grading_mode) to stringResource(if (exam.isManual) R.string.grading_mode_manual else R.string.grading_mode_ai),
            stringResource(R.string.score_scale) to formatScore(exam.maxScore),
        ).forEach { (label, value) ->
            Column {
                Text(label, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.text)
            }
        }
    }
}
