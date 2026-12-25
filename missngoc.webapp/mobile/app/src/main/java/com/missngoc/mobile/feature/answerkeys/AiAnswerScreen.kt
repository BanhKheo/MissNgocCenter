package com.missngoc.mobile.feature.answerkeys

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.FormScaffold
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.AiPreviewDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.ExamPart
import com.missngoc.mobile.data.remote.XLSX_MIMES
import com.missngoc.mobile.feature.common.copyText
import com.missngoc.mobile.feature.common.rememberFilePicker
import com.missngoc.mobile.feature.common.rememberFileSaver
import com.missngoc.mobile.feature.common.shareText
import com.missngoc.mobile.feature.imports.PromptBox
import com.missngoc.mobile.util.formatScore

data class AiAnswerActions(
    val close: () -> Unit = {},
    val downloadTemplate: () -> Unit = {},
    val copyPrompt: () -> Unit = {},
    val sharePrompt: () -> Unit = {},
    val chooseFile: () -> Unit = {},
    val setText: (String) -> Unit = {},
    val readText: () -> Unit = {},
    val discard: () -> Unit = {},
    val apply: () -> Unit = {},
)

/** Soạn đáp án bằng AI (UI-SCREENS.md section 15). [onDone] returns to Đáp án, which reloads. */
@Composable
fun AiAnswerScreen(viewModel: AiAnswerViewModel, onClose: () -> Unit, onDone: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val save = rememberFileSaver()
    val pick = rememberFilePicker(XLSX_MIMES) { viewModel.readFile(it) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AiAnswerEvent.Message -> messenger?.show(event.text.resolve(context), long = event.long)
                is AiAnswerEvent.Exported -> save(event.file)
                AiAnswerEvent.Done -> onDone()
            }
        }
    }
    AiAnswerContent(
        state,
        AiAnswerActions(
            close = onClose,
            downloadTemplate = viewModel::downloadTemplate,
            copyPrompt = {
                if (copyText(context, context.getString(R.string.prompt_label), state.prompt)) messenger?.show(context.getString(R.string.ai_prompt_copied))
            },
            sharePrompt = { shareText(context, state.prompt) },
            chooseFile = pick,
            setText = viewModel::setText,
            readText = viewModel::readText,
            discard = viewModel::discard,
            apply = viewModel::askApply,
        ),
    )
    if (state.confirmApply) {
        ConfirmDialog(
            title = stringResource(R.string.ai_apply_title, state.graded),
            text = stringResource(R.string.ai_apply_text),
            confirmLabel = stringResource(R.string.save_keys),
            onConfirm = viewModel::apply,
            onDismiss = viewModel::dismissApply,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAnswerContent(state: AiAnswerUiState, actions: AiAnswerActions) {
    val colors = MissNgocTheme.colors
    FormScaffold(
        title = stringResource(R.string.ai_title),
        onClose = actions.close,
        onSave = actions.apply,
        saving = state.busy == AiBusy.Apply,
        saveEnabled = state.canApply,
        saveLabel = stringResource(R.string.save_keys),
    ) {
        Step(1, stringResource(R.string.ai_step1_title), stringResource(R.string.ai_step1_text)) {
            SecondaryButton(stringResource(R.string.ai_template), actions.downloadTemplate, loading = state.busy == AiBusy.Template, icon = R.drawable.ic_file_excel)
        }
        Step(2, stringResource(R.string.ai_step2_title), stringResource(R.string.ai_step2_text)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                SecondaryButton(stringResource(R.string.ai_copy_prompt), actions.copyPrompt, enabled = state.prompt.isNotEmpty(), icon = R.drawable.ic_file_text)
                SecondaryButton(stringResource(R.string.share), actions.sharePrompt, enabled = state.prompt.isNotEmpty())
            }
            state.promptError?.let { Banner(it, BannerTone.Error) }
            PromptBox(state.prompt, stringResource(R.string.prompt_label), Modifier.heightIn(max = 200.dp))
        }
        Step(3, stringResource(R.string.ai_step3_title), stringResource(R.string.ai_step3_text)) {
            PrimaryButton(stringResource(R.string.ai_choose_file), actions.chooseFile, enabled = state.busy == null, loading = state.busy == AiBusy.Parse, icon = R.drawable.ic_cloud_upload)
            val label = stringResource(R.string.ai_paste_label)
            OutlinedTextField(
                value = state.text,
                onValueChange = actions.setText,
                modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp).semantics { contentDescription = label },
                placeholder = { Text(stringResource(R.string.ai_paste_placeholder), style = MaterialTheme.typography.bodyMedium) },
                textStyle = MaterialTheme.typography.bodySmall,
                minLines = 6,
                shape = MissNgocTheme.shapes.field,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surface,
                    unfocusedContainerColor = colors.surface,
                    focusedBorderColor = colors.primary,
                    unfocusedBorderColor = colors.iconMuted,
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text,
                ),
            )
            SecondaryButton(stringResource(R.string.ai_read_text), actions.readText, enabled = state.text.isNotBlank() && state.busy == null, loading = state.busy == AiBusy.Parse, icon = R.drawable.ic_check)
        }
        if (state.busy == AiBusy.Parse) {
            val reading = stringResource(R.string.ai_reading)
            LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = reading }, color = colors.primary)
        }
        val preview = state.preview
        if (preview != null) {
            Text(stringResource(R.string.ai_result_title), style = MaterialTheme.typography.titleMedium, color = colors.heading)
            AiPreview(state.exam, preview)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                SecondaryButton(stringResource(R.string.ai_discard), actions.discard)
                PrimaryButton(stringResource(R.string.save_keys), actions.apply, enabled = state.canApply, loading = state.busy == AiBusy.Apply, icon = R.drawable.ic_save)
            }
        }
    }
}

