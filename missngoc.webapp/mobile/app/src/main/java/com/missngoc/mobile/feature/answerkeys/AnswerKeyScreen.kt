package com.missngoc.mobile.feature.answerkeys

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import com.missngoc.mobile.core.designsystem.components.AnswerBubbles
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.FieldHint
import com.missngoc.mobile.core.designsystem.components.FilterToggle
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTextButton
import com.missngoc.mobile.core.designsystem.components.SaveBar
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.SelectField
import com.missngoc.mobile.core.designsystem.components.UnsavedGuard
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.util.formatScore

/** What the tab's controls do; one object so the content can be shown in tests without a ViewModel. */
data class AnswerKeyActions(
    val refresh: () -> Unit = {},
    val changeVersion: (String) -> Unit = {},
    val setNewCode: (String) -> Unit = {},
    val askDelete: () -> Unit = {},
    val toggle: (qi: Int, letter: String) -> Unit = { _, _ -> },
    val switchKind: (qi: Int) -> Unit = {},
    val setPart: (qi: Int, pi: Int, value: String) -> Unit = { _, _, _ -> },
    val addPart: (qi: Int) -> Unit = {},
    val removePart: (qi: Int, pi: Int) -> Unit = { _, _ -> },
    val toggleMulti: () -> Unit = {},
    val togglePaste: () -> Unit = {},
    val setPaste: (String) -> Unit = {},
    val applyPaste: () -> Unit = {},
    val save: () -> Unit = {},
    /** "Soạn đáp án bằng AI" (EXAM.AD). */
    val openAi: () -> Unit = {},
    /** "Nhập từ Excel" (EXAM.AD). */
    val openImport: () -> Unit = {},
    /** "Soạn bằng ExamDSL" (EXAM.AD). */
    val openDsl: () -> Unit = {},
)

fun AnswerKeyViewModel.actions(openAi: () -> Unit, openImport: () -> Unit, openDsl: () -> Unit = {}) = AnswerKeyActions(
    refresh = ::reload,
    changeVersion = ::changeVersion,
    setNewCode = ::setNewCode,
    askDelete = ::askDelete,
    toggle = ::toggle,
    switchKind = ::switchKind,
    setPart = ::setPart,
    addPart = ::addPart,
    removePart = ::removePart,
    toggleMulti = ::toggleMulti,
    togglePaste = ::togglePaste,
    setPaste = ::setPaste,
    applyPaste = ::applyPaste,
    save = ::save,
    openAi = openAi,
    openImport = openImport,
    openDsl = openDsl,
)

/**
 * What Đáp án needs while Bài kiểm tra is open, whichever tab is shown: its messages, the confirmations, and Back
 * with unsaved edits ("Rời trang" / "Ở lại"). [onLeave] runs when the screen may close.
 */
@Composable
fun AnswerKeyEffects(viewModel: AnswerKeyViewModel, onLeave: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AnswerKeyEvent.Message -> messenger?.show(event.text.resolve(context), long = event.long)
                AnswerKeyEvent.Leave -> onLeave()
            }
        }
    }
    AnswerKeyDialogs(state, viewModel::confirmVersion, viewModel::dismissVersion, viewModel::confirmDelete, viewModel::dismissDelete)
    UnsavedGuard(dirty = state.guarded, asking = state.askLeave, onAsk = viewModel::requestLeave, onStay = viewModel::stay, onLeave = viewModel::leave)
}

/** "Đổi mã đề" with unsaved edits, and "Xoá đáp án mã đề này?". */
@Composable
fun AnswerKeyDialogs(
    state: AnswerKeyUiState,
    confirmVersion: () -> Unit,
    dismissVersion: () -> Unit,
    confirmDelete: () -> Unit,
    dismissDelete: () -> Unit,
) {
    if (state.askVersion != null) {
        ConfirmDialog(
            title = stringResource(R.string.unsaved_title),
            text = stringResource(R.string.change_version_text),
            confirmLabel = stringResource(R.string.change_version),
            dismissLabel = stringResource(R.string.stay),
            onConfirm = confirmVersion,
            onDismiss = dismissVersion,
            destructive = true,
        )
    }
    if (state.askDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_version_title),
            text = "",
            confirmLabel = stringResource(R.string.delete),
            onConfirm = confirmDelete,
            onDismiss = dismissDelete,
            destructive = true,
        )
    }
}

