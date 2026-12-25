package com.missngoc.mobile.feature.review

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTabs
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.SelectField
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.SubmissionStatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.components.ZoomablePhoto
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.SubmissionDetailDto
import com.missngoc.mobile.feature.capture.imageUrl
import com.missngoc.mobile.util.formatScore

/** What the screen's controls do; one object so the content can be shown in tests without a ViewModel. */
data class ReviewActions(
    val back: () -> Unit = {},
    val refresh: () -> Unit = {},
    val onlyUncertain: (Boolean) -> Unit = {},
    val openCell: (Int) -> Unit = {},
    val closeSheet: () -> Unit = {},
    val draft: (String) -> Unit = {},
    val choose: (Int, String?) -> Unit = { _, _ -> },
    val saveText: (Int) -> Unit = {},
    val versionCode: (String) -> Unit = {},
    val confirm: () -> Unit = {},
    val skip: () -> Unit = {},
)

@Composable
fun SubmissionReviewScreen(viewModel: SubmissionReviewViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ReviewEvent.Message -> messenger?.show(event.text.resolve(context), long = event.warning)
                ReviewEvent.Finished -> onBack()
            }
        }
    }
    SubmissionReviewContent(
        state,
        ReviewActions(
            back = onBack,
            refresh = viewModel::refresh,
            onlyUncertain = viewModel::setOnlyUncertain,
            openCell = viewModel::openCell,
            closeSheet = viewModel::closeSheet,
            draft = viewModel::setDraft,
            choose = viewModel::choose,
            saveText = viewModel::saveText,
            versionCode = viewModel::setVersionCode,
            confirm = viewModel::confirm,
            skip = viewModel::skip,
        ),
    )
}

/**
 * Duyệt bài (UI-SCREENS.md section 18). Compact: the photo pinned on top, about 40 % of the height, with a handle
 * to change the split; the cells scroll below. Wider windows (phone landscape, tablets): photo and cells side by
 * side. "Bỏ qua" and "Duyệt xong" stay at the bottom.
 */
@Composable
fun SubmissionReviewContent(state: ReviewUiState, actions: ReviewActions) {
    val detail = state.detail
    Column(Modifier.fillMaxSize().background(MissNgocTheme.colors.bg)) {
        MissNgocTopBar(
            title = detail?.student?.fullName ?: stringResource(R.string.title_review_queue),
            subtitle = detail?.exam?.title,
            onBack = actions.back,
        )
        if (detail == null) {
            Column(Modifier.padding(Dimens.screenPadding)) {
                val error = state.error
                if (error != null) {
                    Banner(stringResource(R.string.load_failed_paper, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.refresh)
                } else {
                    LoadingCards(stringResource(R.string.loading_paper))
                }
            }
            return@Column
        }
        if (state.saving) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MissNgocTheme.colors.primary)
        val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        Box(Modifier.weight(1f).fillMaxWidth().then(sides)) {
            if (isCompactWidth) StackedPanes(state, detail, actions) else SidePanes(state, detail, actions)
        }
        if (state.canEdit) BottomActions(state, detail, actions)
    }
    val open = state.openAnswer
    if (open != null && state.canEdit) {
        AnswerSheet(
            answer = open,
            options = detail?.exam?.options?.map { it.toString() }.orEmpty(),
            draft = state.draft,
            onDraft = actions.draft,
            onChoose = { actions.choose(open.q, it) },
            onSaveText = { actions.saveText(open.q) },
            onDismiss = actions.closeSheet,
        )
    }
}

