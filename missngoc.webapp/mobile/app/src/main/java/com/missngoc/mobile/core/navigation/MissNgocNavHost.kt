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
import com.missngoc.mobile.feature.home.HomeActions
import com.missngoc.mobile.feature.home.HomeScreen
import com.missngoc.mobile.feature.home.HomeViewModel
import com.missngoc.mobile.feature.review.ReviewInboxScreen
import com.missngoc.mobile.feature.review.ReviewInboxViewModel
import com.missngoc.mobile.feature.review.ReviewQueueScreen
import com.missngoc.mobile.feature.review.ReviewQueueViewModel
import com.missngoc.mobile.feature.review.SubmissionReviewScreen
import com.missngoc.mobile.feature.review.SubmissionReviewViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Every screen after sign-in, one nested graph per bottom tab, plus the review screens that any tab opens. Phase 3
 * adds Tổng quan, Cần duyệt, Bài cần duyệt and Duyệt bài; screens of later phases are placeholders that say the function is still on the web. A route opened without its permission shows "Không có quyền".
 */
@Composable
fun MissNgocNavHost(
    navController: NavHostController,
    startTab: MainTab,
    permissions: List<String>,
    modifier: Modifier = Modifier,
    /** Chụp bài for an exam, from another tab ("Tải cả xấp ảnh", row menu "Chụp bài"). */
    onOpenCapture: (examId: String, studentId: String?) -> Unit = { _, _ -> },
    /** Another tab's first screen (Tổng quan's "Lớp đang hoạt động" tile). */
    onOpenTab: (MainTab) -> Unit = {},
    userName: String = "",
) {
    val animate = animationsEnabled()
    val back: () -> Unit = { navController.popBackStack() }
    val review = ReviewLinks(
        queue = { examId -> navController.navigate(ReviewQueueRoute(examId)) },
        paper = { examId, submissionId -> navController.navigate(SubmissionReviewRoute(examId, submissionId)) },
    )

    NavHost(
        navController = navController,
        startDestination = startTab.destination.graph,
        modifier = modifier,
        enterTransition = { if (animate) enter() else EnterTransition.None },
        exitTransition = { if (animate) exit() else ExitTransition.None },
        popEnterTransition = { if (animate) enter(back = true) else EnterTransition.None },
        popExitTransition = { if (animate) exit(back = true) else ExitTransition.None },
    ) {
        navigation<HomeGraph>(startDestination = HomeRoute) {
            composable<HomeRoute> {
                Guarded(HomeRoute, permissions, onBack = null) {
                    HomeRouteScreen(
                        permissions,
                        userName,
                        HomeActions(
                            openExam = { navController.navigate(HomeExamRoute(it.id)) },
                            openClass = { navController.navigate(HomeClassRoute(it.id)) },
                            openClasses = { onOpenTab(MainTab.Classes) },
                            openExams = { navController.navigate(HomeExamsRoute) },
                        ),
                    )
                }
            }
            composable<HomeExamsRoute> {
                Guarded(HomeExamsRoute, permissions, back) {
                    ExamListRoute(onBack = back) { id -> navController.navigate(HomeExamRoute(id)) }
                }
            }
            composable<HomeExamRoute> { entry ->
                val route = entry.toRoute<HomeExamRoute>()
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture, review) }
            }
            composable<HomeClassRoute> { entry ->
                val route = entry.toRoute<HomeClassRoute>()
                Guarded(route, permissions, back) {
                    ClassRouteScreen(route.id, back) { examId -> navController.navigate(HomeExamRoute(examId)) }
                }
            }
        }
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
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture, review) }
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
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture, review) }
            }
        }
        navigation<ReviewInboxGraph>(startDestination = ReviewInboxRoute) {
            composable<ReviewInboxRoute> {
                Guarded(ReviewInboxRoute, permissions, onBack = null) {
                    val container = LocalContext.current.appContainer
                    val viewModel = viewModel { ReviewInboxViewModel(container.openExams) }
                    ReviewInboxScreen(viewModel) { exam -> review.queue(exam.id) }
                }
            }
        }
        composable<ReviewQueueRoute> { entry ->
            val route = entry.toRoute<ReviewQueueRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val viewModel = viewModel { ReviewQueueViewModel(route.examId, container.examRepository::exam, container.reviewRepository) }
                ReviewQueueScreen(viewModel, back) { submissionId -> review.paper(route.examId, submissionId) }
            }
        }
        composable<SubmissionReviewRoute> { entry ->
            val route = entry.toRoute<SubmissionReviewRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val canEdit = permissions.hasAny(PermissionGroups.CAPTURE)
                val viewModel = viewModel {
                    SubmissionReviewViewModel(route.examId, route.submissionId, createSavedStateHandle(), container.reviewRepository, canEdit)
                }
                SubmissionReviewScreen(viewModel, back)
            }
        }
        navigation<ExamsGraph>(startDestination = ExamsRoute) {
            composable<ExamsRoute> {
                Guarded(ExamsRoute, permissions, onBack = null) {
                    ExamListRoute(onBack = null) { id -> navController.navigate(ExamRoute(id)) }
                }
            }
            composable<ExamRoute> { entry ->
                val route = entry.toRoute<ExamRoute>()
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture, review) }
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
private fun ExamListRoute(onBack: (() -> Unit)?, onOpen: (String) -> Unit) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel { ExamListViewModel(container.examRepository) }
    ExamListScreen(viewModel, onOpen, onBack)
}

/** Opens Bài cần duyệt and Duyệt bài from any tab. */
private class ReviewLinks(val queue: (examId: String) -> Unit, val paper: (examId: String, submissionId: String) -> Unit)

@Composable
private fun ExamRouteScreen(
    id: String,
    permissions: List<String>,
    onBack: () -> Unit,
    onOpenCapture: (examId: String, studentId: String?) -> Unit,
    review: ReviewLinks,
) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel {
        ExamViewModel(id, container.examRepository::exam, container.submissionRepository, container.gradingRepository)
    }
    val abilities = ExamAbilities(
        canGrade = permissions.hasAny(PermissionGroups.CAPTURE),
        canView = permissions.hasAny(PermissionGroups.VIEW_SUBMISSION),
    )
    ExamScreen(id, viewModel, abilities, onBack, onOpenCapture, onReview = { review.queue(id) }, onOpenPaper = { review.paper(id, it) })
}

@Composable
private fun HomeRouteScreen(permissions: List<String>, userName: String, actions: HomeActions) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel {
        HomeViewModel(
            canClasses = permissions.hasAny(PermissionGroups.VIEW_CLASSES),
            canExams = permissions.hasAny(PermissionGroups.VIEW_EXAMS),
            loadClasses = { container.classRepository.activeClasses() },
            openExams = container.openExams,
            examTotal = { container.openExams.total.value },
        )
    }
    HomeScreen(viewModel, userName, actions)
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
