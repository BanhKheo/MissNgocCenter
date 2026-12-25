package com.missngoc.mobile.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalMissNgocColors = staticCompositionLocalOf { MissNgocColors() }
private val LocalMissNgocTypeExtras = staticCompositionLocalOf { MissNgocTypeExtras() }
private val LocalMissNgocShapes = staticCompositionLocalOf { MissNgocShapes() }

/**
 * Ms Ngoc theme: blue ink on grid paper, bulb yellow as the accent. Light only, no dynamic color (UI-STYLE.md).
 */
@Composable
fun MissNgocTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalMissNgocColors provides MissNgocColors(),
        LocalMissNgocTypeExtras provides MissNgocTypeExtras(),
        LocalMissNgocShapes provides MissNgocShapes(),
    ) {
        MaterialTheme(
            colorScheme = MissNgocColorScheme,
            typography = MissNgocTypography,
            shapes = MissNgocMaterialShapes,
            content = content,
        )
    }
}

/** Tokens without a Material slot. Material ones stay in [MaterialTheme]. */
object MissNgocTheme {
    val colors: MissNgocColors
        @Composable @ReadOnlyComposable get() = LocalMissNgocColors.current

    val typeExtras: MissNgocTypeExtras
        @Composable @ReadOnlyComposable get() = LocalMissNgocTypeExtras.current

    val shapes: MissNgocShapes
        @Composable @ReadOnlyComposable get() = LocalMissNgocShapes.current
}
