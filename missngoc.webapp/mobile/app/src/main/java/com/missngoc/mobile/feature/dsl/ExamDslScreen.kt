package com.missngoc.mobile.feature.dsl

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.CheckboxRow
import com.missngoc.mobile.core.designsystem.components.CodeEditor
import com.missngoc.mobile.core.designsystem.components.CodeEditorController
import com.missngoc.mobile.core.designsystem.components.CodeMark
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTabs
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.SaveBar
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.components.UnsavedGuard
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.isShortHeight
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocColors
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.DslDiagnostic
import com.missngoc.mobile.feature.common.copyText
import com.missngoc.mobile.feature.common.rememberFileSaver
import com.missngoc.mobile.feature.common.shareText
import com.missngoc.mobile.feature.imports.PromptBox

/** The panels beside the source; on a phone the source is the first tab. */
enum class DslTab(val title: Int) {
    Source(R.string.dsl_tab_source),
    Overview(R.string.dsl_tab_overview),
    Keys(R.string.dsl_tab_keys),
    Simulate(R.string.dsl_tab_simulate),
    Json(R.string.dsl_tab_json),
}

data class ExamDslActions(
    val edit: (TextFieldValue) -> Unit = {},
    val withReport: (Boolean) -> Unit = {},
    val save: () -> Unit = {},
    val download: () -> Unit = {},
    val copyPrompt: () -> Unit = {},
    val sharePrompt: () -> Unit = {},
    val loadSheets: () -> Unit = {},
    val simulate: () -> Unit = {},
    val retry: () -> Unit = {},
    val back: () -> Unit = {},
)

/**
 * Soạn đề bằng ExamDSL (UI-SCREENS.md section 16). A phone in portrait shows tabs Mã nguồn · Tổng quan · Đáp án ·
 * Mô phỏng duyệt · JSON gửi app; a wider window or a phone in landscape shows the source on the left and the other
 * tabs on the right. "Lưu vào bài kiểm tra" sits in the save bar.
 */
@Composable
fun ExamDslContent(
    state: ExamDslUiState,
    editor: TextFieldValue,
    actions: ExamDslActions,
    canTemplate: Boolean,
    controller: CodeEditorController = remember { CodeEditorController() },
    onPick: (DslDiagnostic) -> Unit = {},
) {
    val sideBySide = !isCompactWidth || isShortHeight
    // Kept by name: turning the phone drops or brings back the Mã nguồn tab
    var picked by rememberSaveable { mutableStateOf(DslTab.Source.name) }
    val tabs = if (sideBySide) DslTab.entries.drop(1) else DslTab.entries
    val current = tabs.firstOrNull { it.name == picked } ?: tabs.first()
    val pick: (Int) -> Unit = { picked = tabs[it].name }
    LaunchedEffect(current) { if (current == DslTab.Simulate) actions.loadSheets() }

    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(
            stringResource(R.string.dsl_title),
            subtitle = state.exam?.let { e -> listOfNotNull(e.title, e.classRef?.name).joinToString(" · ") },
            onBack = actions.back,
            actions = {
                if (state.source != null && !state.manual) {
                    IconButton(onClick = actions.download) {
                        Icon(painterResource(R.drawable.ic_download), stringResource(R.string.dsl_download), Modifier.size(Dimens.barIcon), tint = MissNgocTheme.colors.primary)
                    }
                }
            },
        )
        val loadError = state.loadError
        when {
            loadError != null -> Column(Modifier.padding(Dimens.screenPadding)) {
                Banner(stringResource(R.string.dsl_load_failed, loadError), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retry)
            }
            state.loading -> Column(Modifier.padding(Dimens.screenPadding)) { LoadingCards(stringResource(R.string.dsl_loading), count = 2) }
            state.manual -> Column(Modifier.padding(Dimens.screenPadding)) {
                Banner(stringResource(R.string.dsl_manual), BannerTone.Info)
            }
            else -> Column(
                Modifier
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = Dimens.screenPadding, vertical = Dimens.space8),
                verticalArrangement = Arrangement.spacedBy(Dimens.space8),
            ) {
                StatusTags(state)
                if (state.serviceDown) {
                    Banner(stringResource(R.string.dsl_service_down), BannerTone.Warning)
                }
                PromptSection(state, actions)
                if (sideBySide) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Dimens.space12)) {
                        Column(Modifier.weight(0.55f).fillMaxSize()) { SourcePanel(state, editor, actions, controller, onPick) }
                        Column(Modifier.weight(0.45f).fillMaxSize()) {
                            MissNgocTabs(tabs.map { stringResource(it.title) }, tabs.indexOf(current), pick)
                            PanelFor(current, state, actions)
                        }
                    }
                } else {
                    MissNgocTabs(tabs.map { stringResource(it.title) }, tabs.indexOf(current), pick)
                    Column(Modifier.weight(1f)) {
                        if (current == DslTab.Source) SourcePanel(state, editor, actions, controller, onPick) else PanelFor(current, state, actions)
                    }
                }
                if (canTemplate) {
                    CheckboxRow(stringResource(R.string.dsl_with_report), state.withReport, actions.withReport, Modifier.fillMaxWidth())
                }
            }
        }
        if (!state.loading && state.loadError == null && !state.manual) {
            SaveBar(
                text = stringResource(if (state.unsaved) R.string.dsl_unsaved else R.string.dsl_saved_state),
                dirty = state.unsaved,
                onDiscard = null,
                onSave = actions.save,
                saving = state.saving,
                saveLabel = stringResource(R.string.dsl_save),
                saveEnabled = state.canSave,
            )
        }
    }
}

