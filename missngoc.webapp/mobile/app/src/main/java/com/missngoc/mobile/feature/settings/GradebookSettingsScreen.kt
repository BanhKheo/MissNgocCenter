package com.missngoc.mobile.feature.settings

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.ColorField
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.DangerTextButton
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTextButton
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.SaveBar
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.TitledPanel
import com.missngoc.mobile.core.designsystem.components.UnsavedGuard
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.CategoryDto
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.remote.HeaderColors
import com.missngoc.mobile.feature.dsl.dslFmt

data class GradebookSettingsActions(
    val retryCategories: () -> Unit = {},
    val retryTemplate: () -> Unit = {},
    val updateCategory: (CategoryDto, String, Any?) -> Unit = { _, _, _ -> },
    val openAdd: () -> Unit = {},
    val closeAdd: () -> Unit = {},
    val add: (String, Double) -> Unit = { _, _ -> },
    val askDelete: (CategoryDto) -> Unit = {},
    val edit: ((GradebookTemplateDto) -> GradebookTemplateDto) -> Unit = {},
    val openCode: (homework: Boolean, index: Int?) -> Unit = { _, _ -> },
    val editCode: ((CodeDraft) -> CodeDraft) -> Unit = {},
    val applyCode: () -> Unit = {},
    val removeCode: () -> Unit = {},
    val closeCode: () -> Unit = {},
    val save: () -> Unit = {},
)

/**
 * Sổ điểm và hệ số (UI-SCREENS.md section 22; the menu says "Sổ điểm và trọng số", as on the web). Loại bài saves
 * each change at once; the template below is saved with "Lưu mẫu sổ điểm". Codes are cards that open a form.
 */
@Composable
fun GradebookSettingsContent(state: GradebookSettingsUiState, actions: GradebookSettingsActions, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.gradebook_settings_title), subtitle = stringResource(R.string.gradebook_settings_subtitle), onBack = onBack)
        Column(Modifier.weight(1f)) {
            SettingsColumn {
                CategoriesPanel(state, actions)
                val error = state.templateError
                val config = state.config
                when {
                    error != null -> Banner(stringResource(R.string.gradebook_template_failed, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retryTemplate)
                    config == null -> LoadingCards(stringResource(R.string.gradebook_template_loading), count = 2)
                    else -> TemplatePanels(config, actions)
                }
            }
        }
        if (state.config != null) {
            SaveBar(
                text = stringResource(if (state.dirty) R.string.unsaved_changes else R.string.no_changes),
                dirty = state.dirty,
                onDiscard = null,
                onSave = actions.save,
                saving = state.saving,
                saveLabel = stringResource(R.string.gradebook_template_save),
                saveEnabled = !state.saving,
            )
        }
    }
    if (state.adding) AddCategoryDialog(actions)
    state.codeDraft?.let { CodeDialog(it, state.config, actions) }
}