/** A numbered step: "1. **Tải Excel mẫu** — …", then its controls. */
@Composable
private fun Step(n: Int, title: String, text: String, content: @Composable () -> Unit) {
    val colors = MissNgocTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        Text(
            buildAnnotatedString {
                append("$n. ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.heading)) { append(title) }
                append(text)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text,
        )
        content()
    }
}

/** What the AI's file says: errors, warnings, the exam's facts, its parts and the keys (AiAnswerModal.tsx's Preview). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiPreview(exam: ExamDto?, preview: AiPreviewDto) {
    val r = preview.result
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
        if (r.errors.isNotEmpty()) {
            Banner(stringResource(R.string.ai_errors_title) + "\n" + r.errors.joinToString("\n") { "• $it" }, BannerTone.Error)
        }
        if (r.warnings.isNotEmpty()) {
            Banner(stringResource(R.string.ai_warnings_title) + "\n" + r.warnings.joinToString("\n") { "• $it" }, BannerTone.Warning)
        }
        if (r.parts.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                StatusTag(stringResource(R.string.ai_tag_max, formatScore(r.info.maxScore)), TagTone.Neutral)
                StatusTag(stringResource(R.string.ai_tag_pages, r.info.pages), TagTone.Neutral)
                if (r.info.sheetType.isNotEmpty()) StatusTag(r.info.sheetType, TagTone.Neutral)
                StatusTag(stringResource(R.string.ai_tag_options, r.info.options), TagTone.Neutral)
                StatusTag(stringResource(R.string.ai_tag_count, r.questionCount), TagTone.Blue)
                StatusTag(
                    if (r.keys.size > 1) stringResource(R.string.ai_tag_versions, r.keys.size) else stringResource(R.string.key_version_common),
                    TagTone.Blue,
                )
                if (exam != null && exam.questionCount != r.questionCount) {
                    StatusTag(stringResource(R.string.ai_tag_count_change, exam.questionCount, r.questionCount), TagTone.Gold)
                }
            }
            r.parts.forEach { PartCard(it) }
        }
        if (r.keys.isNotEmpty()) ExpandableKeys(r.keys)
    }
}

/** A part as a card: Phần, Loại, Câu trên giấy, Câu hệ thống, Điểm phần, Ghi chú. */
@Composable
private fun PartCard(p: ExamPart) {
    val colors = MissNgocTheme.colors
    val notes = listOfNotNull(
        p.readAt.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.ai_note_read_at, it) },
        if (p.ignoreAccents) stringResource(R.string.ai_note_accents) else null,
        if (p.boxWins) stringResource(R.string.ai_note_box) else null,
    ).joinToString(" · ").ifEmpty { "—" }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.card)
            .background(colors.surface)
            .border(1.dp, colors.divider, MissNgocTheme.shapes.card)
            .padding(Dimens.space12)
            .semantics(mergeDescendants = true) { },
        verticalArrangement = Arrangement.spacedBy(Dimens.space4),
    ) {
        Fact(stringResource(R.string.ai_part), p.name, bold = true)
        Fact(stringResource(R.string.ai_kind), stringResource(if (p.kind == CHOICE) R.string.kind_choice else R.string.kind_text))
        Fact(stringResource(R.string.ai_paper_q), stringResource(R.string.range, p.from, p.to))
        Fact(stringResource(R.string.ai_system_q), stringResource(R.string.range, p.firstQ, p.lastQ))
        Fact(stringResource(R.string.ai_part_points), formatScore(p.points))
        Fact(stringResource(R.string.ai_notes), notes)
    }
}

@Composable
private fun Fact(label: String, value: String, bold: Boolean = false) {
    val colors = MissNgocTheme.colors
    Row {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.width(110.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
            color = colors.text,
            modifier = Modifier.weight(1f),
        )
    }
}
