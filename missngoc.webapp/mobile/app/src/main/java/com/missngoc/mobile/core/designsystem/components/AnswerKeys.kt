package com.missngoc.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/**
 * The letters of one question of an answer key (web: `.key-bubble`): circles of 30dp inside 48dp targets, 1.5dp
 * `iconMuted` outline; chosen: `primary` fill with an `onPrimary` letter. Read-only keeps the fill at full strength.
 * Each reads "Câu 7, đáp án B" with "Đã chọn" / "Chưa chọn".
 */
@Composable
fun AnswerBubbles(
    question: Int,
    options: List<String>,
    selected: List<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MissNgocTheme.colors
    Row(modifier) {
        options.forEach { letter ->
            val on = letter in selected
            val description = stringResource(R.string.bubble_desc, question, letter)
            val state = stringResource(if (on) R.string.state_chosen else R.string.state_not_chosen)
            Box(
                Modifier
                    .size(Dimens.minTouch)
                    .semantics {
                        contentDescription = description
                        stateDescription = state
                    }
                    .toggleable(value = on, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle(letter) }),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(BUBBLE)
                        .clip(CircleShape)
                        .background(if (on) colors.primary else colors.surface)
                        .border(1.5.dp, if (on) colors.primary else colors.iconMuted, CircleShape)
                        .clearAndSetSemantics { },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        letter,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (on) colors.onPrimary else colors.text,
                    )
                }
            }
        }
    }
}

private val BUBBLE = 30.dp

/** A bordered panel with a title (the web's small `Card`): "File cần đúng định dạng sau", "Dò lại với đáp án giấy…". */
@Composable
fun TitledPanel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MissNgocTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.panel)
            .background(colors.surface)
            .border(1.dp, colors.divider, MissNgocTheme.shapes.panel)
            .padding(Dimens.space16),
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = colors.heading)
        content()
    }
}

@Preview(widthDp = 360)
@Composable
private fun AnswerBubblesPreview() = MissNgocTheme {
    Column(Modifier.padding(Dimens.space16)) {
        AnswerBubbles(7, listOf("A", "B", "C", "D"), listOf("B"), {})
        AnswerBubbles(8, listOf("A", "B", "C", "D"), listOf("A", "C"), {}, enabled = false)
    }
}
