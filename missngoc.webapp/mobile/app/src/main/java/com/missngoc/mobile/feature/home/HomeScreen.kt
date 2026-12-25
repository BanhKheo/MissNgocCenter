package com.missngoc.mobile.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AccentButton
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.BubbleMeter
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.InkBlock
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.StatTile
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.feature.review.ReloadOnStart
import com.missngoc.mobile.feature.review.needsReview
import com.missngoc.mobile.util.formatDate

/** Where the screen's links go. */
data class HomeActions(
    val refresh: () -> Unit = {},
    val openExam: (ExamDto) -> Unit = {},
    val openClass: (ClassDto) -> Unit = {},
    val openClasses: () -> Unit = {},
    val openExams: () -> Unit = {},
)

@Composable
fun HomeScreen(viewModel: HomeViewModel, userName: String, actions: HomeActions) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReloadOnStart(viewModel) { viewModel.reload() }
    HomeContent(state, userName, actions.copy(refresh = viewModel::refresh))
}

/**
 * Tổng quan (UI-SCREENS.md section 6): the ink block with the next task, three tiles, then six recent open exams
 * and six classes. Wide windows put the tiles beside the ink block and the cards in a grid.
 */
@Composable
fun HomeContent(state: HomeUiState, userName: String, actions: HomeActions) {
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(
            stringResource(R.string.title_home),
            subtitle = if (!state.canExams) stringResource(R.string.hello_name, userName) else null,
        )
        RefreshBox(state.refreshing, actions.refresh, Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(320.dp),
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                contentPadding = PaddingValues(Dimens.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space12),
                verticalArrangement = Arrangement.spacedBy(Dimens.space8),
            ) {
                full("top") { Top(state, userName, actions) }
                if (state.canExams) examSection(state, actions)
                if (state.canClasses) classSection(state, actions)
            }
        }
    }
}

private fun LazyGridScope.full(key: String, content: @Composable () -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun Top(state: HomeUiState, userName: String, actions: HomeActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space12), modifier = Modifier.padding(bottom = Dimens.space8)) {
        // A part that never loaded is an error; a part that failed to refresh keeps its old data under a warning
        val missing = (state.classesFailed && state.classes == null) || (state.examsFailed && state.exams == null)
        if (state.anyFailed) {
            Banner(
                stringResource(if (missing) R.string.home_load_failed else R.string.home_refresh_failed),
                if (missing) BannerTone.Error else BannerTone.Warning,
                actionLabel = stringResource(R.string.retry),
                onAction = actions.refresh,
            )
        }
        if (isCompactWidth || !state.canExams) {
            if (state.canExams) Ink(state, userName, actions, Modifier.fillMaxWidth())
            Tiles(state, actions, vertical = false)
        } else {
            // No IntrinsicSize here: BubbleMeter uses BoxWithConstraints, which cannot be measured that way
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.space12)) {
                Ink(state, userName, actions, Modifier.weight(1f))
                Column(Modifier.width(220.dp)) { Tiles(state, actions, vertical = true) }
            }
        }
    }
}

@Composable
private fun Ink(state: HomeUiState, userName: String, actions: HomeActions, modifier: Modifier) {
    val colors = MissNgocTheme.colors
    val summary = state.summary
    InkBlock(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            Text(stringResource(R.string.hello_name, userName), style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted)
            when {
                summary != null -> {
                    val lead = when (val l = summary.lead) {
                        is Lead.Review -> stringResource(R.string.lead_review, l.count)
                        is Lead.Grade -> stringResource(R.string.lead_grade, l.count)
                        Lead.Nothing -> stringResource(R.string.lead_nothing)
                    }
                    Text(lead, style = MaterialTheme.typography.headlineSmall, color = colors.inkText, modifier = Modifier.semantics { heading() })
                    summary.alsoAwaiting?.let { Text(stringResource(R.string.lead_also_grade, it), style = MaterialTheme.typography.bodyLarge, color = colors.inkText) }
                    summary.nextExam?.let { exam ->
                        AccentButton(stringResource(R.string.open_exam, exam.title), { actions.openExam(exam) }, Modifier.padding(top = Dimens.space4))
                    }
                    if (summary.expected > 0) {
                        BubbleMeter(summary.graded, summary.expected, Modifier.fillMaxWidth().padding(top = Dimens.space4), count = 30, onInk = true)
                        Text(stringResource(R.string.home_meter, summary.graded, summary.expected), style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
                    }
                }
                state.examsFailed -> Text(stringResource(R.string.home_load_failed), style = MaterialTheme.typography.headlineSmall, color = colors.inkText)
                else -> Text(stringResource(R.string.loading_home), style = MaterialTheme.typography.bodyLarge, color = colors.inkMuted)
            }
        }
    }
}