/** The Đáp án tab (UI-SCREENS.md section 15). */
@Composable
fun AnswerKeyTab(viewModel: AnswerKeyViewModel, openAi: () -> Unit, openImport: () -> Unit, openDsl: () -> Unit = {}) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AnswerKeyContent(state, viewModel.actions(openAi, openImport, openDsl))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnswerKeyContent(state: AnswerKeyUiState, actions: AnswerKeyActions) {
    val exam = state.exam
    val columns = when (LocalWindowSizeClass.current.widthSizeClass) {
        WindowWidthSizeClass.Compact -> 1
        WindowWidthSizeClass.Medium -> 2
        else -> 3
    }
    val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    Column(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = sides.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(Dimens.screenPadding),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space16),
            verticalArrangement = Arrangement.spacedBy(Dimens.space8),
        ) {
            item(key = "head", span = { GridItemSpan(maxLineSpan) }) { Header(state, actions) }
            if (exam == null || state.keys == null || state.grid.isEmpty()) return@LazyVerticalGrid
            state.groups.forEach { g ->
                item(key = "group-${g.start}", span = { GridItemSpan(maxLineSpan) }) { GroupTitle(g) }
                items(g.end - g.start, key = { k -> "q-${g.start + k}" }) { k ->
                    val qi = g.start + k
                    KeyCell(qi, g.paperFrom + k, state.grid[qi], state.options, state.canEdit, actions)
                }
            }
        }
        if (state.canEdit && state.keys != null && exam != null) {
            SaveBar(
                text = if (state.dirty) stringResource(R.string.unsaved_changes) else stringResource(R.string.keys_filled_bar, state.filled, exam.questionCount),
                dirty = state.dirty,
                onDiscard = null,
                onSave = actions.save,
                saving = state.saving,
                saveLabel = stringResource(R.string.save_keys),
                saveEnabled = state.canSave,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(state: AnswerKeyUiState, actions: AnswerKeyActions) {
    val colors = MissNgocTheme.colors
    val exam = state.exam
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space12), modifier = Modifier.padding(bottom = Dimens.space4)) {
        val error = state.error
        if (state.keys == null || exam == null) {
            if (error != null) {
                Banner(stringResource(R.string.load_failed_keys, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.refresh)
            } else {
                LoadingCards(stringResource(R.string.loading_keys), itemHeight = 64.dp, count = 3)
            }
            return@Column
        }
        if (error != null) Banner(stringResource(R.string.refresh_failed_keys), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = actions.refresh)
        val summary = stringResource(R.string.keys_summary, exam.questionCount, state.options.toList().joinToString(", "), formatScore(exam.maxScore)) +
            if (state.canEdit) stringResource(R.string.keys_filled_part, state.filled, exam.questionCount) else ""
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = colors.muted)

        if (showVersionSelector(state.existingCodes, state.canEdit)) {
            val choices = versionOptions(state.existingCodes, state.canEdit).map { v ->
                Choice(v, if (v == NEW_VERSION) stringResource(R.string.version_new) else versionLabel(v))
            }
            SelectField(stringResource(R.string.version_label), choices, state.version, actions.changeVersion, searchable = false)
        }
        if (state.version == NEW_VERSION) {
            LabeledField(
                value = state.newCode,
                onValueChange = actions.setNewCode,
                label = stringResource(R.string.new_code_label),
                hint = stringResource(R.string.new_code_hint),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            )
        }
        if (state.canEdit) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                if (state.canDelete) {
                    SecondaryButton(stringResource(R.string.delete_version), actions.askDelete, enabled = !state.saving, icon = R.drawable.ic_delete)
                }
                SecondaryButton(stringResource(R.string.ai_answer), actions.openAi, icon = R.drawable.ic_spark)
                SecondaryButton(stringResource(R.string.import_excel), actions.openImport, icon = R.drawable.ic_file_excel)
                SecondaryButton(stringResource(R.string.dsl_open), actions.openDsl, icon = R.drawable.ic_code)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
                verticalArrangement = Arrangement.spacedBy(Dimens.space8),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                MissNgocTextButton(stringResource(if (state.showPaste) R.string.paste_hide else R.string.paste_show), actions.togglePaste)
                FilterToggle(stringResource(if (state.multi) R.string.multi_on else R.string.multi_off), state.multi, { actions.toggleMulti() })
            }
            if (state.showPaste) PasteBox(state.paste, actions)
        }
    }
}