/** "N lỗi" / "Hợp lệ" / "Hợp lệ · N cảnh báo" / "Đang kiểm tra…", and "Chưa lưu". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusTags(state: ExamDslUiState) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        when (val s = state.status) {
            DslStatus.Checking -> StatusTag(stringResource(R.string.dsl_checking), TagTone.Neutral)
            is DslStatus.Errors -> StatusTag(stringResource(R.string.dsl_errors, s.count), TagTone.Red)
            is DslStatus.Warnings -> StatusTag(stringResource(R.string.dsl_valid_warnings, s.count), TagTone.Gold)
            DslStatus.Valid -> StatusTag(stringResource(R.string.dsl_valid), TagTone.Green)
        }
        if (state.unsaved) StatusTag(stringResource(R.string.dsl_unsaved_tag), TagTone.Blue)
    }
}

/** "Soạn bằng AI (Gemini, ChatGPT)…": open from the start when the exam has no keys yet, as the web. */
@Composable
private fun PromptSection(state: ExamDslUiState, actions: ExamDslActions) {
    val colors = MissNgocTheme.colors
    // Open at first for an exam without keys, as the web; not on a short window, where it would push the editor away
    val short = isShortHeight
    var open by rememberSaveable { mutableStateOf(state.keys.isEmpty() && !short) }
    val expanded = stringResource(R.string.state_expanded)
    val collapsed = stringResource(R.string.state_collapsed)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.panel)
            .background(colors.surface)
            .border(1.dp, colors.divider, MissNgocTheme.shapes.panel),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.minTouch)
                .clickable(role = Role.Button) { open = !open }
                .semantics { stateDescription = if (open) expanded else collapsed }
                .padding(horizontal = Dimens.space12, vertical = Dimens.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
        ) {
            Icon(painterResource(R.drawable.ic_spark), null, Modifier.size(Dimens.fieldIcon), tint = colors.primary)
            Text(stringResource(R.string.dsl_ai_section), style = MaterialTheme.typography.bodySmall, color = colors.text, modifier = Modifier.weight(1f), maxLines = if (open) 4 else 1)
            Icon(painterResource(if (open) R.drawable.ic_minus else R.drawable.ic_plus), null, Modifier.size(Dimens.fieldIcon), tint = colors.iconMuted)
        }
        if (open) {
            Column(Modifier.padding(start = Dimens.space12, end = Dimens.space12, bottom = Dimens.space12), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                    SecondaryButton(stringResource(R.string.dsl_copy_prompt), actions.copyPrompt, Modifier.weight(1f), enabled = state.prompt.isNotEmpty(), icon = R.drawable.ic_copy)
                    SecondaryButton(stringResource(R.string.share), actions.sharePrompt, Modifier.weight(1f), enabled = state.prompt.isNotEmpty())
                }
                Text(stringResource(R.string.dsl_ai_hint), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                PromptBox(state.prompt, stringResource(R.string.dsl_prompt_label), Modifier.heightIn(max = if (short) 72.dp else 160.dp))
            }
        }
    }
}

/** The editor and, under it, the problems: tapping one puts the cursor on it. */
@Composable
private fun ColumnScope.SourcePanel(
    state: ExamDslUiState,
    editor: TextFieldValue,
    actions: ExamDslActions,
    controller: CodeEditorController,
    onPick: (DslDiagnostic) -> Unit,
) {
    val colors = MissNgocTheme.colors
    val diagnostics = state.result?.diagnostics.orEmpty()
    val lines = remember(editor.text) { editor.text.split("\n") }
    val marks = remember(diagnostics, lines) {
        diagnosticMarks(diagnostics, lines).mapValues { (_, list) -> list.map { CodeMark(it.from, it.to, it.error) } }
    }
    val highlight = remember(colors) { dslHighlighter(colors) }
    CodeEditor(
        value = editor,
        onValueChange = actions.edit,
        highlight = highlight,
        marks = marks,
        label = stringResource(R.string.dsl_source_label),
        controller = controller,
        modifier = Modifier.weight(1f).fillMaxWidth().testTag("dslEditor"),
    )
    Problems(diagnostics, onPick, Modifier.heightIn(max = 180.dp))
}

