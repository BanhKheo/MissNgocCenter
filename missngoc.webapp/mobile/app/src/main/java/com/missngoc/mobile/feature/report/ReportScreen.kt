package com.missngoc.mobile.feature.report

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.FrozenTable
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MenuAction
import com.missngoc.mobile.core.designsystem.components.MissNgocTabs
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.OverflowMenu
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.StatTile
import com.missngoc.mobile.core.designsystem.components.StatTileRow
import com.missngoc.mobile.core.designsystem.components.StatTone
import com.missngoc.mobile.core.designsystem.components.TableCell
import com.missngoc.mobile.core.designsystem.components.TableCellMinWidth
import com.missngoc.mobile.core.designsystem.components.TableColumn
import com.missngoc.mobile.core.designsystem.components.TableHeader
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.serverColor
import com.missngoc.mobile.data.remote.CellStyleDto
import com.missngoc.mobile.data.remote.QuestionStatDto
import com.missngoc.mobile.data.remote.ReportDto
import com.missngoc.mobile.data.remote.ReportRowDto
import com.missngoc.mobile.feature.common.rememberFileSaver
import com.missngoc.mobile.feature.gradebook.cellText
import com.missngoc.mobile.feature.review.ReloadOnStart

/** Where Bảng điểm leads. */
data class ReportLinks(
    val back: () -> Unit = {},
    /** "Chấm bằng ảnh": back to the exam. */
    val openExam: () -> Unit = {},
    val openPaper: (submissionId: String) -> Unit = {},
)

@Composable
fun ReportScreen(viewModel: ReportViewModel, stats: StatsViewModel, links: ReportLinks) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    val save = rememberFileSaver()
    ReloadOnStart(viewModel) { viewModel.reload() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ReportEvent.Message -> messenger?.show(event.text.resolve(context))
                is ReportEvent.OpenPaper -> links.openPaper(event.submissionId)
                is ReportEvent.Exported -> save(event.file)
            }
        }
    }
    ReportContent(state, links, viewModel::refresh, viewModel::export, viewModel::openRow) { QuestionStatsTab(stats) }
}

@Composable
fun ReportContent(
    state: ReportUiState,
    links: ReportLinks,
    onRefresh: () -> Unit,
    onExport: () -> Unit,
    onOpenRow: (ReportRowDto) -> Unit,
    statsTab: @Composable () -> Unit,
) {
    val report = state.report
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(
            title = report?.title ?: stringResource(R.string.title_report),
            subtitle = report?.subtitle?.takeIf { it.isNotEmpty() },
            onBack = links.back,
            actions = {
                OverflowMenu(
                    stringResource(R.string.report_actions),
                    listOf(
                        MenuAction(stringResource(R.string.exam_title_ai), R.drawable.ic_camera, onClick = links.openExam),
                        MenuAction(stringResource(R.string.export_excel), R.drawable.ic_download, enabled = !state.exporting, onClick = onExport),
                    ),
                )
            },
        )
        if (state.exporting) {
            val label = stringResource(R.string.exporting_excel)
            LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = label }, color = MissNgocTheme.colors.primary)
        }
        if (report == null) {
            Column(Modifier.padding(Dimens.screenPadding)) {
                val error = state.error
                if (error != null) {
                    Banner(stringResource(R.string.load_failed_report, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = onRefresh)
                } else {
                    LoadingCards(stringResource(R.string.loading_report))
                }
            }
            return@Column
        }
        MissNgocTabs(listOf(stringResource(R.string.tab_report_grid), stringResource(R.string.tab_question_stats)), tab, { tab = it })
        if (tab == 1) {
            statsTab()
            return@Column
        }
        RefreshBox(state.refreshing, onRefresh, Modifier.fillMaxSize()) {
            val summary = @Composable {
                Column(Modifier.padding(Dimens.screenPadding), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
                    if (state.error != null) {
                        Banner(stringResource(R.string.refresh_failed_report), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = onRefresh)
                    }
                    Summary(report)
                }
            }
            if (isCompactWidth) Cards(report, state.canReview, onOpenRow, summary) else Grid(report, state.canReview, onOpenRow, summary)
        }
    }
}

