package com.missngoc.mobile.core.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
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
import com.missngoc.mobile.feature.classes.ClassAbilities
import com.missngoc.mobile.feature.classes.ClassFormScreen
import com.missngoc.mobile.feature.classes.ClassFormViewModel
import com.missngoc.mobile.feature.classes.ClassLinks
import com.missngoc.mobile.feature.classes.SessionScreen
import com.missngoc.mobile.feature.classes.SessionViewModel
import com.missngoc.mobile.feature.classes.StudentFormScreen
import com.missngoc.mobile.feature.classes.StudentFormViewModel
import com.missngoc.mobile.feature.exams.ExamFormScreen
import com.missngoc.mobile.feature.exams.ExamFormViewModel
import com.missngoc.mobile.data.remote.StudentDto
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
import com.missngoc.mobile.feature.gradebook.GradebookLinks
import com.missngoc.mobile.feature.gradebook.GradebookScreen
import com.missngoc.mobile.feature.gradebook.GradebookViewModel
import com.missngoc.mobile.feature.report.QuestionStatsTab
import com.missngoc.mobile.feature.report.ReportLinks
import com.missngoc.mobile.feature.report.ReportScreen
import com.missngoc.mobile.feature.report.ReportViewModel
import com.missngoc.mobile.feature.report.StatsViewModel
import com.missngoc.mobile.feature.answerkeys.AiAnswerScreen
import com.missngoc.mobile.feature.dsl.ExamDslScreen
import com.missngoc.mobile.feature.dsl.ExamDslViewModel
import com.missngoc.mobile.feature.settings.AiAdminScreen
import com.missngoc.mobile.feature.settings.AiAdminViewModel
import com.missngoc.mobile.feature.settings.AuditScreen
import com.missngoc.mobile.feature.settings.AuditViewModel
import com.missngoc.mobile.feature.settings.GradebookSettingsScreen
import com.missngoc.mobile.feature.settings.GradebookSettingsViewModel
import com.missngoc.mobile.feature.settings.ReportTemplateScreen
import com.missngoc.mobile.feature.settings.ReportTemplateViewModel
import com.missngoc.mobile.feature.answerkeys.AiAnswerViewModel
import com.missngoc.mobile.feature.answerkeys.AnswerKeyEffects
import com.missngoc.mobile.feature.answerkeys.AnswerKeyTab
import com.missngoc.mobile.feature.answerkeys.AnswerKeyViewModel
import com.missngoc.mobile.feature.imports.ImportScreen
import com.missngoc.mobile.feature.imports.ImportType
import com.missngoc.mobile.feature.imports.ImportViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.feature.admin.RoleMatrixScreen
import com.missngoc.mobile.feature.admin.RoleMatrixViewModel
import com.missngoc.mobile.feature.admin.RolesScreen
import com.missngoc.mobile.feature.admin.RolesViewModel
import com.missngoc.mobile.feature.admin.UserFormMode
import com.missngoc.mobile.feature.admin.UserFormScreen
import com.missngoc.mobile.feature.admin.UserFormViewModel
import com.missngoc.mobile.feature.admin.UsersScreen
import com.missngoc.mobile.feature.admin.UsersViewModel
import com.missngoc.mobile.feature.feedback.FeedbackDetailScreen
import com.missngoc.mobile.feature.feedback.FeedbackDetailViewModel
import com.missngoc.mobile.feature.feedback.FeedbackFormScreen
import com.missngoc.mobile.feature.feedback.FeedbackFormViewModel
import com.missngoc.mobile.feature.feedback.FeedbackListScreen
import com.missngoc.mobile.feature.feedback.FeedbackListViewModel

