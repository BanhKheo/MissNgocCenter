package com.missngoc.mobile.feature.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.BubbleMeter
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.MissNgocTextButton
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.SearchField
import com.missngoc.mobile.core.designsystem.components.SelectField
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.StudentRow
import com.missngoc.mobile.core.designsystem.components.SubmissionStatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.util.formatDate

/** Chụp bài (UI-SCREENS.md section 7). Tap a student to photograph their paper. */
@Composable
fun CaptureScreen(
    onOpenStudent: (examId: String, studentId: String) -> Unit,
    onOpenExam: ((examId: String) -> Unit)?,
    viewModel: CaptureViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel) {
        viewModel.openStudent.collect { (examId, studentId) -> onOpenStudent(examId, studentId) }
    }
    LaunchedEffect(state.examId) {
        if (state.examId != null) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.keepFresh() }
    }
    CaptureContent(
        state = state,
        onSelectClass = viewModel::selectClass,
        onSelectExam = viewModel::selectExam,
        onSearch = viewModel::search,
        onRefresh = viewModel::refresh,
        onRetryAll = viewModel::retryAll,
        onDiscard = viewModel::askDiscard,
        onOpenStudent = { row -> state.examId?.let { onOpenStudent(it, row.studentId) } },
        onOpenExam = onOpenExam?.let { open -> { state.examId?.let(open) } },
    )
    state.confirmDiscard?.let { upload ->
        ConfirmDialog(
            title = stringResource(R.string.discard_photo_title),
            text = stringResource(R.string.discard_photo_text, upload.studentName.orEmpty()),
            confirmLabel = stringResource(R.string.discard_photo),
            onConfirm = viewModel::confirmDiscard,
            onDismiss = viewModel::dismissDiscard,
            destructive = true,
        )
    }
}

@Composable
fun CaptureContent(
    state: CaptureUiState,
    onSelectClass: (String) -> Unit,
    onSelectExam: (String) -> Unit,
    onSearch: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetryAll: () -> Unit,
    onDiscard: (com.missngoc.mobile.data.local.entity.PendingUpload) -> Unit,
    onOpenStudent: (SubmissionRowDto) -> Unit,
    onOpenExam: (() -> Unit)?,
) {
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_capture))
        RefreshBox(state.refreshing, onRefresh, Modifier.fillMaxSize()) {
            if (isCompactWidth) {
                LazyColumn(
                    Modifier.fillMaxSize().windowInsetsPadding(sides),
                    contentPadding = PaddingValues(Dimens.screenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space8),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item(key = "head") {
                        Column(Modifier.widthIn(max = Dimens.maxTextWidth), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                            Header(state, onSelectClass, onSelectExam, onRetryAll, onDiscard, onOpenExam)
                        }
                    }
                    students(state, onSearch, onOpenStudent)
                }
            } else {
                Row(Modifier.fillMaxSize().windowInsetsPadding(sides), horizontalArrangement = Arrangement.spacedBy(Dimens.space16)) {
                    Column(
                        Modifier.width(340.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = Dimens.screenPadding, top = Dimens.screenPadding, bottom = Dimens.screenPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
                    ) {
                        Header(state, onSelectClass, onSelectExam, onRetryAll, onDiscard, onOpenExam)
                    }
                    LazyColumn(
                        Modifier.weight(1f).fillMaxHeight(),
                        contentPadding = PaddingValues(top = Dimens.screenPadding, bottom = Dimens.screenPadding, end = Dimens.screenPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
                    ) {
                        students(state, onSearch, onOpenStudent)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Header(
    state: CaptureUiState,
    onSelectClass: (String) -> Unit,
    onSelectExam: (String) -> Unit,
    onRetryAll: () -> Unit,
    onDiscard: (com.missngoc.mobile.data.local.entity.PendingUpload) -> Unit,
    onOpenExam: (() -> Unit)?,
) {
    val colors = MissNgocTheme.colors
    if (state.queue.any) QueueBanner(state, onRetryAll, onDiscard)
    state.classesError?.let { error ->
        if (state.classes.isEmpty()) Banner(stringResource(R.string.load_failed_classes, error), BannerTone.Error)
        else Banner(stringResource(R.string.refresh_failed_classes), BannerTone.Warning)
    }
    if (state.classesLoaded && state.classes.isEmpty()) {
        if (state.classesError == null) EmptyState(stringResource(R.string.capture_no_classes))
        return
    }
    SelectField(
        label = stringResource(R.string.choose_class),
        choices = state.classes.map { Choice(it.id, it.name) },
        selected = state.classId,
        onSelect = onSelectClass,
    )
    SelectField(
        label = stringResource(R.string.choose_exam),
        choices = state.exams.map { Choice(it.id, stringResource(R.string.exam_option, it.title, formatDate(it.examDate))) },
        selected = state.examId,
        onSelect = onSelectExam,
        enabled = state.exams.isNotEmpty(),
        placeholder = if (state.examsLoaded && state.exams.isEmpty()) stringResource(R.string.capture_no_exams) else stringResource(R.string.choose_exam),
    )
    if (state.examId == null || state.rows == null) return
    val progress = state.progress
    Row(Modifier.fillMaxWidth().padding(top = Dimens.space8), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.capture_progress, progress.done, progress.present),
            style = MaterialTheme.typography.titleSmall,
            color = colors.heading,
            modifier = Modifier.weight(1f),
        )
        if (onOpenExam != null) MissNgocTextButton(stringResource(R.string.open_grading), onOpenExam)
    }
    BubbleMeter(progress.done, progress.present, Modifier.fillMaxWidth())
    if (progress.complete) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = Dimens.space12),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.space8),
        ) {
            Text(
                stringResource(R.string.all_captured_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.success,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.all_captured_text), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
            if (onOpenExam != null) PrimaryButton(stringResource(R.string.open_grading), onOpenExam)
        }
    }
}

@Composable
private fun QueueBanner(
    state: CaptureUiState,
    onRetryAll: () -> Unit,
    onDiscard: (com.missngoc.mobile.data.local.entity.PendingUpload) -> Unit,
) {
    val queue = state.queue
    val title = listOfNotNull(
        if (queue.waiting > 0) stringResource(R.string.queue_waiting, queue.waiting) else null,
        if (queue.refused.isNotEmpty()) stringResource(R.string.queue_refused, queue.refused.size) else null,
        stringResource(R.string.queue_kept),
    ).joinToString(" ")
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        Banner(
            text = title,
            tone = if (queue.refused.isNotEmpty()) BannerTone.Error else BannerTone.Warning,
            actionLabel = stringResource(R.string.retry_now),
            onAction = if (state.sending) null else onRetryAll,
        )
        queue.refused.forEach { upload ->
            Row(Modifier.fillMaxWidth().padding(start = Dimens.space16), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.queue_item_refused, upload.studentName.orEmpty(), upload.error.orEmpty()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MissNgocTheme.colors.danger,
                    modifier = Modifier.weight(1f),
                )
                MissNgocTextButton(stringResource(R.string.discard_photo), { onDiscard(upload) })
            }
        }
    }
}

