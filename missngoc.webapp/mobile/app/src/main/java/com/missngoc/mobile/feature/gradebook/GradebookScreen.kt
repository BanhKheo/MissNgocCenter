package com.missngoc.mobile.feature.gradebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.CodeChip
import com.missngoc.mobile.core.designsystem.components.CodeChips
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.DangerTextButton
import com.missngoc.mobile.core.designsystem.components.DateField
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.FieldHint
import com.missngoc.mobile.core.designsystem.components.FrozenTable
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MenuAction
import com.missngoc.mobile.core.designsystem.components.MissNgocTextButton
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.MonthField
import com.missngoc.mobile.core.designsystem.components.OverflowMenu
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.SegmentedChoice
import com.missngoc.mobile.core.designsystem.components.TableCell
import com.missngoc.mobile.core.designsystem.components.TableCellMinWidth
import com.missngoc.mobile.core.designsystem.components.TableColumn
import com.missngoc.mobile.core.designsystem.components.TableHeader
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.serverColor
import com.missngoc.mobile.data.remote.GbColumnDto
import com.missngoc.mobile.data.remote.GbRowDto
import com.missngoc.mobile.data.remote.GradebookDto
import com.missngoc.mobile.feature.common.rememberFileSaver
import com.missngoc.mobile.util.formatScore

/** Where Sổ điểm leads; the navigation decides the routes. */
data class GradebookLinks(
    val back: () -> Unit = {},
    val openReview: (examId: String, submissionId: String) -> Unit = { _, _ -> },
    val openExam: (String) -> Unit = {},
    /** "Thêm cột điểm": the exam form for a manual exam, starting on [date] when given. */
    val addExam: (date: String?) -> Unit = {},
)

/** What the screen's controls do; one object so the content can be shown in tests without a ViewModel. */
data class GradebookActions(
    val refresh: () -> Unit = {},
    val setMonthMode: (Boolean) -> Unit = {},
    val setMonth: (String) -> Unit = {},
    val tapCell: (rowKey: String, colKey: String) -> Unit = { _, _ -> },
    val fillUnrecorded: (colKey: String) -> Unit = {},
    val askDeleteSession: (colKey: String) -> Unit = {},
    val openColumn: (colKey: String) -> Unit = {},
    val addSession: () -> Unit = {},
    val addExam: () -> Unit = {},
    val export: () -> Unit = {},
)

@Composable
fun GradebookScreen(viewModel: GradebookViewModel, links: GradebookLinks) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    val save = rememberFileSaver()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is GradebookEvent.Message -> messenger?.show(event.text.resolve(context))
                is GradebookEvent.OpenReview -> links.openReview(event.examId, event.submissionId)
                is GradebookEvent.OpenExam -> links.openExam(event.examId)
                is GradebookEvent.AddExam -> links.addExam(event.date)
                is GradebookEvent.Exported -> save(event.file)
            }
        }
    }
    GradebookContent(
        state = state,
        onBack = links.back,
        actions = GradebookActions(
            refresh = viewModel::refresh,
            setMonthMode = viewModel::setMonthMode,
            setMonth = viewModel::setMonth,
            tapCell = viewModel::tapCell,
            fillUnrecorded = viewModel::fillUnrecorded,
            askDeleteSession = viewModel::askDeleteSession,
            openColumn = viewModel::openColumn,
            addSession = viewModel::openAddSession,
            addExam = viewModel::addExam,
            export = viewModel::export,
        ),
    )

    if (state.sheet != null) {
        CellSheet(
            state,
            SheetActions(
                close = viewModel::closeSheet,
                move = viewModel::moveSheet,
                pickCode = viewModel::pickCode,
                setScore = viewModel::setScoreText,
                step = viewModel::stepScoreBy,
                save = viewModel::saveScore,
                absent = viewModel::markAbsent,
                clear = viewModel::clearScore,
            ),
        )
    }
    state.confirmDelete?.let { col ->
        ConfirmDialog(
            title = stringResource(R.string.delete_session_title, col.title, col.subtitle.orEmpty()),
            text = stringResource(R.string.delete_session_text),
            confirmLabel = stringResource(R.string.delete_session_confirm),
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete,
            destructive = true,
        )
    }
    state.sessionDraft?.let { draft ->
        AddSessionDialog(draft, state.addingSession, viewModel::setDraftDate, viewModel::setDraftNote, viewModel::addSession, viewModel::dismissAddSession)
    }
}

