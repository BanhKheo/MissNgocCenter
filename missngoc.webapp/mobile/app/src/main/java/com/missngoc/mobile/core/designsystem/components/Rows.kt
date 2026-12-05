package com.missngoc.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/**
 * A student of Chụp bài or Bài làm: done icon, name over code (" · N trang" above 1), and [trailing] (score, tag) on
 * the right; at font scale 1.5 or more the trailing part moves under the name. [menu] follows on Bài làm. With
 * [onClick] null the row is not a button.
 */
@Composable
fun StudentRow(
    name: String,
    code: String,
    pages: Int,
    done: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    error: String? = null,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
    menu: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val colors = MissNgocTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val large = LocalDensity.current.fontScale >= 1.5f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(MissNgocTheme.shapes.field)
            .background(if (pressed) colors.pressed else colors.surface)
            .border(1.dp, if (pressed) colors.primary else colors.border, MissNgocTheme.shapes.field)
            .then(
                if (onClick != null) Modifier.clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
                else Modifier
            )
            .semantics(mergeDescendants = true) { }
            .padding(start = Dimens.space16, end = if (menu != null) Dimens.space4 else Dimens.space16, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space12),
    ) {
        Icon(
            painterResource(if (done) R.drawable.ic_check_circle_filled else R.drawable.ic_camera),
            contentDescription = null,
            tint = if (done) colors.successBright else colors.iconMuted,
            modifier = Modifier.size(Dimens.rowIcon),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = colors.heading, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sub = if (pages > 1) "$code · $pages trang" else code
            Text(sub, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            if (!error.isNullOrBlank()) {
                Text(error, style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            extra?.invoke(this)
            if (large) Column(Modifier.padding(top = Dimens.space4), verticalArrangement = Arrangement.spacedBy(Dimens.space4)) { trailing() }
        }
        if (!large) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Dimens.space4)) { trailing() }
        }
        menu?.invoke()
    }
}

/** Scrollable tabs: 14sp 600, selected `primary` with a 2dp line. */
@Composable
fun MissNgocTabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    ScrollableTabRow(
        selectedTabIndex = selected,
        modifier = modifier.fillMaxWidth(),
        containerColor = colors.surface,
        contentColor = colors.primary,
        edgePadding = Dimens.space8,
        indicator = { positions ->
            if (selected < positions.size) {
                TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(positions[selected]), height = 2.dp, color = colors.primary)
            }
        },
        divider = { androidx.compose.material3.HorizontalDivider(thickness = 1.dp, color = colors.divider) },
    ) {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = index == selected,
                onClick = { onSelect(index) },
                selectedContentColor = colors.primary,
                unselectedContentColor = colors.muted,
                modifier = Modifier.heightIn(min = Dimens.minTouch),
                text = { Text(title, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1) },
            )
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun RowsPreview() = MissNgocTheme {
    Column(Modifier.padding(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        MissNgocTabs(listOf("Bài làm (18/28)", "Đáp án", "Thống kê câu sai"), 0, {})
        StudentRow("Nguyễn Văn An", "HS001", pages = 2, done = true, onClick = {}) { SubmissionStatusTag("GRADED") }
        StudentRow("Trần Thị Bình", "HS002", pages = 0, done = false, onClick = {}) { SubmissionStatusTag("NO_IMAGE") }
    }
}
