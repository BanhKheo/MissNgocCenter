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

// ───── Screens with their ViewModels, built from the app container ─────

/** Result key: the feedback just sent, for the list to open. */
internal const val CREATED_FEEDBACK = "createdFeedback"

@Composable
internal fun FeedbackRouteScreen(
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
internal fun UsersRouteScreen(userId: String?, navController: NavHostController, onBack: (() -> Unit)?) {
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
internal fun ClassListRoute(permissions: List<String>, onAdd: () -> Unit, onOpen: (String) -> Unit) {
    val container = LocalContext.current.appContainer
    val canPickTeacher = permissions.any { it == Pms.CLS_AD || it == Pms.USER_AD }
    val canEdit = Pms.CLS_AD in permissions
    val viewModel = viewModel { ClassListViewModel(container.classRepository, canPickTeacher, container.classroomRepository, canEdit) }
    ClassListScreen(viewModel, onOpen, onAdd)
}

@Composable
internal fun ClassRouteScreen(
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
internal fun ExamListRoute(onBack: (() -> Unit)?, permissions: List<String>, navController: NavHostController, onOpen: (String) -> Unit) {
    val container = LocalContext.current.appContainer
    val viewModel = viewModel { ExamListViewModel(container.examRepository) }
    val onCreate: ((String?) -> Unit)? = if (Pms.EXAM_AD in permissions) {
        { classId -> navController.navigate(ExamFormRoute(classId = classId)) }
    } else null
    ExamListScreen(viewModel, onOpen, onBack, onCreate)
}

/** Opens Bài cần duyệt and Duyệt bài from any tab. */
internal class ReviewLinks(val queue: (examId: String) -> Unit, val paper: (examId: String, submissionId: String) -> Unit)

@Composable
internal fun ExamRouteScreen(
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
internal fun HomeRouteScreen(permissions: List<String>, userName: String, actions: HomeActions) {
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
internal fun StudentCaptureRouteScreen(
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
internal fun Guarded(route: Any, permissions: List<String>, onBack: (() -> Unit)?, content: @Composable () -> Unit) {
    if (permissions.hasAny(requiredFor(route))) content() else NoPermissionScreen(onBack)
}
