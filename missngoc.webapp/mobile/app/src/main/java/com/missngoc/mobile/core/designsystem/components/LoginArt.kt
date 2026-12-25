package com.missngoc.mobile.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.Motion
import com.missngoc.mobile.core.designsystem.theme.animationsEnabled
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/**
 * The answer sheet that fills itself in, bottom to top, until it becomes the light bulb of the logo. A port of the
 * web's LoginArt.tsx: same grid, pattern, sizes and timing. Decorative, so TalkBack ignores it.
 *
 * Plays once per app start; rotating or coming back to Login shows the finished bulb. With animations removed it is
 * drawn finished at once, as it is with [finished] (previews, tests).
 *
 * The bulb fits inside [contentPadding] (the status bar above it, the logo that overlaps its bottom edge); the circles
 * still cover the whole block.
 */
@Composable
fun LoginArt(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    finished: Boolean = false,
) {
    val colors = MissNgocTheme.colors
    val letterStyle = MissNgocTheme.typeExtras.sheetLetter
    val measurer = rememberTextMeasurer()
    val animate = !finished && !LoginArtPlayback.played && animationsEnabled()
    val time = remember { Animatable(if (animate) 0f else LoginArtSheet.TOTAL_MS.toFloat()) }
    LaunchedEffect(Unit) {
        if (animate) {
            LoginArtPlayback.played = true
            time.animateTo(LoginArtSheet.TOTAL_MS.toFloat(), tween(LoginArtSheet.TOTAL_MS, easing = LinearEasing))
        }
    }

    Box(modifier.clip(shape).background(colors.ink).clipToBounds()) {
        // Still layer: circle outlines and letters. Drawn once per size, never per frame.
        Box(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val view = fitIn(size.width, size.height, contentPadding)
                    val ring = Stroke(width = 1.2f * view.scale)
                    val radius = LoginArtSheet.RADIUS * view.scale
                    val letters = "ABCD".map { letter ->
                        measurer.measure(
                            letter.toString(),
                            letterStyle.copy(color = colors.inkMuted.copy(alpha = 0.45f), fontSize = (9f * view.scale).toSp()),
                        )
                    }
                    val cells = LoginArtSheet.cellsCovering(view, size.width, size.height)
                    onDrawBehind {
                        cells.forEach { cell ->
                            val center = view.toScreen(cell.x, cell.y)
                            drawCircle(colors.inkLine, radius, center, style = ring)
                            if (cell.mark == '.') {
                                val text = letters[Math.floorMod(cell.col, 4)]
                                drawText(text, topLeft = Offset(center.x - text.size.width / 2f, center.y - text.size.height / 2f))
                            }
                        }
                    }
                },
        )
        // Moving layer: only the bulb's dots read the time, so only they redraw while it plays.
        Canvas(Modifier.fillMaxSize()) {
            val view = fitIn(size.width, size.height, contentPadding)
            val now = time.value
            LoginArtSheet.dots.forEach { dot ->
                val progress = ((now - dot.delayMs) / Motion.LOGIN_DOT_MS).coerceIn(0f, 1f)
                if (progress <= 0f) return@forEach
                val eased = Motion.easing.transform(progress)
                drawCircle(
                    color = if (dot.mark == '=') colors.inkText else colors.accent,
                    radius = LoginArtSheet.RADIUS * view.scale * (0.2f + 0.8f * eased),
                    center = view.toScreen(dot.x, dot.y),
                    alpha = eased,
                )
            }
        }
    }
}

private fun androidx.compose.ui.unit.Density.fitIn(width: Float, height: Float, padding: PaddingValues) =
    LoginArtSheet.fit(
        width, height,
        left = padding.calculateLeftPadding(LayoutDirection.Ltr).toPx(),
        top = padding.calculateTopPadding().toPx(),
        right = padding.calculateRightPadding(LayoutDirection.Ltr).toPx(),
        bottom = padding.calculateBottomPadding().toPx(),
    )

/** Process-wide: the bulb fills in only the first time Login is shown after the app starts. */
internal object LoginArtPlayback {
    @Volatile var played = false
}

