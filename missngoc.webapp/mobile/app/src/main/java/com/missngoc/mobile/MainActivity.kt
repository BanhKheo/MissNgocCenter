package com.missngoc.mobile

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.feature.shell.MissNgocApp

/**
 * The only activity: Jetpack Compose from here on. The window size class is computed once and passed down, so
 * layouts follow the window, not the orientation (which is never locked).
 *
 * The old XML screens (ui/…, res/layout, nav_graph.xml) still build but are no longer opened; phase 8 removes them.
 */
class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        // Light only: dark icons on the paper; Login switches them to light over its ink header
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            val windowSize = calculateWindowSizeClass(this)
            MissNgocTheme {
                CompositionLocalProvider(LocalWindowSizeClass provides windowSize) {
                    MissNgocApp()
                }
            }
        }
    }
}
