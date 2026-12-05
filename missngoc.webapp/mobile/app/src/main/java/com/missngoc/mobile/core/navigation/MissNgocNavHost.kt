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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.toRoute
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.core.auth.PermissionGroups
import com.missngoc.mobile.core.auth.Pms
import com.missngoc.mobile.data.repository.SessionState
import com.missngoc.mobile.feature.capture.CaptureScreen
import com.missngoc.mobile.feature.capture.StudentCaptureScreen
import com.missngoc.mobile.feature.capture.StudentCaptureViewModel
import com.missngoc.mobile.feature.classes.ClassListScreen
import com.missngoc.mobile.feature.classes.ClassListViewModel
import com.missngoc.mobile.feature.classes.ClassScreen
import com.missngoc.mobile.feature.classes.ClassViewModel
import com.missngoc.mobile.feature.exams.ExamAbilities
import com.missngoc.mobile.feature.exams.ExamListScreen
import com.missngoc.mobile.feature.exams.ExamListViewModel
import com.missngoc.mobile.feature.exams.ExamScreen
import com.missngoc.mobile.feature.exams.ExamViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Every screen after sign-in, one nested graph per bottom tab. Phase 2 has Chụp bài, Quản lý lớp học, Danh sách bài
 * kiểm tra and Bài kiểm tra; screens of later phases are placeholders that say the function is still on the web. A route opened without its permission shows "Không có quyền".
 */
@Composable
fun MissNgocNavHost(
    navController: NavHostController,
    startTab: MainTab,
    permissions: List<String>,
    modifier: Modifier = Modifier,
    /** Chụp bài for an exam, from another tab ("Tải cả xấp ảnh", row menu "Chụp bài"). */
    onOpenCapture: (examId: String, studentId: String?) -> Unit = { _, _ -> },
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
        navigation<ClassesGraph>(startDestination = ClassesRoute) {
            composable<ClassesRoute> {
                Guarded(ClassesRoute, permissions, onBack = null) {
                    ClassListRoute(permissions) { id -> navController.navigate(ClassRoute(id)) }
                }
            }
            composable<ClassRoute> { entry ->
                val route = entry.toRoute<ClassRoute>()
                Guarded(route, permissions, back) {
                    ClassRouteScreen(route.id, back) { examId -> navController.navigate(ClassExamRoute(examId)) }
                }
            }
            composable<ClassExamRoute> { entry ->
                val route = entry.toRoute<ClassExamRoute>()
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture) }
            }
        }
        navigation<CaptureGraph>(startDestination = CaptureRoute) {
            composable<CaptureRoute> {
                Guarded(CaptureRoute, permissions, onBack = null) {
                    CaptureScreen(
                        onOpenStudent = { examId, studentId -> navController.navigate(StudentCaptureRoute(examId, studentId)) },
                        onOpenExam = if (permissions.hasAny(PermissionGroups.VIEW_EXAMS)) {
                            { examId -> navController.navigate(CaptureExamRoute(examId)) }
                        } else null,
                    )
                }
            }
            composable<StudentCaptureRoute> { entry ->
                val route = entry.toRoute<StudentCaptureRoute>()
                Guarded(route, permissions, back) {
                    StudentCaptureRouteScreen(route, back) { studentId, lastSavedId, lastSavedName ->
                        // Changing student replaces this screen, so Back returns to the list
                        navController.navigate(StudentCaptureRoute(route.examId, studentId, lastSavedId, lastSavedName)) {
                            popUpTo<StudentCaptureRoute> { inclusive = true }
                        }
                    }
                }
            }
            composable<CaptureExamRoute> { entry ->
                val route = entry.toRoute<CaptureExamRoute>()
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture) }
            }
        }
        tabRoot(ReviewInboxGraph, ReviewInboxRoute, R.string.title_review_inbox, permissions)
        navigation<ExamsGraph>(startDestination = ExamsRoute) {
            composable<ExamsRoute> {
                Guarded(ExamsRoute, permissions, onBack = null) {
                    ExamListRoute { id -> navController.navigate(ExamRoute(id)) }
                }
            }
            composable<ExamRoute> { entry ->
                val route = entry.toRoute<ExamRoute>()
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture) }
            }
        }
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

// ───── Screens with their ViewModels, built from the app container ─────

@Composable
private fun ClassListRoute(permissions: List<String>, onOpen: (String) -> Unit) {
    val container = LocalContext.current.appContainer
    val canPickTeacher = permissions.any { it == Pms.CLS_AD || it == Pms.USER_AD }
    val viewModel = viewModel { ClassListViewModel(container.classRepository, canPickTeacher) }
    ClassListScreen(viewModel, onOpen)
}

@Composable
private fun ClassRouteScreen(id: String, onBack: () -> Unit, onOpenExam: (String) -> Unit) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel { ClassViewModel(id, container.classRepository::classDetail, container.examRepository::examsOfClass) }
    ClassScreen(viewModel, onBack, onOpenExam)
}

@Composable
private fun ExamListRoute(onOpen: (String) -> Unit) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel { ExamListViewModel(container.examRepository) }
    ExamListScreen(viewModel, onOpen)
}

@Composable
private fun ExamRouteScreen(
    id: String,
    permissions: List<String>,
    onBack: () -> Unit,
    onOpenCapture: (examId: String, studentId: String?) -> Unit,
) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel {
        ExamViewModel(id, container.examRepository::exam, container.submissionRepository, container.gradingRepository)
    }
    ExamScreen(id, viewModel, ExamAbilities(canGrade = permissions.hasAny(PermissionGroups.CAPTURE)), onBack, onOpenCapture)
}

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
private fun StudentCaptureRouteScreen(
    route: StudentCaptureRoute,
    onBack: () -> Unit,
    onOpen: (studentId: String, lastSavedId: String?, lastSavedName: String?) -> Unit,
) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel {
        val pending = container.authRepository.state
            .map { (it as? SessionState.SignedIn)?.user?.id }
            .distinctUntilChanged()
            .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else container.uploadRepository.observe(id) }
        StudentCaptureViewModel(
            args = route,
            handle = createSavedStateHandle(),
            photos = container.uploadRepository,
            papers = container.submissionRepository,
            exam = container.examRepository.observeSaved(route.examId),
            pending = pending,
        )
    }
    StudentCaptureScreen(viewModel, onBack, onOpen)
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
