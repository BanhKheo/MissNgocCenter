package com.missngoc.mobile.core.designsystem.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** UI-STYLE.md section 7. */
object Motion {
    val easing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val PRESS_MS = 150
    const val SCREEN_MS = 220
    const val BAR_MS = 220
    const val PILL_MS = 150
    const val LOGIN_DOT_MS = 360
    const val BUBBLE_MS = 320
    const val BUBBLE_STAGGER_MS = 22
    const val SKELETON_MS = 900
}

/**
 * False when the system's animator duration scale is 0 ("Remove animations"): show final states at once.
 * Read once per composition of the caller, which is enough for a setting that changes rarely.
 */
@Composable
fun animationsEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}