@Composable
private fun PasteBox(paste: String, actions: AnswerKeyActions) {
    val label = stringResource(R.string.paste_label)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalAlignment = Alignment.Top) {
            OutlinedTextField(
                value = paste,
                onValueChange = actions.setPaste,
                modifier = Modifier.weight(1f).heightIn(min = Dimens.buttonHeight).semantics { contentDescription = label },
                placeholder = { Text(stringResource(R.string.paste_placeholder), style = MaterialTheme.typography.bodyMedium) },
                textStyle = MaterialTheme.typography.bodyMedium,
                minLines = 1,
                maxLines = 4,
                shape = MissNgocTheme.shapes.field,
                colors = fieldColors(),
            )
            SecondaryButton(stringResource(R.string.paste_fill), actions.applyPaste)
        }
        FieldHint(stringResource(R.string.paste_hint))
    }
}

@Composable
private fun GroupTitle(g: KeyGroup) {
    val part = g.part
    val title = if (part != null) {
        stringResource(
            R.string.group_part, part.name, part.from, part.to,
            stringResource(if (part.kind == CHOICE) R.string.kind_choice else R.string.kind_text), formatScore(part.points),
        )
    } else {
        stringResource(R.string.group_block, g.index, g.start + 1, g.end)
    }
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MissNgocTheme.colors.heading,
        modifier = Modifier.padding(top = Dimens.space8),
    )
}

/** One question: its paper number (red while empty), then the bubbles or the accepted spellings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyCell(qi: Int, paperNo: Int, cell: Cell, options: String, canEdit: Boolean, actions: AnswerKeyActions) {
    val colors = MissNgocTheme.colors
    val filled = isFilled(cell)
    val missing = stringResource(R.string.question_missing, paperNo)
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.question_no, paperNo),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (filled) colors.text else colors.danger,
            modifier = Modifier
                .width(40.dp)
                .padding(top = 14.dp)
                .then(if (filled) Modifier else Modifier.semantics { contentDescription = missing }),
        )
        Column(Modifier.weight(1f)) {
            if (cell.kind == CHOICE) {
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                    AnswerBubbles(paperNo, options.map { it.toString() }, cell.correct, { actions.toggle(qi, it) }, enabled = canEdit)
                    if (canEdit) {
                        val desc = stringResource(R.string.to_text_desc, paperNo)
                        MissNgocTextButton(stringResource(R.string.to_text), { actions.switchKind(qi) }, Modifier.semantics { contentDescription = desc })
                    }
                }
            } else {
                TextAnswers(qi, paperNo, cell, canEdit, actions)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextAnswers(qi: Int, paperNo: Int, cell: Cell, canEdit: Boolean, actions: AnswerKeyActions) {
    val parts = partsOf(cell.text)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
        parts.forEachIndexed { pi, part ->
            val desc = if (pi == 0) stringResource(R.string.text_first_desc, paperNo) else stringResource(R.string.text_other_desc, paperNo, pi)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = part,
                    onValueChange = { actions.setPart(qi, pi, it) },
                    modifier = Modifier.weight(1f).heightIn(min = Dimens.buttonHeight).semantics { contentDescription = desc },
                    readOnly = !canEdit,
                    singleLine = true,
                    placeholder = { Text(stringResource(if (pi == 0) R.string.text_first else R.string.text_other), style = MaterialTheme.typography.bodyMedium) },
                    textStyle = MaterialTheme.typography.bodyMedium,
                    shape = MissNgocTheme.shapes.field,
                    colors = fieldColors(),
                )
                if (pi > 0 && canEdit) {
                    val remove = stringResource(R.string.remove_part_desc, paperNo, pi)
                    IconButton(onClick = { actions.removePart(qi, pi) }) {
                        Icon(painterResource(R.drawable.ic_close), remove, Modifier.size(Dimens.buttonIcon), tint = MissNgocTheme.colors.iconMuted)
                    }
                }
            }
        }
        if (canEdit) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                val add = stringResource(R.string.add_part_desc, paperNo)
                val back = stringResource(R.string.to_choice_desc, paperNo)
                MissNgocTextButton(stringResource(R.string.add_part), { actions.addPart(qi) }, Modifier.semantics { contentDescription = add })
                MissNgocTextButton(stringResource(R.string.to_choice), { actions.switchKind(qi) }, Modifier.semantics { contentDescription = back })
            }
        }
    }
}

@Composable
private fun fieldColors() = MissNgocTheme.colors.let { colors ->
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedContainerColor = colors.surface,
        unfocusedContainerColor = colors.surface,
        cursorColor = colors.primary,
        focusedBorderColor = colors.primary,
        unfocusedBorderColor = colors.iconMuted,
        focusedPlaceholderColor = colors.muted,
        unfocusedPlaceholderColor = colors.muted,
    )
}
