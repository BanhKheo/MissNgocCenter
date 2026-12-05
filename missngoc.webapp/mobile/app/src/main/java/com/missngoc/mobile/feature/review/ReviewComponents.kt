package com.missngoc.mobile.feature.review

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.AnswerDto

/** Words of a mark status (MARK_STATUS_LABEL). */
@Composable
fun markLabel(status: String): String = stringResource(
    when (status) {
        MarkStatus.BLANK -> R.string.mark_blank
        MarkStatus.MULTIPLE -> R.string.mark_multiple
        MarkStatus.UNCLEAR -> R.string.mark_unclear
        else -> R.string.mark_clear
    }
)

/**
 * One question (UI-COMPONENTS.md `AnswerCell`): "Câu N" with a right or wrong icon, the answer, "Đúng: X" when
 * wrong, the status line and "đã duyệt". Minimum 64 × 52dp; uncertain cells in `uncertainBg` with an icon. Read
 * as one item; a button when the account may correct it.
 */
@Composable
fun AnswerCell(look: CellLook, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    val shape = MissNgocTheme.shapes.small
    val status = look.status?.let { markLabel(it) }
    val qText = stringResource(R.string.question_n, look.q)
    val markText = when (look.mark) {
        Mark.Right -> stringResource(R.string.cell_right)
        Mark.Wrong -> stringResource(R.string.cell_wrong)
        Mark.None -> null
    }
    val correctText = look.correct?.let { stringResource(R.string.correct_answer, it) + if (look.moreAccepted) " …" else "" }
    val reviewedText = if (look.reviewed) stringResource(R.string.reviewed_suffix) else ""
    val description = listOfNotNull(qText, look.answer, markText, correctText, status?.let { it + reviewedText }).joinToString(", ")
    Column(
        modifier
            .heightIn(min = 52.dp)
            .widthIn(min = 64.dp)
            .background(if (look.uncertain) colors.uncertainBg else colors.surface, shape)
            .border(1.dp, if (look.uncertain) colors.uncertainBorder else colors.border, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = description
                if (onClick != null) role = Role.Button
            }
            .padding(horizontal = 2.dp, vertical = Dimens.space4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(qText, style = MaterialTheme.typography.labelSmall, color = colors.muted)
            when (look.mark) {
                Mark.Right -> Icon(painterResource(R.drawable.ic_check), null, Modifier.size(12.dp), tint = colors.success)
                Mark.Wrong -> Icon(painterResource(R.drawable.ic_close), null, Modifier.size(12.dp), tint = colors.danger)
                Mark.None -> Unit
            }
        }
        Text(
            look.answer,
            style = if (look.text) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = when (look.mark) {
                Mark.Right -> colors.success
                Mark.Wrong -> colors.danger
                Mark.None -> colors.text
            },
        )
        correctText?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = colors.success, textAlign = TextAlign.Center)
        }
        if (status != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (look.uncertain) Icon(painterResource(R.drawable.ic_exclamation_circle_filled), null, Modifier.size(11.dp), tint = colors.warning)
                Text(status + reviewedText, style = MaterialTheme.typography.labelSmall, color = colors.muted, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * The correction sheet (the web's popover): title "Câu 7: AI đọc B (Không chắc) · Đáp án: C", then large choice
 * buttons plus "–", or "Chữ học sinh viết" with "Lưu" for a text question. One tap saves and closes.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AnswerSheet(
    answer: AnswerDto,
    options: List<String>,
    draft: String,
    onDraft: (String) -> Unit,
    onChoose: (String?) -> Unit,
    onSaveText: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MissNgocTheme.colors
    val labels = listOf(MarkStatus.CLEAR, MarkStatus.BLANK, MarkStatus.MULTIPLE, MarkStatus.UNCLEAR).associateWith { markLabel(it) }
    val labelOf: (String) -> String = { s -> labels[s] ?: s }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = colors.surface) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 560.dp).padding(horizontal = Dimens.screenPadding).padding(bottom = Dimens.space24)
                .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(Dimens.space16),
        ) {
            Text(
                sheetTitle(answer, labelOf),
                style = MaterialTheme.typography.titleMedium,
                color = colors.heading,
                modifier = Modifier.semantics { heading() },
            )
            if (answer.kind == TEXT_KIND) {
                LabeledField(
                    value = draft,
                    onValueChange = onDraft,
                    label = stringResource(R.string.student_text),
                    hint = stringResource(R.string.student_text_hint),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSaveText() }),
                )
                PrimaryButton(stringResource(R.string.save), onSaveText, Modifier.fillMaxWidth())
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                    (options + "–").forEach { option ->
                        val value = option.takeIf { it != "–" }
                        val selected = answer.finalChoice == value
                        val label = if (value == null) stringResource(R.string.no_answer) else option
                        val choose = { onChoose(value) }
                        val buttonModifier = Modifier.size(64.dp).semantics { this.selected = selected; contentDescription = label }
                        if (selected) PrimaryButton(option, choose, buttonModifier) else SecondaryButton(option, choose, buttonModifier)
                    }
                }
            }
        }
    }
}