@Composable
private fun CategoriesPanel(state: GradebookSettingsUiState, actions: GradebookSettingsActions) {
    TitledPanel(stringResource(R.string.categories_title)) {
        Text(stringResource(R.string.categories_hint), style = MaterialTheme.typography.bodySmall, color = MissNgocTheme.colors.muted)
        SecondaryButton(stringResource(R.string.category_add), actions.openAdd, icon = R.drawable.ic_plus)
        val error = state.categoriesError
        when {
            error != null -> Banner(stringResource(R.string.categories_failed, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retryCategories)
            state.categoriesLoading -> LoadingCards(stringResource(R.string.categories_loading), count = 2)
        }
        state.categories.forEach { c -> CategoryCard(c, actions) }
    }
}

/** Name, weight and order save when the field is left or Done is pressed; colors save when picked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryCard(c: CategoryDto, actions: GradebookSettingsActions) {
    val colors = MissNgocTheme.colors
    var name by rememberSaveable(c.id, c.name) { mutableStateOf(c.name) }
    var weight by rememberSaveable(c.id, c.weight) { mutableStateOf(dslFmt(c.weight)) }
    var order by rememberSaveable(c.id, c.sortOrder) { mutableStateOf(c.sortOrder.toString()) }
    val commitName = { actions.updateCategory(c, "name", name) }
    val commitWeight = { weight.replace(',', '.').toDoubleOrNull()?.let { actions.updateCategory(c, "weight", it) } ?: Unit }
    val commitOrder = { order.toIntOrNull()?.let { actions.updateCategory(c, "sortOrder", it) } ?: Unit }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.card)
            .border(1.dp, colors.divider, MissNgocTheme.shapes.card)
            .padding(Dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
    ) {
        LabeledField(
            value = name,
            onValueChange = { name = it.take(60) },
            label = stringResource(R.string.category_name_of, c.name),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commitName() }),
            modifier = Modifier.onFocusChanged { if (!it.isFocused) commitName() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            LabeledField(
                value = weight,
                onValueChange = { weight = it },
                label = stringResource(R.string.category_weight),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commitWeight() }),
                modifier = Modifier.weight(1f).onFocusChanged { if (!it.isFocused) commitWeight() },
            )
            LabeledField(
                value = order,
                onValueChange = { order = it.filter(Char::isDigit).take(4) },
                label = stringResource(R.string.category_order),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commitOrder() }),
                modifier = Modifier.weight(1f).onFocusChanged { if (!it.isFocused) commitOrder() },
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space8), itemVerticalAlignment = Alignment.Bottom) {
            LabeledColor(stringResource(R.string.category_header_fill), c.headerFill) { actions.updateCategory(c, "headerFill", it) }
            LabeledColor(stringResource(R.string.category_header_font), c.headerFont) { actions.updateCategory(c, "headerFont", it) }
            SampleTag("${c.name} x${dslFmt(c.weight)}", c.headerFill, c.headerFont)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.category_exam_count, c.examCount), style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.weight(1f))
            DangerTextButton(stringResource(R.string.category_delete), { actions.askDelete(c) }, icon = R.drawable.ic_delete)
        }
    }
}

@Composable
private fun ColumnScope.TemplatePanels(config: GradebookTemplateDto, actions: GradebookSettingsActions) {
    TitledPanel(stringResource(R.string.gb_title_colors)) {
        LabeledField(
            value = config.title,
            onValueChange = { v -> actions.edit { it.copy(title = v.take(200)) } },
            label = stringResource(R.string.gb_title_label),
            hint = stringResource(R.string.gb_title_hint),
        )
        HeaderRow(stringResource(R.string.gb_header_main), config.header, stringResource(R.string.gb_sample_main)) { v -> actions.edit { it.copy(header = v) } }
        HeaderRow(stringResource(R.string.gb_header_session), config.sessionHeader, "B3 · T7 10/10") { v -> actions.edit { it.copy(sessionHeader = v) } }
        HeaderRow(stringResource(R.string.gb_header_homework), config.homeworkHeader, "D/ND") { v -> actions.edit { it.copy(homeworkHeader = v) } }
        HeaderRow(stringResource(R.string.gb_header_score), config.scoreHeader, stringResource(R.string.gb_sample_score)) { v -> actions.edit { it.copy(scoreHeader = v) } }
        LabeledColor(stringResource(R.string.gb_score_fill), config.scoreColumnFill) { v -> actions.edit { it.copy(scoreColumnFill = v) } }
        LowScoreRow(config, actions)
        SwitchRow(stringResource(R.string.gb_highlight_low_average), config.highlightLowAverage, { v -> actions.edit { it.copy(highlightLowAverage = v) } })
        SwitchRow(stringResource(R.string.gb_show_student_code), config.showStudentCode, { v -> actions.edit { it.copy(showStudentCode = v) } })
        var decimals by rememberSaveable(config.averageDecimals) { mutableStateOf(config.averageDecimals.toString()) }
        LabeledField(
            value = decimals,
            onValueChange = { text ->
                decimals = text.filter(Char::isDigit).take(1)
                decimals.toIntOrNull()?.takeIf { it in 0..2 }?.let { v -> actions.edit { it.copy(averageDecimals = v) } }
            },
            label = stringResource(R.string.gb_average_decimals),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(220.dp),
        )
    }
    TitledPanel(stringResource(R.string.gb_attendance_codes)) {
        config.attendanceCodes.forEachIndexed { i, code ->
            ListCard(
                title = "${code.code} · ${code.label}",
                onClick = { actions.openCode(false, i) },
                meta = if (code.present) stringResource(R.string.gb_counts_present) else null,
            ) { SampleTag(code.code.ifEmpty { "?" }, code.fill, code.font) }
        }
        SecondaryButton(stringResource(R.string.gb_add_code), { actions.openCode(false, null) }, icon = R.drawable.ic_plus)
        Text(stringResource(R.string.gb_present_hint), style = MaterialTheme.typography.bodySmall, color = MissNgocTheme.colors.muted)
    }
    TitledPanel(stringResource(R.string.gb_homework_codes)) {
        config.homeworkCodes.forEachIndexed { i, code ->
            ListCard(title = "${code.code} · ${code.label}", onClick = { actions.openCode(true, i) }) { SampleTag(code.code.ifEmpty { "?" }, code.fill, code.font) }
        }
        SecondaryButton(stringResource(R.string.gb_add_code), { actions.openCode(true, null) }, icon = R.drawable.ic_plus)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeaderRow(label: String, value: HeaderColors, sample: String, onChange: (HeaderColors) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MissNgocTheme.colors.text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space8), itemVerticalAlignment = Alignment.Bottom) {
            LabeledColor(stringResource(R.string.gb_fill), value.fill) { onChange(value.copy(fill = it)) }
            LabeledColor(stringResource(R.string.gb_font), value.font) { onChange(value.copy(font = it)) }
            SampleTag(sample, value.fill, value.font)
        }
    }
}

/** "Tô màu điểm dưới" N / 10, its colors and a sample "4,3". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LowScoreRow(config: GradebookTemplateDto, actions: GradebookSettingsActions) {
    val low = config.lowScore
    var below by rememberSaveable(low.below) { mutableStateOf(dslFmt(low.below)) }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        LabeledField(
            value = below,
            onValueChange = { text ->
                below = text
                text.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..10.0 }?.let { v -> actions.edit { it.copy(lowScore = it.lowScore.copy(below = v)) } }
            },
            label = stringResource(R.string.gb_low_score),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            trailingIcon = { Text("/ 10", color = MissNgocTheme.colors.muted) },
            modifier = Modifier.width(200.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space8), itemVerticalAlignment = Alignment.Bottom) {
            LabeledColor(stringResource(R.string.gb_fill), low.fill) { v -> actions.edit { it.copy(lowScore = it.lowScore.copy(fill = v)) } }
            LabeledColor(stringResource(R.string.gb_font), low.font) { v -> actions.edit { it.copy(lowScore = it.lowScore.copy(font = v)) } }
            SampleTag("4,3", low.fill, low.font)
        }
    }
}

/** "Thêm loại bài": Tên loại bài and Hệ số (1 by default). */
@Composable
private fun AddCategoryDialog(actions: GradebookSettingsActions) {
    var name by rememberSaveable { mutableStateOf("") }
    var weight by rememberSaveable { mutableStateOf("1") }
    var tried by rememberSaveable { mutableStateOf(false) }
    val weightValue = weight.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
    AlertDialog(
        onDismissRequest = actions.closeAdd,
        containerColor = MissNgocTheme.colors.surface,
        shape = MissNgocTheme.shapes.panel,
        title = { Text(stringResource(R.string.category_add), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
                LabeledField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = stringResource(R.string.category_name),
                    hint = stringResource(R.string.category_name_placeholder),
                    error = if (tried && name.isBlank()) stringResource(R.string.category_name_required) else null,
                )
                LabeledField(
                    value = weight,
                    onValueChange = { weight = it },
                    label = stringResource(R.string.category_weight),
                    error = if (tried && weightValue == null) stringResource(R.string.category_weight_error) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            PrimaryButton(stringResource(R.string.add), {
                tried = true
                if (name.isNotBlank() && weightValue != null) actions.add(name, weightValue)
            })
        },
        dismissButton = { MissNgocTextButton(stringResource(R.string.cancel), actions.closeAdd) },
    )
}

/** A code's form: Mã, Ý nghĩa, Tính có mặt (attendance), Nền ô and Chữ (may be cleared); "Xoá mã" when not the last. */
@Composable
private fun CodeDialog(draft: CodeDraft, config: GradebookTemplateDto?, actions: GradebookSettingsActions) {
    val count = if (draft.homework) config?.homeworkCodes?.size ?: 0 else config?.attendanceCodes?.size ?: 0
    AlertDialog(
        onDismissRequest = actions.closeCode,
        containerColor = MissNgocTheme.colors.surface,
        shape = MissNgocTheme.shapes.panel,
        title = {
            Text(
                stringResource(if (draft.homework) R.string.gb_homework_code else R.string.gb_attendance_code),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
                LabeledField(
                    value = draft.code,
                    onValueChange = { v -> actions.editCode { it.copy(code = v.uppercase().trim().take(4)) } },
                    label = stringResource(R.string.gb_code),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                )
                LabeledField(value = draft.label, onValueChange = { v -> actions.editCode { it.copy(label = v.take(40)) } }, label = stringResource(R.string.gb_code_label))
                if (!draft.homework) {
                    SwitchRow(stringResource(R.string.gb_counts_present), draft.present, { v -> actions.editCode { it.copy(present = v) } })
                }
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
                    Text(stringResource(R.string.gb_cell_fill), style = MaterialTheme.typography.bodyMedium)
                    ColorField(stringResource(R.string.gb_cell_fill), draft.fill, { v -> actions.editCode { it.copy(fill = v) } }, allowClear = true)
                }
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
                    Text(stringResource(R.string.gb_font), style = MaterialTheme.typography.bodyMedium)
                    ColorField(stringResource(R.string.gb_font), draft.font, { v -> actions.editCode { it.copy(font = v) } }, allowClear = true)
                }
                SampleTag(draft.code.ifEmpty { "?" }, draft.fill, draft.font)
                if (draft.index != null && count > 1) {
                    DangerTextButton(stringResource(R.string.gb_delete_code), actions.removeCode, icon = R.drawable.ic_delete)
                }
            }
        },
        confirmButton = { PrimaryButton(stringResource(R.string.color_done), actions.applyCode, enabled = draft.code.isNotBlank() && draft.label.isNotBlank()) },
        dismissButton = { MissNgocTextButton(stringResource(R.string.cancel), actions.closeCode) },
    )
}

