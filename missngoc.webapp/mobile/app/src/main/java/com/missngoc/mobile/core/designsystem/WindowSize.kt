package com.missngoc.mobile.core.designsystem

import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * The window size class, computed once in MainActivity. Layouts decide by size class, never by orientation
 * (UI-SCREENS.md section 2). Previews get a portrait phone unless they provide another.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
val LocalWindowSizeClass = staticCompositionLocalOf { WindowSizeClass.calculateFromSize(DpSize(411.dp, 891.dp)) }

/** Phone in landscape: 56dp bars, no subtitles. */
val isShortHeight: Boolean
    @Composable @ReadOnlyComposable get() = LocalWindowSizeClass.current.heightSizeClass == WindowHeightSizeClass.Compact

val isCompactWidth: Boolean
    @Composable @ReadOnlyComposable get() = LocalWindowSizeClass.current.widthSizeClass == WindowWidthSizeClass.Compact

/** For previews: a window of [width] × [height] dp. */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
fun previewWindow(width: Int, height: Int): WindowSizeClass = WindowSizeClass.calculateFromSize(DpSize(width.dp, height.dp))