private fun LazyListScope.students(state: CaptureUiState, onSearch: (String) -> Unit, onOpenStudent: (SubmissionRowDto) -> Unit) {
    if (state.examId == null) return
    val rows = state.rows
    item(key = "search") {
        Column(Modifier.widthIn(max = Dimens.maxTextWidth), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            if (state.rowsError != null) {
                if (rows == null) Banner(stringResource(R.string.load_failed_students, state.rowsError), BannerTone.Error)
                else Banner(stringResource(R.string.refresh_failed_students), BannerTone.Warning)
            }
            if (!rows.isNullOrEmpty()) SearchField(state.search, onSearch, stringResource(R.string.search_by_name))
        }
    }
    when {
        rows == null -> if (state.rowsError == null) item(key = "loading") {
            LoadingCards(stringResource(R.string.loading_students), Modifier.widthIn(max = Dimens.maxTextWidth), itemHeight = 64.dp, count = 5)
        }
        rows.isEmpty() -> item(key = "empty") { EmptyState(stringResource(R.string.capture_no_students)) }
        state.shown.isEmpty() -> item(key = "none") {
            EmptyState(stringResource(R.string.no_matching_students), actionLabel = stringResource(R.string.clear_filters), onAction = { onSearch("") })
        }
        else -> items(state.shown, key = { it.studentId }) { row ->
            CaptureRow(row, state.hasImage(row), state.phone(row), Modifier.widthIn(max = Dimens.maxTextWidth)) { onOpenStudent(row) }
        }
    }
}

@Composable
private fun CaptureRow(row: SubmissionRowDto, done: Boolean, phone: PhoneState, modifier: Modifier, onClick: () -> Unit) {
    StudentRow(
        name = row.fullName,
        code = row.studentCode,
        pages = row.imageCount,
        done = done,
        modifier = modifier,
        onClick = onClick,
        error = if (row.status == SubmissionStatus.FAILED && phone == PhoneState.None) row.lastError else null,
    ) {
        when (phone) {
            PhoneState.Waiting -> StatusTag(stringResource(R.string.waiting_upload), TagTone.Orange)
            PhoneState.Refused -> StatusTag(stringResource(R.string.status_upload_failed), TagTone.Red)
            PhoneState.None -> SubmissionStatusTag(row.status)
        }
    }
}