/** Đã chấm x/y, Điểm trung bình, Cao nhất, Thấp nhất; Cần duyệt and Vắng when above 0; the yellow-row note. */
@Composable
private fun Summary(report: ReportDto) {
    val s = report.summary
    StatTileRow(scroll = true) {
        StatTile(stringResource(R.string.tile_graded), gradedText(s.graded, s.total), tone = StatTone.Good)
        StatTile(stringResource(R.string.tile_report_average), summaryText(s.average))
        StatTile(stringResource(R.string.tile_max), summaryText(s.max))
        StatTile(stringResource(R.string.tile_min), summaryText(s.min))
        if (s.needsReview > 0) StatTile(stringResource(R.string.tile_needs_review), s.needsReview.toString(), tone = StatTone.Warn)
        if (s.absent > 0) StatTile(stringResource(R.string.tile_absent), s.absent.toString())
    }
    if (s.needsReview > 0) Banner(stringResource(R.string.report_review_note), BannerTone.Warning)
}

/** Phone: one card per student with the server's colors, score and rank (web: ReportPage's mobile cards). */
@Composable
private fun Cards(report: ReportDto, canReview: Boolean, onOpenRow: (ReportRowDto) -> Unit, top: @Composable () -> Unit) {
    val colors = MissNgocTheme.colors
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Dimens.space24)) {
        item(key = "top") { top() }
        items(report.rows, key = { it.key }) { row ->
            val opens = canOpenRow(row, canReview)
            val fill = serverColor(row.style?.fill) ?: colors.surface
            val score = row.cells["score"]
            Row(
                Modifier
                    .padding(horizontal = Dimens.screenPadding, vertical = Dimens.space4)
                    .fillMaxWidth()
                    .clip(MissNgocTheme.shapes.card)
                    .background(fill)
                    .border(1.dp, colors.border, MissNgocTheme.shapes.card)
                    .then(if (opens) Modifier.clickable(role = Role.Button) { onOpenRow(row) } else Modifier)
                    .semantics(mergeDescendants = true) {}
                    .heightIn(min = Dimens.minTouch)
                    .padding(horizontal = Dimens.space16, vertical = Dimens.space12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(cellText(row.cells["fullName"]?.value), style = MaterialTheme.typography.titleSmall, color = serverColor(row.style?.font) ?: colors.heading)
                    val line = reportCardLine(row)
                    if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        cellText(score?.value).ifEmpty { "—" },
                        style = MissNgocTheme.typeExtras.score,
                        color = serverColor(score?.style?.font) ?: colors.heading,
                        modifier = Modifier
                            .clip(MissNgocTheme.shapes.small)
                            .background(serverColor(score?.style?.fill) ?: androidx.compose.ui.graphics.Color.Transparent)
                            .padding(horizontal = Dimens.space8, vertical = 2.dp),
                    )
                    val rank = cellText(row.cells["rank"]?.value)
                    if (rank.isNotEmpty()) Text(rank, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
            }
        }
    }
}

/** Wider windows: the full table, first three columns fixed (web: `fixed: 'left'` for idx < 3). */
@Composable
private fun Grid(report: ReportDto, canReview: Boolean, onOpenRow: (ReportRowDto) -> Unit, top: @Composable () -> Unit) {
    val widths = report.columns.associate { c ->
        c.key to if (c.key == "fullName") 180.dp else maxOf(TableCellMinWidth, ((if (c.question != null) 10 else 9) * c.width * 0.9).dp)
    }
    val headerFill = serverColor(report.header?.fill)
    val headerFont = serverColor(report.header?.font)
    FrozenTable(
        rows = report.rows,
        rowKey = { it.key },
        frozen = report.columns.take(3).map { TableColumn(it.key, widths.getValue(it.key)) },
        scrolling = report.columns.drop(3).map { TableColumn(it.key, widths.getValue(it.key)) },
        header = { tc -> TableHeader(report.columns.first { it.key == tc.key }.title, fill = headerFill, font = headerFont) },
        cell = { row, tc ->
            val c = row.cells[tc.key]
            val style: CellStyleDto? = c?.style ?: row.style
            val name = cellText(row.cells["fullName"]?.value)
            val title = report.columns.first { it.key == tc.key }.title
            val text = cellText(c?.value)
            TableCell(
                text = text,
                description = if (tc.key == "fullName") name else "$name · $title: ${text.ifEmpty { "—" }}",
                fill = serverColor(style?.fill),
                font = serverColor(style?.font),
                bold = style?.bold == true,
                alignStart = tc.key == "fullName" || tc.key == "studentCode" || tc.key == "note",
                onClick = if (canOpenRow(row, canReview)) ({ onOpenRow(row) }) else null,
            )
        },
        top = top,
    )
}

