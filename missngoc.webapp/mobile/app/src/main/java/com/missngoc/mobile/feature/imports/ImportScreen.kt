package com.missngoc.mobile.feature.imports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.FieldHint
import com.missngoc.mobile.core.designsystem.components.FormScaffold
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTextButton
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.components.TitledPanel
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.IMPORT_MIMES
import com.missngoc.mobile.data.remote.ImportPreviewDto
import com.missngoc.mobile.data.remote.ImportRowDto
import com.missngoc.mobile.data.remote.ImportSpecDto
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.feature.answerkeys.KeyPreview
import com.missngoc.mobile.feature.common.copyText
import com.missngoc.mobile.feature.common.rememberFilePicker
import com.missngoc.mobile.feature.common.rememberFileSaver
import com.missngoc.mobile.feature.common.shareText

/** What the screen's controls do; one object so the content can be shown in tests without a ViewModel. */
data class ImportActions(
    val close: () -> Unit = {},
    val save: () -> Unit = {},
    val retrySpec: () -> Unit = {},
    val downloadTemplate: () -> Unit = {},
    val openPrompt: () -> Unit = {},
    val closePrompt: () -> Unit = {},
    val copyPrompt: (String) -> Unit = {},
    val sharePrompt: (String) -> Unit = {},
    val chooseFile: () -> Unit = {},
    val showMore: () -> Unit = {},
)

/**
 * Nhập từ Excel (UI-SCREENS.md section 10): full screen on a phone, a dialog of at most 560dp when wider. [onSaved]
 * closes it after "Đã lưu N dòng"; the list behind reloads by itself.
 */
@Composable
fun ImportScreen(viewModel: ImportViewModel, onClose: () -> Unit, onSaved: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val save = rememberFileSaver()
    val pick = rememberFilePicker(IMPORT_MIMES) { viewModel.choose(it) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ImportEvent.Message -> messenger?.show(event.text.resolve(context))
                is ImportEvent.Exported -> save(event.file)
                ImportEvent.Saved -> onSaved()
            }
        }
    }
    ImportContent(
        state,
        ImportActions(
            close = onClose,
            save = viewModel::save,
            retrySpec = viewModel::loadSpec,
            downloadTemplate = viewModel::downloadTemplate,
            openPrompt = viewModel::openPrompt,
            closePrompt = viewModel::closePrompt,
            copyPrompt = { prompt ->
                if (copyText(context, context.getString(R.string.prompt_label), prompt)) messenger?.show(context.getString(R.string.prompt_copied))
            },
            sharePrompt = { shareText(context, it) },
            chooseFile = pick,
            showMore = viewModel::showMoreRows,
        ),
    )
}

@Composable
fun ImportContent(state: ImportUiState, actions: ImportActions) {
    val spec = state.spec
    val preview = state.preview
    FormScaffold(
        title = stringResource(R.string.import_title, spec?.title.orEmpty()),
        onClose = actions.close,
        onSave = actions.save,
        saving = state.busy == ImportBusy.Saving,
        saveEnabled = state.canSave,
        saveLabel = if (preview?.canSave == true) stringResource(R.string.save_rows, preview.summary.total) else stringResource(R.string.save),
    ) {
        val specError = state.specError
        when {
            spec != null -> Format(spec, state.busy == ImportBusy.Template, actions)
            specError != null -> Banner(stringResource(R.string.load_failed_spec, specError), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retrySpec)
            else -> LoadingCards(stringResource(R.string.loading_spec), itemHeight = 120.dp, count = 1)
        }
        ChooseFile(state.file, state.busy != null, actions.chooseFile)
        if (state.busy == ImportBusy.Checking) {
            val label = stringResource(R.string.checking_file)
            LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = label }, color = MissNgocTheme.colors.primary)
        }
        if (preview != null) Preview(state.type, preview, state.shownRows, actions.showMore)
    }
    if (state.promptOpen && spec != null) PromptSheet(spec, actions)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Format(spec: ImportSpecDto, downloading: Boolean, actions: ImportActions) {
    val colors = MissNgocTheme.colors
    TitledPanel(stringResource(R.string.import_format)) {
        spec.columns.forEach { col ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(MissNgocTheme.shapes.small)
                    .background(colors.bg)
                    .padding(Dimens.space12)
                    .semantics(mergeDescendants = true) { },
                verticalArrangement = Arrangement.spacedBy(Dimens.space4),
            ) {
                Row {
                    Text(col.header, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.heading, modifier = Modifier.weight(1f))
                    if (col.required) StatusTag(stringResource(R.string.col_required), TagTone.Red)
                }
                FactLine(stringResource(R.string.col_format), col.format)
                val examples = examplesText(col.examples)
                if (examples.isNotEmpty()) FactLine(stringResource(R.string.col_examples), examples)
                if (!col.required) FactLine(stringResource(R.string.col_required), stringResource(R.string.required_no))
            }
        }
        spec.rules.forEach { rule -> Text("• $rule", style = MaterialTheme.typography.bodySmall, color = colors.muted) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            SecondaryButton(stringResource(R.string.download_template), actions.downloadTemplate, loading = downloading, icon = R.drawable.ic_download)
            SecondaryButton(stringResource(R.string.make_prompt), actions.openPrompt, icon = R.drawable.ic_spark)
        }
    }
}

