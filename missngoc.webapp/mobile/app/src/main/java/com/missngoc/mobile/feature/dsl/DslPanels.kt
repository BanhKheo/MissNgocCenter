package com.missngoc.mobile.feature.dsl

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.FilterMenu
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.StatTile
import com.missngoc.mobile.core.designsystem.components.StatTileRow
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.serverColor
import com.missngoc.mobile.data.remote.DslCompileResult
import com.missngoc.mobile.data.remote.DslJson
import com.missngoc.mobile.data.remote.DslKeyItem
import com.missngoc.mobile.data.remote.PrettyJson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

// The panels beside the source (web: DslPanels.tsx): Tổng quan, Đáp án, Mô phỏng duyệt, JSON gửi app.

@Composable
private fun NeedValid() = EmptyState(stringResource(R.string.dsl_need_valid))

/** Title, options and versions, four tiles, the sections, the score bands and the review rules. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverviewPanel(result: DslCompileResult?) {
    val p = result?.preview ?: return NeedValid()
    val colors = MissNgocTheme.colors
    val shared = stringResource(R.string.dsl_one_shared_version)
    Text(p.title, style = MaterialTheme.typography.titleMedium, color = colors.heading)
    Text(
        stringResource(R.string.dsl_options_versions, p.options.toList().joinToString(" "), p.versions.joinToString(", ") { it.ifEmpty { shared } }),
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
    )
    StatTileRow(Modifier.padding(vertical = Dimens.space8), scroll = true) {
        StatTile(stringResource(R.string.dsl_stat_questions), p.questions.toString())
        StatTile(stringResource(R.string.dsl_stat_versions), p.versions.size.toString())
        StatTile(stringResource(R.string.dsl_stat_max), dslFmt(p.max))
        StatTile(stringResource(R.string.dsl_stat_rules), p.rules.size.toString())
    }
    if (p.sections.isNotEmpty()) {
        SectionTable(p)
    } else {
        Text(stringResource(R.string.dsl_no_sections), style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
    PanelHeading(stringResource(R.string.dsl_bands_title))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        p.bands.forEachIndexed { i, b ->
            // Colors come from the file (data), not from the theme
            val rest = if (i == p.bands.size - 1) stringResource(R.string.dsl_band_rest) else "≥ ${dslFmt(b.min)}"
            Text(
                "${b.label} $rest",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = serverColor(b.font) ?: colors.text,
                modifier = Modifier
                    .clip(MissNgocTheme.shapes.small)
                    .background(serverColor(b.fill) ?: colors.tableHead)
                    .padding(horizontal = Dimens.space8, vertical = Dimens.space4),
            )
        }
    }
    PanelHeading(stringResource(if (p.defaultReview) R.string.dsl_rules_default else R.string.dsl_rules_title))
    p.rules.forEach { r ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(bottom = Dimens.space6)
                .clip(MissNgocTheme.shapes.card)
                .background(colors.surface)
                .border(1.dp, colors.divider, MissNgocTheme.shapes.card)
                .padding(Dimens.space8),
            verticalArrangement = Arrangement.spacedBy(Dimens.space4),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                Text(r.message ?: stringResource(R.string.status_needs_review), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = colors.text, modifier = Modifier.weight(1f))
                StatusTag(stringResource(if (r.scope == "answer") R.string.dsl_scope_answer else R.string.dsl_scope_submission), TagTone.Neutral)
            }
            Text(r.`when`, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = colors.muted)
        }
    }
}

/** Phần, Loại câu, Số câu, Điểm/câu, Tổng, and "Cộng". */
@Composable
private fun SectionTable(p: com.missngoc.mobile.data.remote.DslPreview) {
    val colors = MissNgocTheme.colors
    val head = MaterialTheme.typography.labelMedium
    val body = MaterialTheme.typography.bodySmall
    @Composable
    fun Line(cells: List<String>, bold: Boolean, background: androidx.compose.ui.graphics.Color) {
        Row(Modifier.fillMaxWidth().background(background).padding(horizontal = Dimens.space8, vertical = Dimens.space6)) {
            cells.forEachIndexed { i, c ->
                Text(
                    c,
                    style = if (bold) head.copy(fontWeight = FontWeight.Bold) else body,
                    color = colors.text,
                    textAlign = if (i >= 2) TextAlign.End else TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(if (i == 0) 1.6f else 1f),
                )
            }
        }
    }
    Column(Modifier.fillMaxWidth().clip(MissNgocTheme.shapes.small).border(1.dp, colors.divider, MissNgocTheme.shapes.small)) {
        Line(
            listOf(
                stringResource(R.string.dsl_col_section), stringResource(R.string.dsl_col_kind), stringResource(R.string.dsl_col_questions),
                stringResource(R.string.dsl_col_per_question), stringResource(R.string.dsl_col_total),
            ),
            bold = true,
            background = colors.tableHead,
        )
        p.sections.forEach { s ->
            Line(
                listOf(
                    s.name,
                    stringResource(if (s.kind == "text") R.string.dsl_kind_text else R.string.dsl_kind_choice),
                    s.questions.toString(), dslFmt(s.perQuestion), dslFmt(s.points),
                ),
                bold = false,
                background = colors.surface,
            )
        }
        Line(listOf(stringResource(R.string.dsl_sum), "", p.questions.toString(), "", dslFmt(p.totalPoints)), bold = true, background = colors.tableHead)
    }
}

