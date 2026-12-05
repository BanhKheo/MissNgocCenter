package com.missngoc.mobile.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.Motion
import com.missngoc.mobile.core.designsystem.theme.animationsEnabled
import com.missngoc.mobile.core.util.filledBubbles
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Progress as answer bubbles. Always next to the same numbers as text, so TalkBack skips it. On ink: 14dp bubbles,
 * yellow fill, in rows of 15 that wrap to the width; on paper: 12dp, blue fill.
 */
@Composable
fun BubbleMeter(value: Int, total: Int, modifier: Modifier = Modifier, count: Int = 10, onInk: Boolean = false) {
    val colors = MissNgocTheme.colors
    val size = if (onInk) 14.dp else 12.dp
    val gap = if (onInk) 6.dp else 4.dp
    val filled = filledBubbles(value, total, count)
    val fillColor = if (onInk) colors.accent else colors.primary
    val emptyColor = if (onInk) colors.inkMuted else colors.iconMuted
    val animate = animationsEnabled()
    val progress = remember { Animatable(filled.toFloat()) }
    LaunchedEffect(filled) {
        if (!animate || filled < progress.value) progress.snapTo(filled.toFloat())
        else progress.animateTo(filled.toFloat(), tween(Motion.BUBBLE_MS + (filled - progress.value.toInt()) * Motion.BUBBLE_STAGGER_MS, easing = Motion.easing))
    }

    BoxWithConstraints(modifier.fillMaxWidth().clearAndSetSemantics { }) {
        val perRow = max(1, min(if (onInk) 15 else count, ((maxWidth + gap) / (size + gap)).toInt()))
        val rows = ceil(count / perRow.toFloat()).toInt()
        Canvas(Modifier.fillMaxWidth().height(size * rows + gap * (rows - 1)).padding(0.dp)) {
            val d = size.toPx()
            val g = gap.toPx()
            val stroke = Stroke(width = 1.5.dp.toPx())
            for (i in 0 until count) {
                val center = Offset((i % perRow) * (d + g) + d / 2, (i / perRow) * (d + g) + d / 2)
                // A bubble fills from small to full size as the count passes it
                val grow = (progress.value - i).coerceIn(0f, 1f)
                if (grow < 1f) drawCircle(emptyColor, radius = d / 2 - stroke.width / 2, center = center, style = stroke)
                if (grow > 0f) drawCircle(fillColor, radius = d / 2 * (0.6f + 0.4f * grow), center = center, alpha = grow)
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun BubbleMeterPreview() = MissNgocTheme {
    BubbleMeter(18, 28, Modifier.padding(Dimens.space16))
}

@Preview(widthDp = 360)
@Composable
private fun BubbleMeterInkPreview() = MissNgocTheme {
    InkBlock(Modifier.padding(Dimens.space16)) { BubbleMeter(41, 60, count = 30, onInk = true) }
}