@Composable
fun GradebookContent(state: GradebookUiState, onBack: () -> Unit, actions: GradebookActions) {
    val g = state.gradebook
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(
            title = g?.title ?: stringResource(R.string.title_gradebook),
            subtitle = g?.subtitle?.takeIf { it.isNotEmpty() },
            onBack = onBack,
            actions = {
                OverflowMenu(
                    stringResource(R.string.gradebook_actions),
                    buildList {
                        if (state.canEdit) add(MenuAction(stringResource(R.string.add_session), R.drawable.ic_calendar, onClick = actions.addSession))
                        if (state.canAddExam) add(MenuAction(stringResource(R.string.add_score_column), R.drawable.ic_plus, onClick = actions.addExam))
                        add(MenuAction(stringResource(R.string.export_excel), R.drawable.ic_download, enabled = g != null && !state.exporting, onClick = actions.export))
                    },
                )
            },
        )
        val busy = state.exporting || (state.loading && g != null && !state.refreshing)
        if (busy) {
            val label = if (state.exporting) stringResource(R.string.exporting_excel) else stringResource(R.string.loading_gradebook)
            LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = label }, color = MissNgocTheme.colors.primary)
        }
        RefreshBox(state.refreshing, actions.refresh, Modifier.fillMaxSize()) {
            val top = @Composable {
                Column(Modifier.padding(Dimens.screenPadding), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
                    PeriodRow(state, actions)
                    LoadStatus(state, actions.refresh)
                    if (g != null && g.rows.isEmpty()) EmptyState(stringResource(R.string.gradebook_empty))
                }
            }
            if (g == null) {
                Column(Modifier.fillMaxSize()) { top() }
            } else {
                Table(g, state.canEdit, actions, top)
            }
        }
    }
}

@Composable
private fun PeriodRow(state: GradebookUiState, actions: GradebookActions) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        SegmentedChoice(
            listOf(Choice(false, stringResource(R.string.period_all)), Choice(true, stringResource(R.string.period_month))),
            state.monthMode,
            actions.setMonthMode,
        )
        if (state.monthMode) {
            MonthField(stringResource(R.string.month_label), state.month, actions.setMonth, Modifier.widthIn(max = 160.dp))
        }
    }
}