@Composable
private fun StackedPanes(state: ReviewUiState, detail: SubmissionDetailDto, actions: ReviewActions) {
    var split by rememberSaveable { mutableFloatStateOf(DEFAULT_SPLIT) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val total = maxHeight
        val density = LocalDensity.current
        Column(Modifier.fillMaxSize()) {
            Photos(detail, Modifier.fillMaxWidth().height(total * split).padding(horizontal = Dimens.space8, vertical = Dimens.space4))
            SplitHandle(
                onDrag = { dy -> split = (split + with(density) { dy.toDp() } / total).coerceIn(MIN_SPLIT, MAX_SPLIT) },
                onStep = { step -> split = (split + step).coerceIn(MIN_SPLIT, MAX_SPLIT) },
            )
            Answers(state, detail, actions, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SidePanes(state: ReviewUiState, detail: SubmissionDetailDto, actions: ReviewActions) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.space12)) {
        Photos(detail, Modifier.weight(1f).fillMaxHeight().padding(start = Dimens.space8, top = Dimens.space8, bottom = Dimens.space8))
        Answers(state, detail, actions, Modifier.weight(1.15f).fillMaxHeight())
    }
}

/** Page tabs (Trang 1 | 2) over the zoomable photo. */
@Composable
private fun Photos(detail: SubmissionDetailDto, modifier: Modifier) {
    var page by rememberSaveable(detail.id) { mutableIntStateOf(0) }
    val images = detail.images.sortedBy { it.pageNo }
    Column(modifier) {
        if (images.size > 1) {
            MissNgocTabs(images.map { stringResource(R.string.page_n, it.pageNo) }, page.coerceAtMost(images.lastIndex), { page = it })
        }
        val image = images.getOrNull(page.coerceAtMost(images.lastIndex))
        if (image == null) {
            Box(Modifier.fillMaxSize().background(MissNgocTheme.colors.imageBg, MissNgocTheme.shapes.small), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.no_photo), style = MaterialTheme.typography.bodyMedium, color = MissNgocTheme.colors.muted)
            }
        } else {
            ZoomablePhoto(imageUrl(image.id), key = image.id, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Drag to change the split; TalkBack gets "Ảnh to hơn" and "Ảnh nhỏ hơn" instead of dragging. */
@Composable
private fun SplitHandle(onDrag: (Float) -> Unit, onStep: (Float) -> Unit) {
    val colors = MissNgocTheme.colors
    val bigger = stringResource(R.string.split_bigger)
    val smaller = stringResource(R.string.split_smaller)
    val label = stringResource(R.string.split_handle)
    Box(
        Modifier
            .fillMaxWidth()
            .height(Dimens.space24)
            .draggable(rememberDraggableState(onDrag), Orientation.Vertical)
            .semantics {
                contentDescription = label
                customActions = listOf(
                    CustomAccessibilityAction(bigger) { onStep(SPLIT_STEP); true },
                    CustomAccessibilityAction(smaller) { onStep(-SPLIT_STEP); true },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width = 40.dp, height = 4.dp).background(colors.iconMuted, MissNgocTheme.shapes.pill))
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Answers(state: ReviewUiState, detail: SubmissionDetailDto, actions: ReviewActions, modifier: Modifier) {
    val colors = MissNgocTheme.colors
    val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope) -> GridItemSpan = { GridItemSpan(it.maxLineSpan) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(64.dp),
        modifier = modifier.testTag(ANSWER_GRID_TAG),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.space8),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "head", span = full) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8), modifier = Modifier.padding(bottom = Dimens.space4)) {
                Tags(detail)
                state.error?.let { Banner(stringResource(R.string.refresh_failed_paper), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = actions.refresh) }
                if (detail.nameMismatch) {
                    Banner(
                        stringResource(R.string.name_read_warning, detail.studentNameRead.orEmpty()) + "\n" + stringResource(R.string.name_read_hint),
                        BannerTone.Warning,
                    )
                }
                if (missingVersionCode(detail)) Banner(stringResource(R.string.version_unread_warning), BannerTone.Warning)
                Controls(state, detail, actions)
            }
        }
        items(state.shown, key = { it.q }, span = { a -> GridItemSpan(if (a.kind == TEXT_KIND) minOf(2, maxLineSpan) else 1) }) { answer ->
            AnswerCell(cellLook(answer), if (state.canEdit) ({ actions.openCell(answer.q) }) else null)
        }
        item(key = "hint", span = full) {
            Text(
                stringResource(if (state.canEdit) R.string.answers_hint else R.string.answers_hint_view),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                modifier = Modifier.padding(top = Dimens.space8, bottom = Dimens.space16),
            )
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Tags(detail: SubmissionDetailDto) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space6), verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        SubmissionStatusTag(detail.status)
        val result = detail.result
        val exam = detail.exam
        if (result != null && exam != null) {
            StatusTag(stringResource(R.string.paper_score, formatScore(result.score), result.correctCount, exam.questionCount), TagTone.Blue)
        }
        val uncertain = detail.uncertainCount()
        if (uncertain > 0) StatusTag(stringResource(R.string.paper_uncertain, uncertain), TagTone.Gold)
    }
}

/** "Mã đề" (several versions only) or "Kết quả từng câu", and the "Chỉ câu cần duyệt" switch. */
@Composable
private fun Controls(state: ReviewUiState, detail: SubmissionDetailDto, actions: ReviewActions) {
    val colors = MissNgocTheme.colors
    FlowRowControls {
        val codes = detail.exam?.versionCodes.orEmpty()
        if (hasVersionPicker(detail)) {
            val common = stringResource(R.string.version_common)
            // Visible label as on the web ("Mã đề:"); TalkBack reads it once, as the picker's name
            Text(stringResource(R.string.version_code_label), style = MaterialTheme.typography.bodyMedium, color = colors.text, modifier = Modifier.clearAndSetSemantics { })
            SelectField(
                label = stringResource(R.string.version_code),
                choices = codes.map { Choice(it, it.ifEmpty { common }) },
                selected = detail.versionCode,
                onSelect = actions.versionCode,
                placeholder = stringResource(R.string.version_choose),
                enabled = state.canEdit && !state.saving,
                modifier = Modifier.width(180.dp),
            )
        } else {
            Text(stringResource(R.string.answers_title), style = MaterialTheme.typography.titleSmall, color = colors.heading)
        }
        if (hasOnlyUncertainSwitch(detail)) {
            val label = stringResource(R.string.only_uncertain)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
                modifier = Modifier.heightIn(min = Dimens.minTouch).toggleable(state.onlyUncertain, role = Role.Switch, onValueChange = actions.onlyUncertain),
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.text)
                Switch(
                    checked = state.onlyUncertain,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.primary),
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FlowRowControls(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Dimens.space12, Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun BottomActions(state: ReviewUiState, detail: SubmissionDetailDto, actions: ReviewActions) {
    val colors = MissNgocTheme.colors
    Column(Modifier.fillMaxWidth().background(colors.surface).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))) {
        HorizontalDivider(color = colors.divider)
        Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.screenPadding, vertical = Dimens.space8), horizontalArrangement = Arrangement.spacedBy(Dimens.space12)) {
            SecondaryButton(stringResource(R.string.skip), actions.skip, Modifier.weight(1f), enabled = !state.saving, icon = R.drawable.ic_step_forward)
            PrimaryButton(
                stringResource(R.string.confirm_review),
                actions.confirm,
                Modifier.weight(1f),
                enabled = canConfirm(detail) && !state.saving,
                loading = state.saving,
                icon = R.drawable.ic_check,
            )
        }
    }
}

private const val DEFAULT_SPLIT = 0.4f
private const val MIN_SPLIT = 0.2f
private const val MAX_SPLIT = 0.75f
private const val SPLIT_STEP = 0.1f

/** The answer grid, for tests that scroll to a cell. */
const val ANSWER_GRID_TAG = "answers"