/**
 * Every screen after sign-in, one nested graph per bottom tab, plus the review screens, forms, Buổi học, Sổ điểm,
 * Bảng điểm, Nhập từ Excel, Soạn đáp án bằng AI and the account forms that any tab opens. Screens of later phases are
 * placeholders that say the function is still on the web. A
 * route opened without its permission shows "Không có quyền".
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
    /** The signed-in account: "Bạn" on its card, no Khoá on itself, its own replies on the right. */
    userId: String? = null,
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
                    ExamListRoute(onBack = back, permissions, navController) { id -> navController.navigate(HomeExamRoute(id)) }
                }
            }
            composable<HomeExamRoute> { entry ->
                val route = entry.toRoute<HomeExamRoute>()
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture, review, navController) }
            }
            composable<HomeClassRoute> { entry ->
                val route = entry.toRoute<HomeClassRoute>()
                Guarded(route, permissions, back) {
                    ClassRouteScreen(route.id, permissions, navController, back) { examId -> navController.navigate(HomeExamRoute(examId)) }
                }
            }
        }
        navigation<ClassesGraph>(startDestination = ClassesRoute) {
            composable<ClassesRoute> {
                Guarded(ClassesRoute, permissions, onBack = null) {
                    ClassListRoute(permissions, onAdd = { navController.navigate(ClassFormRoute()) }) { id -> navController.navigate(ClassRoute(id)) }
                }
            }
            composable<ClassRoute> { entry ->
                val route = entry.toRoute<ClassRoute>()
                Guarded(route, permissions, back) {
                    ClassRouteScreen(route.id, permissions, navController, back) { examId -> navController.navigate(ClassExamRoute(examId)) }
                }
            }
            composable<ClassExamRoute> { entry ->
                val route = entry.toRoute<ClassExamRoute>()
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture, review, navController) }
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
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture, review, navController) }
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
                // "Mở bảng điểm" only with VIEW_REPORT: the web shows it to everyone, but Bảng điểm refuses the others
                val openReport: (() -> Unit)? = if (permissions.hasAny(PermissionGroups.VIEW_REPORT)) {
                    { navController.navigate(ReportRoute(route.examId)) }
                } else null
                ReviewQueueScreen(viewModel, back, onOpen = { submissionId -> review.paper(route.examId, submissionId) }, onOpenReport = openReport)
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
        composable<ClassFormRoute> { entry ->
            val route = entry.toRoute<ClassFormRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val viewModel = viewModel { ClassFormViewModel(route.id, createSavedStateHandle(), container.classroomRepository) }
                ClassFormScreen(viewModel, onClose = back) { saved ->
                    val newId = saved.classId
                    // "Đã tạo lớp" opens the new class; "Đã lưu lớp" returns to it
                    if (newId != null) navController.navigate(ClassRoute(newId)) { popUpTo<ClassFormRoute> { inclusive = true } } else back()
                }
            }
        }
        composable<StudentFormRoute> { entry ->
            val route = entry.toRoute<StudentFormRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val student = route.studentId?.let { StudentDto(it, route.code.orEmpty(), route.name.orEmpty(), route.dob, route.phone) }
                val viewModel = viewModel { StudentFormViewModel(route.classId, student, createSavedStateHandle(), container.classroomRepository) }
                StudentFormScreen(viewModel, onClose = back)
            }
        }
        composable<SessionRoute> { entry ->
            val route = entry.toRoute<SessionRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val canEdit = permissions.hasAny(PermissionGroups.EDIT_SESSIONS)
                val viewModel = viewModel { SessionViewModel(route.sessionId, createSavedStateHandle(), container.classroomRepository, canEdit) }
                SessionScreen(viewModel, onBack = back) { examId -> navController.navigate(OpenExamRoute(examId)) }
            }
        }
        composable<ExamFormRoute> { entry ->
            val route = entry.toRoute<ExamFormRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val canAi = Pms.EXAM_AD in permissions
                val viewModel = viewModel {
                    ExamFormViewModel(
                        route.examId, route.classId, createSavedStateHandle(), container.classroomRepository, canAi,
                        manual = route.manual, defaultDate = route.date,
                    )
                }
                ExamFormScreen(viewModel, onClose = back) { saved ->
                    // A new exam opens its Bài kiểm tra screen; one added from Sổ điểm returns there, as the web
                    if (saved.created && route.openAfter) {
                        navController.navigate(OpenExamRoute(saved.examId)) { popUpTo<ExamFormRoute> { inclusive = true } }
                    } else {
                        back()
                    }
                }
            }
        }
        composable<OpenExamRoute> { entry ->
            val route = entry.toRoute<OpenExamRoute>()
            Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture, review, navController) }
        }
        composable<GradebookRoute> { entry ->
            val route = entry.toRoute<GradebookRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val viewModel = viewModel {
                    GradebookViewModel(
                        route.classId, createSavedStateHandle(), container.gradebookRepository,
                        canEdit = permissions.hasAny(PermissionGroups.EDIT_SESSIONS),
                        canAddExam = permissions.hasAny(PermissionGroups.EDIT_EXAMS),
                    )
                }
                GradebookScreen(
                    viewModel,
                    GradebookLinks(
                        back = back,
                        openReview = review.paper,
                        openExam = { navController.navigate(OpenExamRoute(it)) },
                        addExam = { date -> navController.navigate(ExamFormRoute(classId = route.classId, manual = true, date = date, openAfter = false)) },
                    ),
                )
            }
        }
        composable<ReportRoute> { entry ->
            val route = entry.toRoute<ReportRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val viewModel = viewModel { ReportViewModel(route.examId, container.gradebookRepository, canReview = permissions.hasAny(PermissionGroups.CAPTURE)) }
                val stats = viewModel { StatsViewModel(route.examId, container.gradebookRepository) }
                ReportScreen(
                    viewModel,
                    stats,
                    ReportLinks(
                        back = back,
                        // "Chấm bằng ảnh": the exam is one step back when Bảng điểm was opened from it
                        openExam = {
                            val previous = navController.previousBackStackEntry?.destination
                            val fromExam = previous != null && EXAM_ROUTES.any { previous.hasRoute(it) }
                            if (fromExam) back() else navController.navigate(OpenExamRoute(route.examId))
                        },
                        openPaper = { review.paper(route.examId, it) },
                    ),
                )
            }
        }
        composable<ImportRoute> { entry ->
            val route = entry.toRoute<ImportRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val viewModel = viewModel { ImportViewModel(route.type, route.targetId, createSavedStateHandle(), container.answerKeyRepository) }
                ImportScreen(viewModel, onClose = back, onSaved = back)
            }
        }
        composable<AiAnswerRoute> { entry ->
            val route = entry.toRoute<AiAnswerRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val viewModel = viewModel { AiAnswerViewModel(route.examId, createSavedStateHandle(), container.answerKeyRepository) }
                AiAnswerScreen(viewModel, onClose = back, onDone = back)
            }
        }
        composable<ExamDslRoute> { entry ->
            val route = entry.toRoute<ExamDslRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                // Mẫu bảng điểm is SYS.AD on the server: without it the editor never sends the report template
                val canTemplate = Pms.SYS_AD in permissions
                val viewModel = viewModel { ExamDslViewModel(route.examId, createSavedStateHandle(), container.examDslRepository, canTemplate) }
                ExamDslScreen(viewModel, canTemplate, onClose = back)
            }
        }
        navigation<ExamsGraph>(startDestination = ExamsRoute) {
            composable<ExamsRoute> {
                Guarded(ExamsRoute, permissions, onBack = null) {
                    ExamListRoute(onBack = null, permissions, navController) { id -> navController.navigate(ExamRoute(id)) }
                }
            }
            composable<ExamRoute> { entry ->
                val route = entry.toRoute<ExamRoute>()
                Guarded(route, permissions, back) { ExamRouteScreen(route.id, permissions, back, onOpenCapture, review, navController) }
            }
        }
        navigation<UsersGraph>(startDestination = UsersTabRoute) {
            composable<UsersTabRoute> {
                Guarded(UsersTabRoute, permissions, onBack = null) { UsersRouteScreen(userId, navController, onBack = null) }
            }
        }
        composable<UserFormRoute> { entry ->
            val route = entry.toRoute<UserFormRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val mode = UserFormMode.entries.firstOrNull { it.name.equals(route.mode, ignoreCase = true) } ?: UserFormMode.Create
                val viewModel = viewModel {
                    UserFormViewModel(mode, route.userId, route.username, route.fullName, route.roleId, createSavedStateHandle(), container.iamRepository)
                }
                UserFormScreen(viewModel, onClose = back)
            }
        }
        composable<RoleRoute> { entry ->
            val route = entry.toRoute<RoleRoute>()
            Guarded(route, permissions, back) {
                val container = LocalContext.current.appContainer
                val viewModel = viewModel { RoleMatrixViewModel(route.id, createSavedStateHandle(), container.iamRepository) }
                RoleMatrixScreen(viewModel, onClose = back)
            }
        }
        composable<RoleFormRoute> {
            Guarded(RoleFormRoute, permissions, back) {
                val container = LocalContext.current.appContainer
                val viewModel = viewModel { RoleMatrixViewModel(null, createSavedStateHandle(), container.iamRepository) }
                RoleMatrixScreen(viewModel, onClose = back)
            }
        }

        navigation<AccountGraph>(startDestination = AccountRoute) {
            composable<AccountRoute> {
                AccountScreen(onOpen = { route -> navController.navigate(route) })
            }
            composable<ChangePasswordRoute> {
                ChangePasswordScreen(forced = false, onBack = back, onDone = back)
            }
            composable<UsersRoute> {
                Guarded(UsersRoute, permissions, back) { UsersRouteScreen(userId, navController, onBack = back) }
            }
            composable<RolesRoute> {
                Guarded(RolesRoute, permissions, back) {
                    val container = LocalContext.current.appContainer
                    val viewModel = viewModel { RolesViewModel(container.iamRepository) }
                    RolesScreen(viewModel, onBack = back, onCreate = { navController.navigate(RoleFormRoute) }) { role ->
                        navController.navigate(RoleRoute(role.id))
                    }
                }
            }
            composable<AiAdminRoute> {
                Guarded(AiAdminRoute, permissions, back) {
                    val container = LocalContext.current.appContainer
                    AiAdminScreen(viewModel { AiAdminViewModel(container.adminSettingsRepository) }, onBack = back)
                }
            }
            composable<ReportTemplateRoute> {
                Guarded(ReportTemplateRoute, permissions, back) {
                    val container = LocalContext.current.appContainer
                    ReportTemplateScreen(viewModel { ReportTemplateViewModel(container.adminSettingsRepository) }, onBack = back)
                }
            }
            composable<GradebookSettingsRoute> {
                Guarded(GradebookSettingsRoute, permissions, back) {
                    val container = LocalContext.current.appContainer
                    GradebookSettingsScreen(viewModel { GradebookSettingsViewModel(container.adminSettingsRepository) }, onBack = back)
                }
            }
            composable<AuditRoute> {
                Guarded(AuditRoute, permissions, back) {
                    val container = LocalContext.current.appContainer
                    AuditScreen(viewModel { AuditViewModel(container.adminSettingsRepository) }, onBack = back)
                }
            }
            composable<FeedbackRoute> { entry -> FeedbackRouteScreen(entry, permissions, userId, navController, back) }
            composable<FeedbackDetailRoute> { entry ->
                val route = entry.toRoute<FeedbackDetailRoute>()
                val container = LocalContext.current.appContainer
                val viewModel = viewModel {
                    FeedbackDetailViewModel(route.id, container.feedbackRepository, Pms.SYS_AD in permissions, userId, createSavedStateHandle())
                }
                FeedbackDetailScreen(viewModel, onBack = back)
            }
            composable<FeedbackFormRoute> {
                val container = LocalContext.current.appContainer
                val viewModel = viewModel { FeedbackFormViewModel(createSavedStateHandle(), container.feedbackRepository) }
                FeedbackFormScreen(viewModel, onClose = back) { id ->
                    // Back on the list, which shows the new feedback on "Góp ý của tôi" (FeedbackPage's onCreated)
                    navController.previousBackStackEntry?.savedStateHandle?.set(CREATED_FEEDBACK, id)
                    back()
                }
            }
        }
    }
}