@Composable
private fun LoadStatus(state: GradebookUiState, onRetry: () -> Unit) {
    val error = state.error
    when {
        error != null && state.gradebook == null ->
            Banner(stringResource(R.string.load_failed_gradebook, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = onRetry)
        error != null -> Banner(stringResource(R.string.refresh_failed_gradebook), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = onRetry)
        state.gradebook == null -> LoadingCards(stringResource(R.string.loading_gradebook))
    }
}

/** Web widths are `max(width × 9, 56)` px; the name column is 140dp on a phone so the table has room. */
private fun columnWidth(col: GbColumnDto, compact: Boolean): Dp = when (col.kind) {
    GbKind.FULL_NAME -> if (compact) 140.dp else 180.dp
    else -> maxOf(TableCellMinWidth, (col.width * 8).dp)
}

@Composable
private fun Table(g: GradebookDto, canEdit: Boolean, actions: GradebookActions, top: @Composable () -> Unit) {
    val compact = isCompactWidth
    val byKey = remember(g) { g.columns.associateBy { it.key } }
    // Phone: only Họ tên stays; wider: everything up to Họ tên (STT, Mã HS), as the web's fixed columns
    val nameAt = g.columns.indexOfFirst { it.kind == GbKind.FULL_NAME }
    val frozenCols = when {
        nameAt < 0 -> emptyList()
        compact -> listOf(g.columns[nameAt])
        else -> g.columns.take(nameAt + 1)
    }
    val frozenKeys = frozenCols.map { it.key }.toSet()
    FrozenTable(
        rows = g.rows,
        rowKey = { it.key },
        frozen = frozenCols.map { TableColumn(it.key, columnWidth(it, compact)) },
        scrolling = g.columns.filter { it.key !in frozenKeys }.map { TableColumn(it.key, columnWidth(it, compact)) },
        header = { tc -> byKey[tc.key]?.let { HeaderCell(it, g, canEdit, actions) } },
        cell = { row, tc -> byKey[tc.key]?.let { BodyCell(row, it, canEdit, actions) } },
        top = top,
        bottom = { Legend(g, canEdit) },
    )
}

@Composable
private fun HeaderCell(col: GbColumnDto, g: GradebookDto, canEdit: Boolean, actions: GradebookActions) {
    val fill = serverColor(col.header?.fill)
    val font = serverColor(col.header?.font)
    when {
        col.kind == GbKind.ATTENDANCE && canEdit -> SessionHeader(col, g, actions)
        col.kind == GbKind.SCORE -> TableHeader(
            col.title,
            subtitle = col.subtitle,
            fill = fill,
            font = font,
            description = stringResource(R.string.open_exam_column, col.title, formatScore(col.maxScore ?: 10.0), formatScore(col.weight ?: 1.0)),
            onClick = { actions.openColumn(col.key) },
        )
        else -> TableHeader(col.title, subtitle = col.subtitle, fill = fill, font = font)
    }
}

/** Session header menu: "Học sinh chưa điểm danh: {code}" and "Xoá buổi học". */
@Composable
private fun SessionHeader(col: GbColumnDto, g: GradebookDto, actions: GradebookActions) {
    var open by remember { mutableStateOf(false) }
    val colors = MissNgocTheme.colors
    val present = presentCode(g)
    Box {
        TableHeader(
            col.title,
            subtitle = col.subtitle,
            fill = serverColor(col.header?.fill),
            font = serverColor(col.header?.font),
            description = stringResource(R.string.session_column_actions, listOfNotNull(col.title, col.subtitle).joinToString(" ")),
            trailing = { Icon(painterResource(R.drawable.ic_down), null, Modifier.padding(start = 2.dp).size(10.dp), tint = serverColor(col.header?.font) ?: colors.iconMuted) },
            onClick = { open = true },
        )
        DropdownMenu(open, { open = false }, containerColor = colors.surface, shape = MissNgocTheme.shapes.panel) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.fill_unrecorded, present.orEmpty()), style = MaterialTheme.typography.bodyMedium) },
                onClick = {
                    open = false
                    actions.fillUnrecorded(col.key)
                },
                enabled = present != null,
                leadingIcon = { Icon(painterResource(R.drawable.ic_team), null, Modifier.size(Dimens.buttonIcon)) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete_session_menu), style = MaterialTheme.typography.bodyMedium, color = colors.danger) },
                onClick = {
                    open = false
                    actions.askDeleteSession(col.key)
                },
                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null, Modifier.size(Dimens.buttonIcon), tint = colors.danger) },
            )
        }
    }
}

@Composable
private fun BodyCell(row: GbRowDto, col: GbColumnDto, canEdit: Boolean, actions: GradebookActions) {
    val cell = row.cells[col.key]
    val style = cell?.style
    val name = studentName(row)
    if (col.kind == GbKind.FULL_NAME) {
        val left = stringResource(R.string.left_class)
        TableCell(
            text = name,
            description = if (row.inClass) name else "$name, $left",
            fill = serverColor(style?.fill),
            font = serverColor(style?.font),
            bold = style?.bold == true,
            alignStart = true,
            secondLine = if (row.inClass) null else left,
        )
        return
    }
    val tappable = isEditable(col, row, canEdit) || opensReview(col, cell)
    TableCell(
        text = cellShown(col, cell),
        description = cellDescription(name, col, cell),
        fill = serverColor(style?.fill),
        font = serverColor(style?.font),
        bold = style?.bold == true,
        alignStart = col.kind == "studentCode",
        onClick = if (tappable) ({ actions.tapCell(row.key, col.key) }) else null,
    )
}

@Composable
private fun Legend(g: GradebookDto, canEdit: Boolean) {
    val att = g.attendanceCodes.joinToString(", ") { "${it.code} = ${it.label}" }
    val hw = g.homeworkCodes.joinToString(", ") { "${it.code} = ${it.label}" }
    val text = stringResource(R.string.gradebook_legend, att, hw, cellText(g.lowScore.below)) +
        if (canEdit) " " + stringResource(R.string.gradebook_legend_edit) else ""
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MissNgocTheme.colors.muted,
        modifier = Modifier.padding(horizontal = Dimens.screenPadding, vertical = Dimens.space12),
    )
}

// ───── Sheet of one cell ─────

data class SheetActions(
    val close: () -> Unit = {},
    val move: (Int) -> Unit = {},
    val pickCode: (String?) -> Unit = {},
    val setScore: (String) -> Unit = {},
    val step: (Double) -> Unit = {},
    val save: () -> Unit = {},
    val absent: () -> Unit = {},
    val clear: () -> Unit = {},
)

