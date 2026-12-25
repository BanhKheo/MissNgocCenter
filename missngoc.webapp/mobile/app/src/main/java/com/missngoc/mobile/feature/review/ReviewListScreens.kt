package com.missngoc.mobile.feature.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AdaptiveList
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.SubmissionRowDto

/** Runs [reload] when the screen starts and each time it returns to the front, as the web refetches on focus. */
@Composable
fun ReloadOnStart(key: Any, reload: suspend () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(key, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { reload() } }
}

/** States above a list: first load, error without data, warning with old data kept. */
@Composable
private fun <T> LoadStatus(list: LoadedList<T>, loading: Int, loadFailed: Int, refreshFailed: Int, onRetry: () -> Unit) {
    val error = list.error
    when {
        error != null && list.items == null ->
            Banner(stringResource(loadFailed, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = onRetry)
        error != null -> Banner(stringResource(refreshFailed), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = onRetry)
        list.items == null -> LoadingCards(stringResource(loading))
    }
}

// ───── Cần duyệt ─────

@Composable
fun ReviewInboxScreen(viewModel: ReviewInboxViewModel, onOpen: (ExamDto) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReloadOnStart(viewModel) { viewModel.reload() }
    ReviewInboxContent(state, viewModel::refresh, onOpen)
}

/** The web's bell as a screen (UI-SCREENS.md section 1, Cần duyệt): exam, class, "N bài". */
@Composable
fun ReviewInboxContent(state: LoadedList<ExamDto>, onRefresh: () -> Unit, onOpen: (ExamDto) -> Unit) {
    val items = state.items.orEmpty()
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_review_inbox))
        RefreshBox(state.refreshing, onRefresh, Modifier.fillMaxSize()) {
            AdaptiveList(
                items = items,
                key = { it.id },
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        LoadStatus(state, R.string.loading_review_inbox, R.string.load_failed_review_inbox, R.string.refresh_failed_review_inbox, onRefresh)
                        if (state.items != null && items.isEmpty()) EmptyState(stringResource(R.string.review_inbox_empty))
                    }
                },
            ) { exam ->
                ListCard(title = exam.title, onClick = { onOpen(exam) }, meta = exam.classRef?.name) {
                    StatusTag(stringResource(R.string.review_inbox_count, exam.needsReview), TagTone.Gold)
                }
            }
        }
    }
}

// ───── Bài cần duyệt ─────

@Composable
fun ReviewQueueScreen(
    viewModel: ReviewQueueViewModel,
    onBack: () -> Unit,
    onOpen: (submissionId: String) -> Unit,
    onOpenReport: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReloadOnStart(viewModel) { viewModel.reload() }
    ReviewQueueContent(state, onBack, viewModel::refresh, onOpen, onOpenReport)
}

/**
 * Bài cần duyệt (web: ReviewQueuePage.tsx): "Bắt đầu duyệt (N bài)", then one card per paper with its warnings.
 * When none is left: "Không còn bài nào cần duyệt" with "Mở bảng điểm" ([onOpenReport], only with VIEW_REPORT: the web
 * shows it to everyone, but Bảng điểm refuses the others).
 */
@Composable
fun ReviewQueueContent(
    state: ReviewQueueUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    onOpenReport: (() -> Unit)? = null,
) {
    val queue = state.queue
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_review_queue), subtitle = state.examTitle, onBack = onBack)
        RefreshBox(state.list.refreshing, onRefresh, Modifier.fillMaxSize()) {
            AdaptiveList(
                items = queue.orEmpty(),
                key = { it.studentId },
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        LoadStatus(state.list, R.string.loading_queue, R.string.load_failed_queue, R.string.refresh_failed_queue, onRefresh)
                        when {
                            queue == null -> Unit
                            queue.isEmpty() -> EmptyState(
                                stringResource(R.string.queue_done),
                                actionLabel = onOpenReport?.let { stringResource(R.string.open_report) },
                                onAction = onOpenReport,
                            )
                            else -> PrimaryButton(
                                stringResource(R.string.start_review, queue.size),
                                { queue.first().submissionId?.let(onOpen) },
                                Modifier.fillMaxWidth(),
                            )
                        }
                    }
                },
            ) { row -> QueueCard(row) { row.submissionId?.let(onOpen) } }
        }
    }
}

@Composable
private fun QueueCard(row: SubmissionRowDto, onClick: () -> Unit) {
    ListCard(title = row.fullName, onClick = onClick) {
        queueTags(row).forEach { tag ->
            when (tag) {
                QueueTag.Uncertain -> StatusTag(stringResource(R.string.queue_uncertain, row.uncertainCount), TagTone.Gold)
                QueueTag.NameMismatch -> StatusTag(stringResource(R.string.name_mismatch), TagTone.Orange)
                QueueTag.NoVersionCode -> StatusTag(stringResource(R.string.queue_no_version), TagTone.Neutral)
            }
        }
    }
}