// ───── Screens with their ViewModels, built from the app container ─────

/** Result key: the feedback just sent, for the list to open. */
private const val CREATED_FEEDBACK = "createdFeedback"

@Composable
private fun FeedbackRouteScreen(
    entry: NavBackStackEntry,
    permissions: List<String>,
    userId: String?,
    navController: NavHostController,
    onBack: () -> Unit,
) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel { FeedbackListViewModel(createSavedStateHandle(), container.feedbackRepository) }
    val compact = isCompactWidth
    val created by entry.savedStateHandle.getStateFlow<String?>(CREATED_FEEDBACK, null).collectAsStateWithLifecycle()
    LaunchedEffect(created) {
        val id = created ?: return@LaunchedEffect
        entry.savedStateHandle[CREATED_FEEDBACK] = null
        viewModel.openCreated(id)
        if (compact) navController.navigate(FeedbackDetailRoute(id))
    }
    FeedbackListScreen(
        viewModel,
        onBack = onBack,
        onOpen = { id -> navController.navigate(FeedbackDetailRoute(id)) },
        onCreate = { navController.navigate(FeedbackFormRoute) },
        // Beside the list on a wide window: one ViewModel per feedback opened
        detail = { id ->
            val detail = viewModel(key = "feedback-$id") {
                FeedbackDetailViewModel(id, container.feedbackRepository, Pms.SYS_AD in permissions, userId)
            }
            FeedbackDetailScreen(detail, onBack = null)
        },
    )
}