@Composable
fun GradebookSettingsScreen(viewModel: GradebookSettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.events.collect { messenger?.show(it.resolve(context)) } }
    UnsavedGuard(dirty = state.dirty, asking = state.askingLeave, onAsk = viewModel::askLeave, onStay = viewModel::stay, onLeave = { viewModel.stay(); onBack() })
    state.confirmDelete?.let { c ->
        ConfirmDialog(
            title = stringResource(R.string.category_delete_title, c.name),
            text = if (c.examCount > 0) stringResource(R.string.category_delete_text, c.examCount) else "",
            confirmLabel = stringResource(R.string.delete),
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete,
            destructive = true,
        )
    }
    GradebookSettingsContent(
        state,
        GradebookSettingsActions(
            retryCategories = viewModel::loadCategories,
            retryTemplate = viewModel::loadTemplate,
            updateCategory = viewModel::updateCategory,
            openAdd = viewModel::openAdd,
            closeAdd = viewModel::closeAdd,
            add = viewModel::addCategory,
            askDelete = viewModel::askDelete,
            edit = viewModel::edit,
            openCode = viewModel::openCode,
            editCode = viewModel::editCode,
            applyCode = viewModel::applyCode,
            removeCode = viewModel::removeCode,
            closeCode = viewModel::closeCode,
            save = viewModel::save,
        ),
        onBack = { if (state.dirty) viewModel.askLeave() else onBack() },
    )
}