/** The sheet's geometry, in the web's SVG units (24 per cell). Pure, so it is unit tested. */
internal object LoginArtSheet {
    // The bulb of the logo drawn in cells: # is glass, = is the base (copied from LoginArt.tsx)
    val BULB = listOf(
        ".....#####.....",
        "...#########...",
        "..###########..",
        ".#############.",
        ".#############.",
        "###############",
        "###############",
        "###############",
        ".#############.",
        ".#############.",
        "..###########..",
        "...#########...",
        "....#######....",
        "....#######....",
        "...............",
        "....=======....",
        "....=======....",
        ".....=====.....",
    )
    const val STEP = 24f
    const val RADIUS = 9f
    // The sheet is wider than the view so the extra cells cover the block at any aspect ratio
    const val COLS = 47
    const val ROWS = 34
    val LEFT = (COLS - BULB[0].length) / 2 // 16
    val TOP = (ROWS - BULB.size) / 2 // 8
    val VIEW_X = (LEFT - 2) * STEP
    val VIEW_Y = (TOP - 1.5f) * STEP
    val VIEW_W = 19 * STEP
    val VIEW_H = 21 * STEP

    data class Cell(val row: Int, val col: Int, val mark: Char) {
        val x get() = (col + 0.5f) * STEP
        val y get() = (row + 0.5f) * STEP
        val delayMs get() = delayOf(row, col)
    }

    /** Bottom row first, with a small stagger across each row: same formula as the web. */
    fun delayOf(row: Int, col: Int): Int = 200 + (TOP + BULB.size - row) * 55 + ((col * 7) % 5) * 24

    val cells: List<Cell> = List(ROWS * COLS) { n ->
        val row = n / COLS
        val col = n % COLS
        Cell(row, col, markAt(row, col))
    }

    val dots: List<Cell> = cells.filter { it.mark != '.' }

    /** The last dot finishes here: about 1.65 s. */
    val TOTAL_MS: Int = dots.maxOf { it.delayMs } + Motion.LOGIN_DOT_MS

    /** Like the SVG's viewBox with preserveAspectRatio "xMidYMid meet": centered, scaled to fit. */
    data class View(val scale: Float, val offsetX: Float, val offsetY: Float) {
        fun toScreen(x: Float, y: Float) = Offset(offsetX + x * scale, offsetY + y * scale)
    }

    fun fit(width: Float, height: Float, left: Float = 0f, top: Float = 0f, right: Float = 0f, bottom: Float = 0f): View {
        val w = (width - left - right).coerceAtLeast(1f)
        val h = (height - top - bottom).coerceAtLeast(1f)
        val scale = min(w / VIEW_W, h / VIEW_H)
        return View(
            scale = scale,
            offsetX = left + (w - VIEW_W * scale) / 2f - VIEW_X * scale,
            offsetY = top + (h - VIEW_H * scale) / 2f - VIEW_Y * scale,
        )
    }

    fun markAt(row: Int, col: Int): Char = BULB.getOrNull(row - TOP)?.getOrNull(col - LEFT) ?: '.'

    /** Every cell whose circle shows in a width × height block, past the sheet's edges too. */
    fun cellsCovering(view: View, width: Float, height: Float): List<Cell> {
        val cell = STEP * view.scale
        val firstCol = floor(-view.offsetX / cell).toInt() - 1
        val lastCol = ceil((width - view.offsetX) / cell).toInt()
        val firstRow = floor(-view.offsetY / cell).toInt() - 1
        val lastRow = ceil((height - view.offsetY) / cell).toInt()
        return buildList {
            for (row in firstRow..lastRow) for (col in firstCol..lastCol) add(Cell(row, col, markAt(row, col)))
        }
    }
}

@Preview
@Composable
private fun LoginArtPreview() = MissNgocTheme {
    LoginArt(
        Modifier.width(360.dp).height(Dimens.loginArtHeight),
        MissNgocTheme.shapes.inkHeader,
        contentPadding = PaddingValues(bottom = Dimens.logo / 2),
        finished = true,
    )
}