/** Quản lý nhân sự, from Tài khoản or as the Nhân sự tab ([onBack] null). */
@Composable
private fun UsersRouteScreen(userId: String?, navController: NavHostController, onBack: (() -> Unit)?) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel { UsersViewModel(container.iamRepository, userId, createSavedStateHandle()) }
    UsersScreen(
        viewModel,
        onBack = onBack,
        onAdd = { navController.navigate(UserFormRoute(UserFormMode.Create.name)) },
        onEdit = { u -> navController.navigate(UserFormRoute(UserFormMode.Edit.name, u.id, u.username, u.fullName, u.role.id)) },
        onReset = { u -> navController.navigate(UserFormRoute(UserFormMode.Reset.name, u.id, u.username, u.fullName, u.role.id)) },
    )
}

@Composable
private fun ClassListRoute(permissions: List<String>, onAdd: () -> Unit, onOpen: (String) -> Unit) {
    val container = LocalContext.current.appContainer
    val canPickTeacher = permissions.any { it == Pms.CLS_AD || it == Pms.USER_AD }
    val canEdit = Pms.CLS_AD in permissions
    val viewModel = viewModel { ClassListViewModel(container.classRepository, canPickTeacher, container.classroomRepository, canEdit) }
    ClassListScreen(viewModel, onOpen, onAdd)
}

