package com.missngoc.mobile.feature.shell

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.missngoc.mobile.core.auth.MainTab
import com.missngoc.mobile.core.auth.startTabFor
import com.missngoc.mobile.core.auth.tabLayoutFor
import com.missngoc.mobile.core.designsystem.components.BottomTab
import com.missngoc.mobile.core.designsystem.components.GridPaper
import com.missngoc.mobile.core.designsystem.components.MissNgocBottomBar
import com.missngoc.mobile.core.designsystem.components.MissNgocSnackbarHost
import com.missngoc.mobile.core.designsystem.theme.Motion
import com.missngoc.mobile.core.designsystem.theme.animationsEnabled
import com.missngoc.mobile.core.navigation.ChangePasswordRoute
import com.missngoc.mobile.core.navigation.MissNgocNavHost
import com.missngoc.mobile.core.navigation.destination
import com.missngoc.mobile.data.remote.AuthUser

/**
 * Bottom bar with the raised Chụp bài button, the screens of each tab, and the Snackbar. The bar follows the
 * account's permissions; it is hidden on focused tasks (here: Đổi mật khẩu) and while the keyboard is open.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainShell(user: AuthUser, @StringRes message: Int?, onMessageShown: () -> Unit) {
    val navController = rememberNavController()
    val layout = remember(user.permissions) { tabLayoutFor(user.permissions) }
    val startTab = remember { startTabFor(user.permissions) } // the NavHost's start can't change later
    val entry by navController.currentBackStackEntryAsState()
    val destination = entry?.destination
    val currentTab = destination?.let(::tabOf)
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(context.getString(message))
            onMessageShown()
        }
    }
    // Permissions changed on the server and the open tab is gone: go to the first one
    LaunchedEffect(layout, currentTab) {
        if (currentTab != null && currentTab !in layout.all) {
            navController.navigate(startTabFor(user.permissions).destination.graph) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
    }

    val focusedTask = destination?.hasRoute(ChangePasswordRoute::class) == true
    val showBar = !focusedTask && !WindowInsets.isImeVisible
    val barMs = if (animationsEnabled()) Motion.BAR_MS else 0

    GridPaper(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0), // each part takes the insets it needs
            snackbarHost = { MissNgocSnackbarHost(snackbar) },
            bottomBar = {
                AnimatedVisibility(
                    visible = showBar,
                    enter = slideInVertically(tween(barMs)) { it },
                    exit = slideOutVertically(tween(barMs)) { it },
                ) {
                    MissNgocBottomBar(
                        tabs = layout.tabs.map { it.toBottomTab() },
                        center = layout.center?.toBottomTab(),
                        selected = currentTab,
                        onSelect = { navController.openTab(it.route as MainTab, currentTab) },
                    )
                }
            },
        ) { padding ->
            MissNgocNavHost(
                navController = navController,
                startTab = startTab,
                permissions = user.permissions,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

private fun MainTab.toBottomTab() = destination.let { BottomTab(route = this, label = it.label, icon = it.icon) }

private fun tabOf(destination: NavDestination): MainTab? =
    MainTab.entries.firstOrNull { tab -> destination.hierarchy.any { it.hasRoute(tab.destination.graph::class) } }

/**
 * Each tab keeps its own back stack. Tapping the selected tab returns to its first screen. Back from another tab's
 * first screen goes to the app's first screen, and from there leaves the app.
 */
private fun NavHostController.openTab(tab: MainTab, current: MainTab?) {
    if (tab == current) {
        popBackStack(tab.destination.root, inclusive = false)
        return
    }
    navigate(tab.destination.graph) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
