package com.missngoc.mobile.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.ColorField
import com.missngoc.mobile.core.designsystem.components.DangerTextButton
import com.missngoc.mobile.core.designsystem.components.FieldGroup
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.MultiChoiceChips
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.SaveBar
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.TitledPanel
import com.missngoc.mobile.core.designsystem.components.UnsavedGuard
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.serverColor
import com.missngoc.mobile.data.remote.ReportTemplateDto
import com.missngoc.mobile.data.remote.ScoreBand
import com.missngoc.mobile.feature.dsl.dslFmt

data class ReportTemplateActions(
    val retry: () -> Unit = {},
    val edit: ((ReportTemplateDto) -> ReportTemplateDto) -> Unit = {},
    val toggleColumn: (String) -> Unit = {},
    val setBand: (Int, (ScoreBand) -> ScoreBand) -> Unit = { _, _ -> },
    val addBand: () -> Unit = {},
    val removeBand: (Int) -> Unit = {},
    val save: () -> Unit = {},
)

/**
 * Mẫu bảng điểm (UI-SCREENS.md section 22): title, columns, switches, colors and score bands, with a live sample of
 * the report below (beside on a wide window). "Lưu" in the save bar.
 */
@Composable
fun ReportTemplateContent(state: ReportTemplateUiState, actions: ReportTemplateActions, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_report_template), onBack = onBack)
        val config = state.config
        val error = state.loadError
        Column(Modifier.weight(1f)) {
            SettingsColumn {
                when {
                    error != null -> Banner(stringResource(R.string.report_template_failed, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retry)
                    config == null -> LoadingCards(stringResource(R.string.report_template_loading), count = 2)
                    isCompactWidth -> {
                        TemplateForm(config, actions)
                        ReportPreview(config)
                    }
                    else -> Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space16)) {
                        Column(Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) { TemplateForm(config, actions) }
                        Column(Modifier.weight(1f)) { ReportPreview(config) }
                    }
                }
            }
        }
        if (config != null) {
            SaveBar(
                text = stringResource(if (state.dirty) R.string.unsaved_changes else R.string.no_changes),
                dirty = state.dirty,
                onDiscard = null,
                onSave = actions.save,
                saving = state.saving,
                saveEnabled = !state.saving,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.TemplateForm(config: ReportTemplateDto, actions: ReportTemplateActions) {
    TitledPanel(stringResource(R.string.report_title_columns)) {
        LabeledField(
            value = config.title,
            onValueChange = { v -> actions.edit { it.copy(title = v.take(200)) } },
            label = stringResource(R.string.report_title_label),
            hint = stringResource(R.string.report_title_hint),
        )
        FieldGroup(stringResource(R.string.report_columns_label)) {
            MultiChoiceChips(
                choices = REPORT_COLUMNS.map { Choice(it.first, it.second) },
                selected = config.columns,
                onToggle = actions.toggleColumn,
            )
        }
        SwitchRow(stringResource(R.string.report_per_question), config.showPerQuestion, { v -> actions.edit { it.copy(showPerQuestion = v) } })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            LabeledColor(stringResource(R.string.report_header_fill), config.header.fill) { v -> actions.edit { it.copy(header = it.header.copy(fill = v)) } }
            LabeledColor(stringResource(R.string.report_header_font), config.header.font) { v -> actions.edit { it.copy(header = it.header.copy(font = v)) } }
            LabeledColor(stringResource(R.string.report_wrong_cell), config.wrongCell.fill) { v -> actions.edit { it.copy(wrongCell = it.wrongCell.copy(fill = v)) } }
            LabeledColor(stringResource(R.string.report_blank_cell), config.blankCell.fill) { v -> actions.edit { it.copy(blankCell = it.blankCell.copy(fill = v)) } }
            LabeledColor(stringResource(R.string.report_review_row), config.needsReviewRow.fill) { v -> actions.edit { it.copy(needsReviewRow = it.needsReviewRow.copy(fill = v)) } }
        }
    }
    TitledPanel(stringResource(R.string.report_bands_title)) {
        config.scoreBands.forEachIndexed { i, b -> BandCard(i, b, config.scoreBands.size > 1, actions) }
        SecondaryButton(stringResource(R.string.report_add_band), actions.addBand, icon = R.drawable.ic_plus)
    }
}

/** A required color: the web's Swatch never clears it. */
@Composable
internal fun LabeledColor(label: String, value: String?, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MissNgocTheme.colors.text)
        ColorField(label, value, { it?.let(onChange) })
    }
}