@Composable
private fun ClassRouteScreen(
    id: String,
    permissions: List<String>,
    navController: NavHostController,
    onBack: () -> Unit,
    onOpenExam: (String) -> Unit,
) {
    val container = LocalContext.current.appContainer
    val abilities = ClassAbilities(
        canEditClass = Pms.CLS_AD in permissions,
        canStudents = permissions.hasAny(PermissionGroups.VIEW_STUDENTS),
        canSessions = permissions.hasAny(PermissionGroups.EDIT_SESSIONS),
        canExam = Pms.EXAM_AD in permissions,
    )
    val viewModel = viewModel { ClassViewModel(id, createSavedStateHandle(), container.classroomRepository, abilities) }
    ClassScreen(
        viewModel,
        ClassLinks(
            back = onBack,
            edit = { navController.navigate(ClassFormRoute(id)) },
            addStudent = { navController.navigate(StudentFormRoute(id)) },
            importStudents = { navController.navigate(ImportRoute(ImportType.STUDENTS, id)) },
            editStudent = { st -> navController.navigate(StudentFormRoute(id, st.id, st.studentCode, st.fullName, st.dob?.take(10), st.parentPhone)) },
            openSession = { s -> navController.navigate(SessionRoute(id, s.id)) },
            openExam = onOpenExam,
            createExam = { navController.navigate(ExamFormRoute(classId = id)) },
            openGradebook = { navController.navigate(GradebookRoute(id)) },
            editExam = { examId -> navController.navigate(ExamFormRoute(examId = examId)) },
        ),
    )
}