// ───── Thống kê câu sai ─────

/** The stats tab with its ViewModel; loads when shown and again on return to the front. */
@Composable
fun QuestionStatsTab(viewModel: StatsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReloadOnStart(viewModel) { viewModel.reload() }
    QuestionStatsContent(state, viewModel::reload)
}

private sealed interface StatsItem {
    data class Title(val text: String) : StatsItem
    data class Question(val version: String, val q: QuestionStatDto) : StatsItem
}

/**
 * One card per question, most-missed first: Câu, Đáp án, Đúng / đã làm, % đúng (bar, red below 50 %), Sai nhiều nhất;
 * grouped by version code when there is more than one. One column on a phone, more when wider.
 */
@Composable
fun QuestionStatsContent(state: StatsUiState, onRetry: () -> Unit) {
    val versions = state.versions
    val items = versions.orEmpty().flatMap { v ->
        val title = if (versions.orEmpty().size > 1) listOf(StatsItem.Title(versionTitle(v))) else emptyList()
        title + questionsInOrder(v.questions).map { StatsItem.Question(v.versionCode, it) }
    }
    val colors = MissNgocTheme.colors
    LazyVerticalGrid(
        columns = GridCells.Adaptive(300.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Dimens.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "status") {
            val error = state.error
            when {
                error != null -> Banner(stringResource(R.string.load_failed_stats, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = onRetry)
                versions == null -> LoadingCards(stringResource(R.string.loading_stats))
                versions.isEmpty() -> EmptyState(stringResource(R.string.stats_empty))
                else -> Spacer(Modifier.height(0.dp))
            }
        }
        items(
            items,
            key = { item -> when (item) { is StatsItem.Title -> "t:${item.text}"; is StatsItem.Question -> "q:${item.version}:${item.q.q}" } },
            span = { item -> if (item is StatsItem.Title) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
        ) { item ->
            when (item) {
                is StatsItem.Title -> Text(
                    item.text,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.heading,
                    modifier = Modifier.padding(top = Dimens.space8).semantics { heading() },
                )
                is StatsItem.Question -> QuestionCard(item.q)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "note") {
            Text(stringResource(R.string.stats_note), style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.padding(top = Dimens.space8))
        }
    }
}

@Composable
private fun QuestionCard(q: QuestionStatDto) {
    val colors = MissNgocTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.card)
            .background(colors.surface)
            .border(1.dp, colors.border, MissNgocTheme.shapes.card)
            .semantics(mergeDescendants = true) {}
            .padding(Dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Dimens.space6),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.stats_question, q.q), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.heading, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.stats_ratio, ratioText(q)), style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = colors.muted)
        }
        Text(stringResource(R.string.stats_answer, answerText(q.correct)), style = MaterialTheme.typography.bodyMedium, color = colors.text)
        val rate = q.correctRate
        if (rate == null) {
            Text("—", style = MaterialTheme.typography.bodySmall, color = colors.muted)
        } else {
            val low = isLowRate(rate)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                Box(Modifier.weight(1f).height(8.dp)) {
                    LinearProgressIndicator(
                        progress = { rate.toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                        color = if (low) colors.danger else colors.primary,
                        trackColor = colors.divider,
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {},
                    )
                }
                Text(
                    stringResource(R.string.stats_percent, percentOf(rate)),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (low) colors.danger else colors.text,
                )
            }
        }
        val top = topWrongText(q.topWrong)
        if (top.isNotEmpty()) Text(stringResource(R.string.stats_top_wrong, top), style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
}
