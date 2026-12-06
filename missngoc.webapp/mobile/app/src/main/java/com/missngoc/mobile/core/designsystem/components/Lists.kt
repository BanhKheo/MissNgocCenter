package com.missngoc.mobile.core.designsystem.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.Motion
import com.missngoc.mobile.core.designsystem.theme.animationsEnabled

/**
 * Classes and exams: title, a muted meta line, tags. The whole card is the button. Pressed: `pressed` fill and a
 * `primary` border. [dimmed] for archived items.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListCard(
    title: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    meta: String? = null,
    dimmed: Boolean = false,
    /** A 48dp menu button at the top right, for cards with actions ("Lưu trữ lớp", "Sửa bài kiểm tra"). */
    menu: (@Composable () -> Unit)? = null,
    tags: (@Composable FlowRowScope.() -> Unit)? = null,
) {
    val colors = MissNgocTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.listRowHeight)
            .alpha(if (dimmed) 0.6f else 1f)
            .clip(MissNgocTheme.shapes.card)
            .background(if (pressed) colors.pressed else colors.surface)
            .border(1.dp, if (pressed) colors.primary else colors.divider, MissNgocTheme.shapes.card)
            .then(
                if (onClick != null) Modifier.clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
                else Modifier
            )
            .semantics(mergeDescendants = true) { }
            .padding(start = Dimens.space16, end = if (menu != null) Dimens.space4 else Dimens.space16, top = 14.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.space4),
    ) {
        if (menu == null) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.heading)
        } else {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.Top) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.heading, modifier = Modifier.weight(1f).padding(top = 12.dp))
                menu()
            }
        }
        if (meta != null) Text(meta, style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.padding(end = if (menu != null) Dimens.space12 else 0.dp))
        if (tags != null) {
            FlowRow(
                Modifier.padding(top = Dimens.space4),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space6),
                verticalArrangement = Arrangement.spacedBy(Dimens.space6),
                content = tags,
            )
        }
    }
}

/** Four skeletons of the real item's height while a list loads for the first time. One label for TalkBack. */
@Composable
fun LoadingCards(label: String, modifier: Modifier = Modifier, itemHeight: Dp = 88.dp, count: Int = 4) {
    val colors = MissNgocTheme.colors
    val pulse = if (animationsEnabled()) {
        val transition = rememberInfiniteTransition(label = "skeleton")
        transition.animateFloat(1f, 0.5f, infiniteRepeatable(tween(Motion.SKELETON_MS), RepeatMode.Reverse), label = "alpha").value
    } else 1f
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
    ) {
        repeat(count) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .alpha(pulse)
                    .clip(MissNgocTheme.shapes.card)
                    .background(colors.surface)
                    .border(1.dp, colors.divider, MissNgocTheme.shapes.card)
                    .padding(horizontal = Dimens.space16, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.space8),
            ) {
                Box(Modifier.fillMaxWidth(0.55f).height(16.dp).clip(MissNgocTheme.shapes.small).background(colors.tableHead))
                Box(Modifier.fillMaxWidth(0.8f).height(12.dp).clip(MissNgocTheme.shapes.small).background(colors.tableHead))
            }
        }
    }
}

enum class StatTone { Plain, Good, Warn }

/** Label over a big number. Reads as one item: "Cần duyệt, 2". */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, tone: StatTone = StatTone.Plain) {
    val colors = MissNgocTheme.colors
    Column(
        modifier
            .widthIn(min = 100.dp)
            .clip(MissNgocTheme.shapes.card)
            .background(colors.surface)
            .border(BorderStroke(1.dp, colors.border), MissNgocTheme.shapes.card)
            .clearAndSetSemantics { contentDescription = "$label, $value" }
            .padding(14.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            color = when (tone) {
                StatTone.Plain -> colors.heading
                StatTone.Good -> colors.success
                StatTone.Warn -> colors.warning
            },
        )
    }
}

/** Tiles in one row that scrolls sideways ([scroll], compact width), or wrapped rows that share the width. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatTileRow(modifier: Modifier = Modifier, scroll: Boolean = false, content: @Composable () -> Unit) {
    if (scroll) {
        Row(
            modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space12),
        ) { content() }
    } else {
        FlowRow(
            modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space12),
            verticalArrangement = Arrangement.spacedBy(Dimens.space12),
        ) { content() }
    }
}

/** Pull to refresh around a list or page. A failed refresh keeps what is on screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshBox(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier, content = content)
}

@Preview(widthDp = 360)
@Composable
private fun ListCardPreview() = MissNgocTheme {
    Column(Modifier.padding(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        ListCard("Lớp 6A", {}, meta = "L6A · Nguyễn Thị Lan\nT3 + T5 (18h00-19h30)") {
            StatusTag("Đang hoạt động", TagTone.Green)
            StatusTag("28 học sinh", TagTone.Neutral)
        }
        StatTileRow(scroll = true) {
            StatTile("Có ảnh", "18/28")
            StatTile("Cần duyệt", "3", tone = StatTone.Warn)
            StatTile("Đã chấm", "12", tone = StatTone.Good)
        }
        LoadingCards("Đang tải", count = 2)
        Box(Modifier.width(1.dp))
    }
}