@Composable
private fun ExamListRoute(onBack: (() -> Unit)?, permissions: List<String>, navController: NavHostController, onOpen: (String) -> Unit) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel { ExamListViewModel(container.examRepository) }
    val onCreate: ((String?) -> Unit)? = if (Pms.EXAM_AD in permissions) {
        { classId -> navController.navigate(ExamFormRoute(classId = classId)) }
    } else null
    ExamListScreen(viewModel, onOpen, onBack, onCreate)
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
    navController: NavHostController,
) {
    val container = LocalContext.current.appContainer
    val keyChanges = container.answerKeyRepository.changes
    val viewModel = viewModel {
        ExamViewModel(
            id, container.examRepository::exam, container.submissionRepository, container.gradingRepository,
            setArchived = container.classroomRepository::setExamArchived,
            exportReport = container.gradebookRepository::reportFile,
            keyChanges = keyChanges,
        )
    }
    val canReport = permissions.hasAny(PermissionGroups.VIEW_REPORT)
    val examAdmin = Pms.EXAM_AD in permissions
    val abilities = ExamAbilities(
        canGrade = permissions.hasAny(PermissionGroups.CAPTURE),
        canView = permissions.hasAny(PermissionGroups.VIEW_SUBMISSION),
        examAdmin = examAdmin,
        attendance = Pms.ATT_USER in permissions,
        canReport = canReport,
    )
    // Đáp án only with EXAM.AD or GRD.USER: the server refuses the keys to the others (the web's endless spinner)
    val keys = if (examAdmin || Pms.GRD_USER in permissions) {
        viewModel(key = "keys-$id") {
            AnswerKeyViewModel(
                id, createSavedStateHandle(), container.answerKeyRepository, canEdit = examAdmin,
                exam = viewModel.uiState.map { it.exam },
            )
        }
    } else null
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (keys != null) {
        LaunchedEffect(keys) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { keys.reload() } }
        AnswerKeyEffects(keys, onLeave = onBack)
    }
    ExamScreen(
        id, viewModel, abilities,
        // Back asks first while Đáp án has unsaved edits
        onBack = { if (keys != null) keys.requestLeave() else onBack() },
        onCapture = onOpenCapture,
        onReview = { review.queue(id) },
        onOpenPaper = { review.paper(id, it) },
        onEditExam = { navController.navigate(ExamFormRoute(examId = id)) },
        onOpenReport = { navController.navigate(ReportRoute(id)) },
        onOpenGradebook = if (permissions.hasAny(PermissionGroups.VIEW_CLASSES)) {
            { classId -> navController.navigate(GradebookRoute(classId)) }
        } else null,
        // Thống kê câu sai only with VIEW_REPORT: the stats API refuses the others
        statsTab = if (canReport) {
            {
                val stats = viewModel { StatsViewModel(id, container.gradebookRepository, keyChanges) }
                QuestionStatsTab(stats)
            }
        } else null,
        keysTab = keys?.let { vm ->
            {
                AnswerKeyTab(
                    vm,
                    openAi = { navController.navigate(AiAnswerRoute(id)) },
                    openImport = { navController.navigate(ImportRoute(ImportType.ANSWER_KEYS, id)) },
                    openDsl = { navController.navigate(ExamDslRoute(id)) },
                )
            }
        },
    )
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

/** Routes that show Bài kiểm tra, whichever tab opened it. */
private val EXAM_ROUTES = listOf(ExamRoute::class, ClassExamRoute::class, HomeExamRoute::class, CaptureExamRoute::class, OpenExamRoute::class)
