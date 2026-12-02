package com.missngoc.mobile.core.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.missngoc.mobile.R
import com.missngoc.mobile.core.auth.MainTab
import com.missngoc.mobile.core.auth.hasAny
import com.missngoc.mobile.core.designsystem.theme.Motion
import com.missngoc.mobile.core.designsystem.theme.animationsEnabled
import com.missngoc.mobile.feature.login.ChangePasswordScreen
import com.missngoc.mobile.feature.shell.AccountScreen
import com.missngoc.mobile.feature.shell.NoPermissionScreen
import com.missngoc.mobile.feature.shell.PlaceholderScreen

/**
 * Every screen after sign-in, one nested graph per bottom tab. Screens of later phases are placeholders that say the
 * function is still on the web. A route opened without its permission shows "Không có quyền".
 */
@Composable
fun MissNgocNavHost(
    navController: NavHostController,
    startTab: MainTab,
    permissions: List<String>,
    modifier: Modifier = Modifier,
) {
    val animate = animationsEnabled()
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(
        navController = navController,
        startDestination = startTab.destination.graph,
        modifier = modifier,
        enterTransition = { if (animate) enter() else EnterTransition.None },
        exitTransition = { if (animate) exit() else ExitTransition.None },
        popEnterTransition = { if (animate) enter(back = true) else EnterTransition.None },
        popExitTransition = { if (animate) exit(back = true) else ExitTransition.None },
    ) {
        tabRoot(HomeGraph, HomeRoute, R.string.title_home, permissions)
        tabRoot(ClassesGraph, ClassesRoute, R.string.title_classes, permissions)
        tabRoot(CaptureGraph, CaptureRoute, R.string.title_capture, permissions)
        tabRoot(ReviewInboxGraph, ReviewInboxRoute, R.string.title_review_inbox, permissions)
        tabRoot(ExamsGraph, ExamsRoute, R.string.title_exams, permissions)
        tabRoot(UsersGraph, UsersTabRoute, R.string.title_users, permissions)

        navigation<AccountGraph>(startDestination = AccountRoute) {
            composable<AccountRoute> {
                AccountScreen(onOpen = { route -> navController.navigate(route) })
            }
            composable<ChangePasswordRoute> {
                ChangePasswordScreen(forced = false, onBack = back, onDone = back)
            }
            deeper(UsersRoute, R.string.title_users, permissions, back)
            deeper(RolesRoute, R.string.title_roles, permissions, back)
            deeper(AiAdminRoute, R.string.title_ai_admin, permissions, back)
            deeper(ReportTemplateRoute, R.string.title_report_template, permissions, back)
            deeper(GradebookSettingsRoute, R.string.title_gradebook_settings, permissions, back)
            deeper(AuditRoute, R.string.title_audit, permissions, back)
            deeper(FeedbackRoute, R.string.title_feedback, permissions, back)
        }
    }
}

/** A tab with only its first screen so far (phase 1). */
private inline fun <reified G : Any, reified T : Any> NavGraphBuilder.tabRoot(
    graph: G,
    root: T,
    @StringRes title: Int,
    permissions: List<String>,
) {
    navigation<G>(startDestination = root) {
        composable<T> {
            Guarded(root, permissions, onBack = null) { PlaceholderScreen(title, onBack = null) }
        }
    }
}

private inline fun <reified T : Any> NavGraphBuilder.deeper(
    route: T,
    @StringRes title: Int,
    permissions: List<String>,
    noinline onBack: () -> Unit,
) {
    composable<T> {
        Guarded(route, permissions, onBack) { PlaceholderScreen(title, onBack) }
    }
}

@Composable
private fun Guarded(route: Any, permissions: List<String>, onBack: (() -> Unit)?, content: @Composable () -> Unit) {
    if (permissions.hasAny(requiredFor(route))) content() else NoPermissionScreen(onBack)
}

/** Fade between tabs; slide plus fade between levels of the same tab. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.sameTab(): Boolean =
    initialState.destination.parent?.id == targetState.destination.parent?.id

private fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(back: Boolean = false): EnterTransition {
    val fade = fadeIn(tween(Motion.SCREEN_MS, easing = Motion.easing))
    if (!sameTab()) return fade
    val direction = if (back) AnimatedContentTransitionScope.SlideDirection.End else AnimatedContentTransitionScope.SlideDirection.Start
    return fade + slideIntoContainer(direction, tween(Motion.SCREEN_MS, easing = Motion.easing)) { it / 4 }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(back: Boolean = false): ExitTransition {
    val fade = fadeOut(tween(Motion.SCREEN_MS, easing = Motion.easing))
    if (!sameTab()) return fade
    val direction = if (back) AnimatedContentTransitionScope.SlideDirection.End else AnimatedContentTransitionScope.SlideDirection.Start
    return fade + slideOutOfContainer(direction, tween(Motion.SCREEN_MS, easing = Motion.easing)) { it / 4 }
}