@Composable
private fun FactLine(label: String, value: String) {
    val colors = MissNgocTheme.colors
    Row {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.width(80.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = colors.text, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ChooseFile(file: PickedFile?, busy: Boolean, choose: () -> Unit) {
    val colors = MissNgocTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.panel)
            .border(1.dp, colors.iconMuted, MissNgocTheme.shapes.panel)
            .padding(Dimens.space16),
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
    ) {
        PrimaryButton(stringResource(R.string.choose_file), choose, Modifier.fillMaxWidth(), enabled = !busy, icon = R.drawable.ic_inbox)
        if (file != null) Text(stringResource(R.string.chosen_file, file.name), style = MaterialTheme.typography.bodyMedium, color = colors.text)
        FieldHint(stringResource(R.string.choose_hint))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Preview(type: String, preview: ImportPreviewDto, shown: Int, showMore: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            summaryChips(preview, type).forEach { chip ->
                when (chip.kind) {
                    ChipKind.Total -> StatusTag(stringResource(R.string.chip_total, chip.count), TagTone.Neutral)
                    ChipKind.Valid -> StatusTag(stringResource(R.string.chip_valid, chip.count), TagTone.Green)
                    ChipKind.Invalid -> StatusTag(stringResource(R.string.chip_invalid, chip.count), TagTone.Red)
                    ChipKind.Create -> StatusTag(stringResource(R.string.chip_create, chip.count), TagTone.Blue)
                    ChipKind.Update -> StatusTag(stringResource(R.string.chip_update, chip.count), TagTone.Orange)
                }
            }
        }
        if (preview.fileErrors.isNotEmpty()) {
            Banner(
                stringResource(R.string.file_errors_title) + "\n" + preview.fileErrors.joinToString("\n") { "• $it" },
                BannerTone.Error,
            )
        }
        if (preview.summary.invalid > 0) Banner(stringResource(R.string.rows_invalid), BannerTone.Warning)
        if (preview.canSave) Banner(stringResource(R.string.file_valid), BannerTone.Success)
        val keys = preview.extra
        if (!keys.isNullOrEmpty()) KeyPreview(keys)
        val rows = invalidFirst(preview.rows)
        rows.take(shown).forEach { row -> RowCard(row, preview.headers) }
        if (rows.size > shown) MissNgocTextButton(stringResource(R.string.more_rows, rows.size - shown), showMore)
    }
}

/** One row of the file: "Dòng N", its values, then its errors in red or the "Cập nhật" tag. */
@Composable
private fun RowCard(row: ImportRowDto, headers: List<String>) {
    val colors = MissNgocTheme.colors
    val bad = row.errors.isNotEmpty()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.card)
            .background(if (bad) colors.tagRed.background else colors.surface)
            .border(1.dp, if (bad) colors.danger else colors.divider, MissNgocTheme.shapes.card)
            .padding(Dimens.space12)
            .semantics(mergeDescendants = true) { },
        verticalArrangement = Arrangement.spacedBy(Dimens.space4),
    ) {
        Row {
            Text(stringResource(R.string.row_number, row.rowNumber), style = MaterialTheme.typography.titleSmall, color = colors.heading, modifier = Modifier.weight(1f))
            if (showsUpdateTag(row)) StatusTag(stringResource(R.string.tag_update), TagTone.Orange)
        }
        headers.forEach { h ->
            val v = row.values[h]
            if (!v.isNullOrEmpty()) FactLine(h, v)
        }
        if (bad) Text(rowErrorText(row), style = MaterialTheme.typography.bodySmall, color = colors.danger)
    }
}

/** "Tạo prompt cho chatbot": the web's words, the privacy note, the prompt, "Sao chép" and "Chia sẻ". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PromptSheet(spec: ImportSpecDto, actions: ImportActions) {
    val colors = MissNgocTheme.colors
    ModalBottomSheet(
        onDismissRequest = actions.closePrompt,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.screenPadding)
                .navigationBarsPadding()
                .padding(bottom = Dimens.space16),
            verticalArrangement = Arrangement.spacedBy(Dimens.space12),
        ) {
            Text(stringResource(R.string.prompt_title), style = MaterialTheme.typography.titleLarge, color = colors.heading)
            Text(stringResource(R.string.prompt_intro), style = MaterialTheme.typography.bodyMedium, color = colors.text)
            spec.privacyNote?.let { Banner(it, BannerTone.Warning) }
            PromptBox(spec.prompt, stringResource(R.string.prompt_label))
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                PrimaryButton(stringResource(R.string.copy), { actions.copyPrompt(spec.prompt) }, icon = R.drawable.ic_file_text)
                SecondaryButton(stringResource(R.string.share), { actions.sharePrompt(spec.prompt) })
                MissNgocTextButton(stringResource(R.string.close), actions.closePrompt)
            }
        }
    }
}

/** A read-only prompt in monospace; the text can be selected by hand. */
@Composable
fun PromptBox(prompt: String, label: String, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    SelectionContainer(
        modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp)
            .clip(MissNgocTheme.shapes.field)
            .background(colors.bg)
            .border(1.dp, colors.divider, MissNgocTheme.shapes.field)
            .semantics { contentDescription = label },
    ) {
        Text(
            prompt,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = colors.text,
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(Dimens.space12),
        )
    }
}
