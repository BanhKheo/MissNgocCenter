package com.missngoc.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.tooling.preview.Preview
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/**
 * Grid paper: `bg` with 24dp squares of 1px `grid` lines, behind every screen. It does not scroll, so lists move
 * over still paper. Decorative, so TalkBack ignores it.
 */
@Composable
fun GridPaper(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val colors = MissNgocTheme.colors
    Box(
        modifier = modifier
            .background(colors.bg)
            .drawWithCache {
                val step = Dimens.gridStep.toPx()
                onDrawBehind {
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(colors.grid, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += step
                    }
                    var y = 0f
                    while (y <= size.height) {
                        drawLine(colors.grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += step
                    }
                }
            },
        content = content,
    )
}

/**
 * Solid `ink` block with one tight corner. Content color is `inkText`. One per screen at most; its main action is an
 * [AccentButton].
 */
@Composable
fun InkBlock(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(
        start = Dimens.inkSides, top = Dimens.inkTop, end = Dimens.inkSides, bottom = Dimens.inkBottom,
    ),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MissNgocTheme.colors
    CompositionLocalProvider(LocalContentColor provides colors.inkText) {
        Column(
            modifier = modifier
                .clip(MissNgocTheme.shapes.ink)
                .background(colors.ink)
                .padding(contentPadding),
            content = content,
        )
    }
}

@Preview(widthDp = 320, heightDp = 200)
@Composable
private fun GridPaperPreview() = MissNgocTheme {
    GridPaper(Modifier.fillMaxSize()) {
        InkBlock(Modifier.padding(Dimens.space16)) { Text("Xin chào, Nguyễn Lan") }
    }
}