/** One band: Từ điểm, Xếp loại, Nền, Chữ, a sample tag, and "Xoá dải điểm" while more than one is left. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BandCard(index: Int, band: ScoreBand, canDelete: Boolean, actions: ReportTemplateActions) {
    val colors = MissNgocTheme.colors
    var min by rememberSaveable(band.min) { mutableStateOf(dslFmt(band.min)) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.card)
            .border(1.dp, colors.divider, MissNgocTheme.shapes.card)
            .padding(Dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            LabeledField(
                value = min,
                onValueChange = { text ->
                    min = text
                    text.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..10.0 }?.let { v -> actions.setBand(index) { it.copy(min = v) } }
                },
                label = stringResource(R.string.report_band_min, index + 1),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.width(120.dp),
            )
            LabeledField(
                value = band.label,
                onValueChange = { v -> actions.setBand(index) { it.copy(label = v.take(30)) } },
                label = stringResource(R.string.report_band_label, index + 1),
                modifier = Modifier.weight(1f),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space8), itemVerticalAlignment = Alignment.Bottom) {
            LabeledColor(stringResource(R.string.report_band_fill), band.fill) { v -> actions.setBand(index) { it.copy(fill = v) } }
            LabeledColor(stringResource(R.string.report_band_font), band.font) { v -> actions.setBand(index) { it.copy(font = v) } }
            SampleTag(band.label, band.fill, band.font)
        }
        if (canDelete) DangerTextButton(stringResource(R.string.report_band_delete), { actions.removeBand(index) }, icon = R.drawable.ic_delete)
    }
}

/** Text on the template's colors (data, not theme). */
@Composable
internal fun SampleTag(text: String, fill: String?, font: String?, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    Text(
        text.ifEmpty { "?" },
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = serverColor(font) ?: colors.text,
        modifier = modifier
            .clip(MissNgocTheme.shapes.small)
            .background(serverColor(fill) ?: colors.surface)
            .border(1.dp, serverColor(fill) ?: colors.border, MissNgocTheme.shapes.small)
            .padding(horizontal = Dimens.space8, vertical = Dimens.space4),
    )
}

/** A sample report: the title with sample names, the header row and three students, in the template's colors. */
@Composable
private fun ReportPreview(config: ReportTemplateDto) {
    val colors = MissNgocTheme.colors
    val samples = listOf(Triple("Nguyễn Văn An", 9.0, false), Triple("Trần Thị Bình", 6.75, true), Triple("Lê Minh Châu", 4.5, false))
    TitledPanel(stringResource(R.string.report_preview_title)) {
        Text(
            sampleTitle(config.title, "Lớp 6A", "Kiểm tra Unit 5"),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.heading,
        )
        val shown = config.columns.filter { it in setOf("stt", "fullName", "score", "rank") }.ifEmpty { listOf("fullName") }
        val titles = REPORT_COLUMNS.toMap()
        Row(Modifier.fillMaxWidth().background(serverColor(config.header.fill) ?: colors.tableHead).padding(Dimens.space6)) {
            shown.forEach { key ->
                Text(
                    titles[key].orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (config.header.bold) FontWeight.Bold else FontWeight.Normal),
                    color = serverColor(config.header.font) ?: colors.text,
                    modifier = Modifier.weight(if (key == "fullName") 2f else 1f),
                )
            }
        }
        samples.forEachIndexed { i, (name, score, review) ->
            val band = bandFor(score, config.scoreBands)
            Row(
                Modifier.fillMaxWidth().background(if (review) serverColor(config.needsReviewRow.fill) ?: colors.surface else colors.surface).padding(Dimens.space6),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                shown.forEach { key ->
                    val weight = Modifier.weight(if (key == "fullName") 2f else 1f)
                    when (key) {
                        "stt" -> Text("${i + 1}", style = MaterialTheme.typography.bodySmall, color = colors.text, modifier = weight)
                        "fullName" -> Text(name, style = MaterialTheme.typography.bodySmall, color = colors.text, modifier = weight, maxLines = 1)
                        "score" -> Text(dslFmt(score), style = MaterialTheme.typography.bodySmall, color = colors.text, modifier = weight)
                        "rank" -> Row(weight) { if (band != null) SampleTag(band.label, band.fill, band.font) }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            SampleTag(stringResource(R.string.report_wrong_cell), config.wrongCell.fill, config.wrongCell.font)
            SampleTag(stringResource(R.string.report_blank_cell), config.blankCell.fill, config.blankCell.font)
        }
    }
}

@Composable
fun ReportTemplateScreen(viewModel: ReportTemplateViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.events.collect { messenger?.show(it.resolve(context)) } }
    UnsavedGuard(dirty = state.dirty, asking = state.askingLeave, onAsk = viewModel::askLeave, onStay = viewModel::stay, onLeave = { viewModel.stay(); onBack() })
    ReportTemplateContent(
        state,
        ReportTemplateActions(
            retry = viewModel::load,
            edit = viewModel::edit,
            toggleColumn = viewModel::toggleColumn,
            setBand = viewModel::setBand,
            addBand = viewModel::addBand,
            removeBand = viewModel::removeBand,
            save = viewModel::save,
        ),
        onBack = { if (state.dirty) viewModel.askLeave() else onBack() },
    )
}