/** Token colors as the web's .dsl-t-* classes. */
fun dslHighlighter(colors: MissNgocColors): (String) -> List<AnnotatedString.Range<SpanStyle>> {
    val styles = mapOf(
        TokenKind.Keyword to SpanStyle(color = colors.codeKeyword, fontWeight = FontWeight.Bold),
        TokenKind.Str to SpanStyle(color = colors.codeString),
        TokenKind.Number to SpanStyle(color = colors.codeNumber),
        TokenKind.Letter to SpanStyle(color = colors.codeLetter, fontWeight = FontWeight.Bold),
        TokenKind.Color to SpanStyle(color = colors.codeColor),
        TokenKind.Comment to SpanStyle(color = colors.codeComment, fontStyle = FontStyle.Italic),
        TokenKind.Operator to SpanStyle(color = colors.muted),
    )
    return { text ->
        val out = ArrayList<AnnotatedString.Range<SpanStyle>>()
        var offset = 0
        for (line in text.split("\n")) {
            for (t in tokenize(line)) out += AnnotatedString.Range(styles.getValue(t.kind), offset + t.start, offset + t.end)
            offset += line.length + 1
        }
        out
    }
}

@Composable
private fun Problems(diagnostics: List<DslDiagnostic>, onPick: (DslDiagnostic) -> Unit, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    if (diagnostics.isEmpty()) {
        Text(stringResource(R.string.dsl_no_problems), style = MaterialTheme.typography.bodyMedium, color = colors.success, modifier = Modifier.padding(top = Dimens.space8))
        return
    }
    Column(modifier.fillMaxWidth().padding(top = Dimens.space8).verticalScroll(rememberScrollState())) {
        diagnostics.forEach { d ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.minTouch)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.dsl_go_to_problem)) { onPick(d) }
                    .padding(vertical = Dimens.space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
            ) {
                StatusTag(d.code, if (d.isError) TagTone.Red else TagTone.Gold)
                Text("${d.line}:${d.column}", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                Text(
                    "${d.message} · " + stringResource(R.string.dsl_phase, DSL_PHASE[d.phase] ?: d.phase),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.text,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.PanelFor(tab: DslTab, state: ExamDslUiState, actions: ExamDslActions) {
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = Dimens.space8)) {
        when (tab) {
            DslTab.Source -> Unit
            DslTab.Overview -> OverviewPanel(state.result)
            DslTab.Keys -> KeyGridPanel(state.result)
            DslTab.Simulate -> SimulatePanel(state, actions)
            DslTab.Json -> JsonPanel(state.result?.outputs)
        }
    }
}

@Composable
internal fun PanelHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MissNgocTheme.colors.heading,
        modifier = Modifier.padding(top = Dimens.space12, bottom = Dimens.space4).semantics { heading() },
    )
}

@Composable
fun ExamDslScreen(viewModel: ExamDslViewModel, canTemplate: Boolean, onClose: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val saveFile = rememberFileSaver("text/plain")
    val controller = remember { CodeEditorController() }
    // The text field keeps its own selection; the text itself comes from the view model
    var editor by remember { mutableStateOf(TextFieldValue("")) }
    val source = state.source
    if (source != null && source != editor.text) editor = TextFieldValue(source, TextRange(editor.selection.start.coerceAtMost(source.length)))
    LaunchedEffect(viewModel) { viewModel.events.collect { messenger?.show(it.resolve(context)) } }

    UnsavedGuard(dirty = state.dirty, asking = state.askingLeave, onAsk = viewModel::askLeave, onStay = viewModel::stay, onLeave = { viewModel.stay(); onClose() })
    state.confirm?.let { plan ->
        val shared = stringResource(R.string.dsl_shared_version)
        val notes = plan.notes.map { note ->
            when (note) {
                is SaveNote.Regrade -> stringResource(R.string.dsl_note_regrade, note.count)
                is SaveNote.Removed -> stringResource(R.string.dsl_note_removed, removedLabel(note.codes, shared))
                SaveNote.Report -> stringResource(R.string.dsl_note_report)
            }
        }
        ConfirmDialog(
            title = stringResource(R.string.dsl_confirm_title),
            text = notes.joinToString("\n") { "• $it" },
            confirmLabel = stringResource(R.string.save),
            onConfirm = viewModel::confirmSave,
            onDismiss = viewModel::dismissConfirm,
        )
    }
    ExamDslContent(
        state,
        editor,
        ExamDslActions(
            edit = { value -> editor = value; viewModel.setSource(value.text) },
            withReport = viewModel::setWithReport,
            save = viewModel::save,
            download = { viewModel.export(saveFile) },
            copyPrompt = {
                if (copyText(context, context.getString(R.string.dsl_prompt_label), state.prompt)) {
                    messenger?.show(context.getString(R.string.dsl_prompt_copied))
                }
            },
            sharePrompt = { shareText(context, state.prompt) },
            loadSheets = viewModel::loadSheets,
            simulate = viewModel::runSimulate,
            retry = viewModel::load,
            back = { if (state.dirty) viewModel.askLeave() else onClose() },
        ),
        canTemplate = canTemplate,
        controller = controller,
        onPick = { d ->
            val range = problemSelection(editor.text, d)
            editor = editor.copy(selection = TextRange(range.first, range.last))
            controller.reveal(d.line)
        },
    )
}