/**
 * "{student} · {column}": code buttons and "Xoá", or a score with "Lưu", "Vắng", "Xoá điểm". It stays open after a
 * change; the arrows go to the previous or next student, so a whole column is filled without closing it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CellSheet(state: GradebookUiState, actions: SheetActions) {
    val g = state.gradebook ?: return
    val col = state.sheetColumn ?: return
    val row = state.sheetRow ?: return
    val colors = MissNgocTheme.colors
    val title = "${studentName(row)} · ${columnName(col)}"
    ModalBottomSheet(
        onDismissRequest = actions.close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        scrimColor = colors.scrim,
    ) {
        Column(
            Modifier.navigationBarsPadding().imePadding().padding(start = Dimens.space16, end = Dimens.space16, bottom = Dimens.space16),
            verticalArrangement = Arrangement.spacedBy(Dimens.space12),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { actions.move(-1) }, enabled = state.previousRow != null) {
                    Icon(painterResource(R.drawable.ic_left), stringResource(R.string.previous_student), Modifier.size(Dimens.barIcon))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.heading,
                    modifier = Modifier.weight(1f).semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                )
                IconButton(onClick = { actions.move(1) }, enabled = state.nextRow != null) {
                    Icon(painterResource(R.drawable.ic_right), stringResource(R.string.following_student), Modifier.size(Dimens.barIcon))
                }
            }
            val cell = row.cells[col.key]
            if (col.isCodes) {
                val codes = if (col.kind == GbKind.ATTENDANCE) {
                    g.attendanceCodes.map { CodeChip(it.code, it.label, serverColor(it.fill), serverColor(it.font)) }
                } else {
                    g.homeworkCodes.map { CodeChip(it.code, it.label, serverColor(it.fill), serverColor(it.font)) }
                }
                val value = cellText(cell?.value).ifEmpty { null }
                CodeChips(title, codes, value, { actions.pickCode(it) })
                if (value != null) DangerTextButton(stringResource(R.string.clear_code), { actions.pickCode(null) }, icon = R.drawable.ic_delete)
            } else {
                ScoreEditor(state.scoreText, col.maxScore ?: 10.0, actions)
            }
        }
    }
}

@Composable
private fun ScoreEditor(text: String, max: Double, actions: SheetActions) {
    val maxText = formatScore(max)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        IconButton(onClick = { actions.step(-SCORE_STEP) }) {
            Icon(painterResource(R.drawable.ic_minus), stringResource(R.string.score_minus), Modifier.size(Dimens.barIcon))
        }
        LabeledField(
            value = text,
            onValueChange = actions.setScore,
            label = stringResource(R.string.score_label, maxText),
            modifier = Modifier.weight(1f),
            hint = stringResource(R.string.score_placeholder, maxText),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { actions.save() }),
        )
        IconButton(onClick = { actions.step(SCORE_STEP) }) {
            Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.score_plus), Modifier.size(Dimens.barIcon))
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        PrimaryButton(stringResource(R.string.save), actions.save, Modifier.weight(1f), icon = R.drawable.ic_save)
        SecondaryButton(stringResource(R.string.absent), actions.absent)
        DangerTextButton(stringResource(R.string.clear_score), actions.clear)
    }
}

/** "Thêm buổi học": Ngày học (required, today) and Ghi chú (up to 200 characters). */
@Composable
private fun AddSessionDialog(
    draft: SessionDraft,
    saving: Boolean,
    onDate: (String?) -> Unit,
    onNote: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_session), style = MaterialTheme.typography.titleMedium, color = MissNgocTheme.colors.heading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
                    Text(stringResource(R.string.session_date), style = MaterialTheme.typography.bodyMedium, color = MissNgocTheme.colors.text)
                    DateField(stringResource(R.string.session_date), draft.date, onDate)
                    FieldHint(stringResource(R.string.session_date_hint))
                }
                LabeledField(
                    value = draft.note,
                    onValueChange = onNote,
                    label = stringResource(R.string.session_note),
                    hint = stringResource(R.string.session_note_placeholder),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave() }),
                )
            }
        },
        confirmButton = { MissNgocTextButton(stringResource(R.string.add), onSave, enabled = !saving) },
        dismissButton = { MissNgocTextButton(stringResource(R.string.cancel), onDismiss) },
        shape = MissNgocTheme.shapes.panel,
        containerColor = MissNgocTheme.colors.surface,
    )
}