/** "—" when a part failed to load and has nothing to show; "…" while loading. */
private fun tileValue(value: Int?, failed: Boolean): String = when {
    value != null -> value.toString()
    failed -> "—"
    else -> "…"
}

@Composable
private fun Tiles(state: HomeUiState, actions: HomeActions, vertical: Boolean) {
    val tiles = buildList<@Composable (Modifier) -> Unit> {
        if (state.canClasses) {
            add { m -> Tile(stringResource(R.string.tile_active_classes), tileValue(state.classTotal, state.classesFailed), m, actions.openClasses) }
            add { m -> Tile(stringResource(R.string.tile_students), tileValue(state.classes?.let(::studentTotal), state.classesFailed), m, null) }
        }
        if (state.canExams) add { m -> Tile(stringResource(R.string.tile_open_exams), tileValue(state.examTotal, state.examsFailed), m, actions.openExams) }
    }
    if (vertical) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) { tiles.forEach { it(Modifier.fillMaxWidth()) } }
    } else {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) { tiles.forEach { it(Modifier.weight(1f).fillMaxSize()) } }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier, onClick: (() -> Unit)?) {
    StatTile(label, value, if (onClick != null) modifier.clickable(role = Role.Button, onClick = onClick) else modifier)
}

private fun LazyGridScope.examSection(state: HomeUiState, actions: HomeActions) {
    full("exams-title") { SectionTitle(R.string.recent_exams) }
    val exams = state.exams
    when {
        exams == null && state.examsFailed -> full("exams-failed") { EmptyState(stringResource(R.string.home_load_failed)) }
        exams == null -> full("exams-loading") { LoadingCards(stringResource(R.string.loading_home), count = 2) }
        exams.isEmpty() -> full("exams-empty") { EmptyState(stringResource(R.string.no_open_exams)) }
        else -> items(recentExams(exams), key = { "exam-" + it.id }) { exam ->
            ListCard(
                title = exam.title,
                onClick = { actions.openExam(exam) },
                meta = listOfNotNull(exam.classRef?.name, formatDate(exam.examDate)).joinToString(" · "),
            ) {
                Text(stringResource(R.string.graded_text, gradedText(exam)), style = MaterialTheme.typography.bodySmall, color = MissNgocTheme.colors.muted)
                if (exam.needsReview > 0) StatusTag(stringResource(R.string.exam_needs_review, exam.needsReview), TagTone.Gold)
            }
        }
    }
}

private fun LazyGridScope.classSection(state: HomeUiState, actions: HomeActions) {
    full("classes-title") { SectionTitle(R.string.home_classes) }
    val classes = state.classes
    when {
        classes == null && state.classesFailed -> full("classes-failed") { EmptyState(stringResource(R.string.home_load_failed)) }
        classes == null -> full("classes-loading") { LoadingCards(stringResource(R.string.loading_home), count = 2) }
        classes.isEmpty() -> full("classes-empty") { EmptyState(stringResource(R.string.no_active_classes)) }
        else -> items(topClasses(classes), key = { "class-" + it.id }) { c ->
            ListCard(
                title = c.name,
                onClick = { actions.openClass(c) },
                meta = c.teacher?.let { stringResource(R.string.class_teacher, it.fullName) } ?: stringResource(R.string.class_no_teacher),
            ) {
                Text(stringResource(R.string.class_counts, c.studentCount, c.examCount), style = MaterialTheme.typography.bodySmall, color = MissNgocTheme.colors.muted)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        color = MissNgocTheme.colors.heading,
        modifier = Modifier.padding(top = Dimens.space12).semantics { heading() },
    )
}