/** Each version's keys as small cells; yellow cells are text questions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyGridPanel(result: DslCompileResult?) {
    val keys = result?.outputs?.get("keys") as? JsonObject ?: return NeedValid()
    val codes = keys.keys.toList()
    if (codes.isEmpty()) return NeedValid()
    var code by rememberSaveable { mutableStateOf("") }
    val current = if (code in codes) code else codes.first()
    val colors = MissNgocTheme.colors
    if (codes.size > 1) {
        FilterMenu(
            label = stringResource(R.string.dsl_version_label, current),
            choices = codes.map { Choice(it, stringResource(R.string.dsl_version_label, it)) },
            selected = current,
            onSelect = { code = it },
            modifier = Modifier.padding(bottom = Dimens.space8),
        )
    }
    val items = runCatching {
        val list = (keys[current] as? JsonObject)?.get("items") ?: return@runCatching emptyList()
        DslJson.decodeFromJsonElement(ListSerializer(DslKeyItem.serializer()), list)
    }.getOrDefault(emptyList())
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space6), verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
        items.forEach { it -> KeyCell(it) }
    }
    Text(stringResource(R.string.dsl_keys_note), style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.padding(top = Dimens.space8))
}

@Composable
private fun KeyCell(item: DslKeyItem) {
    val colors = MissNgocTheme.colors
    val text = item.kind == "text"
    val answer = item.correct.joinToString(if (text) " / " else stringResource(R.string.dsl_or))
    val question = stringResource(R.string.dsl_cell_question, item.q)
    val points = stringResource(R.string.dsl_cell_points, dslFmt(item.points))
    Column(
        Modifier
            .width(104.dp)
            .clip(MissNgocTheme.shapes.small)
            .background(if (text) colors.uncertainBg else colors.surface)
            .border(1.dp, colors.border, MissNgocTheme.shapes.small)
            .padding(horizontal = Dimens.space8, vertical = Dimens.space4)
            .semantics { contentDescription = "$question, $points, $answer" },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(question, style = MaterialTheme.typography.labelSmall, color = colors.muted)
            Text(points, style = MaterialTheme.typography.labelSmall, color = colors.muted)
        }
        Text(
            answer,
            style = if (text) MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyLarge,
            color = if (text) colors.codeString else colors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Chạy trên N bài đã chấm": tiles, then one card per paper. */
@Composable
fun SimulatePanel(state: ExamDslUiState, actions: ExamDslActions) {
    if (state.result?.ok != true) return NeedValid()
    val sim = state.simulate
    val colors = MissNgocTheme.colors
    val loadError = sim.loadError
    when {
        loadError != null -> {
            Banner(stringResource(R.string.dsl_sheets_failed, loadError), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.loadSheets)
            return
        }
        !sim.loaded -> return EmptyState(stringResource(R.string.dsl_sheets_loading))
        sim.count == 0 -> return EmptyState(stringResource(R.string.dsl_no_sheets))
    }
    PrimaryButton(
        stringResource(R.string.dsl_run_simulate, sim.count),
        actions.simulate,
        Modifier.fillMaxWidth(),
        loading = sim.busy,
        icon = R.drawable.ic_play_circle,
    )
    Text(stringResource(R.string.dsl_simulate_hint), style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.padding(vertical = Dimens.space8))
    if (sim.failed) Banner(stringResource(R.string.dsl_simulate_failed), BannerTone.Error)
    val res = sim.result ?: return
    val s = res.summary
    StatTileRow(Modifier.padding(vertical = Dimens.space8), scroll = true) {
        StatTile(stringResource(R.string.dsl_sim_needs_review), "${s.needsReview}/${s.submissions}")
        StatTile(stringResource(R.string.dsl_sim_percent), "${dslFmt(s.needsReviewPercent)}%")
        StatTile(stringResource(R.string.dsl_sim_average), s.averageScore?.let { dslFmt(it) } ?: "—")
        StatTile(stringResource(R.string.dsl_sim_uncertain), s.uncertainNotFlagged.toString())
    }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        res.results.forEach { r ->
            val why = flagSummary(r.flags)
            ListCard(
                title = r.student,
                onClick = null,
                meta = listOfNotNull(
                    stringResource(R.string.dsl_sim_score_band, r.score?.let { dslFmt(it) } ?: "—", r.band ?: "—"),
                    why.ifEmpty { null },
                ).joinToString("\n"),
            ) {
                if (r.status == "GRADED") StatusTag(stringResource(R.string.status_graded), TagTone.Green) else StatusTag(stringResource(R.string.status_needs_review), TagTone.Gold)
            }
        }
    }
}

/** What goes to the app: the exam, the keys, the report template, or the review rules, as JSON. */
@Composable
fun JsonPanel(outputs: JsonObject?) {
    outputs ?: return NeedValid()
    var target by rememberSaveable { mutableStateOf("keys") }
    val colors = MissNgocTheme.colors
    val choices = listOf(
        Choice("exam", stringResource(R.string.dsl_json_exam)),
        Choice("keys", stringResource(R.string.dsl_json_keys)),
        Choice("report", stringResource(R.string.dsl_json_report)),
        Choice("review", stringResource(R.string.dsl_json_review)),
    )
    FilterMenu(
        label = stringResource(R.string.dsl_json_pick),
        choices = choices,
        selected = target,
        onSelect = { target = it },
        modifier = Modifier.fillMaxWidth().padding(bottom = Dimens.space8),
    )
    val element: JsonElement = outputs[target] ?: kotlinx.serialization.json.JsonNull
    SelectionContainer(
        Modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.field)
            .background(colors.bg)
            .border(1.dp, colors.divider, MissNgocTheme.shapes.field),
    ) {
        Text(
            PrettyJson.encodeToString(JsonElement.serializer(), element),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = colors.text,
            softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(Dimens.space12),
        )
    }
}
