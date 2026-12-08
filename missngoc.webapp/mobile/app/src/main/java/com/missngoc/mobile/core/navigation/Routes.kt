package com.missngoc.mobile.core.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.missngoc.mobile.R
import com.missngoc.mobile.core.auth.AccountItem
import com.missngoc.mobile.core.auth.MainTab
import com.missngoc.mobile.core.auth.PermissionGroups
import com.missngoc.mobile.core.auth.Pms
import kotlinx.serialization.Serializable

// Type-safe routes, named after the web's paths (packages/core/src/routes.ts). Login and the forced password change
// are not routes: the session state decides them (see MissNgocApp), so no back stack can lead past them.

// One nested graph per bottom tab, so each tab keeps its own back stack
@Serializable data object HomeGraph
@Serializable data object ClassesGraph
@Serializable data object CaptureGraph
@Serializable data object ReviewInboxGraph
@Serializable data object ExamsGraph
@Serializable data object UsersGraph
@Serializable data object AccountGraph

// Tab roots
@Serializable data object HomeRoute // "/"
@Serializable data object ClassesRoute // "/classes"
@Serializable data object CaptureRoute // "/capture"
@Serializable data object ReviewInboxRoute // header bell
@Serializable data object ExamsRoute // "/exams"
@Serializable data object UsersTabRoute // "/admin/users", as a tab for accounts with only USER.AD

// Deeper screens. Each tab has its own route classes, so the same screen can sit in two tabs' back stacks.
/** Chụp một học sinh (web: CapturePage with a student chosen). Changing student replaces this route. */
@Serializable data class StudentCaptureRoute(
    val examId: String,
    val studentId: String,
    val lastSavedId: String? = null,
    val lastSavedName: String? = null,
)
@Serializable data class CaptureExamRoute(val id: String) // "Mở trang chấm" from Chụp bài
@Serializable data class ClassRoute(val id: String) // "/classes/:id"
@Serializable data class ClassExamRoute(val id: String) // "/exams/:id" opened from a class
@Serializable data class ExamRoute(val id: String) // "/exams/:id" opened from Danh sách bài kiểm tra
@Serializable data object HomeExamsRoute // "/exams" from the Tổng quan tile (staff have Cần duyệt in its tab's place)
@Serializable data class HomeExamRoute(val id: String) // "/exams/:id" opened from Tổng quan
@Serializable data class HomeClassRoute(val id: String) // "/classes/:id" opened from Tổng quan

// Review screens sit outside the tab graphs, so every tab can open them; the shell keeps the tab they came from
// selected. Duyệt bài is a focused task: the bottom bar is hidden.
@Serializable data class ReviewQueueRoute(val examId: String) // "/exams/:id/review"
@Serializable data class SubmissionReviewRoute(val examId: String, val submissionId: String) // "/exams/:id/review/:submissionId"

// Phase 4: forms and Buổi học also sit outside the tab graphs, opened from Lớp in Lớp học or Tổng quan. All are
// focused tasks: the bottom bar is hidden.
@Serializable data class ClassFormRoute(val id: String? = null) // "Thêm lớp học" / "Sửa lớp"
/** "Thêm học sinh vào lớp" / "Sửa": the row's values travel with the route; the API has no single-student read. */
@Serializable data class StudentFormRoute(
    val classId: String,
    val studentId: String? = null,
    val code: String? = null,
    val name: String? = null,
    val dob: String? = null,
    val phone: String? = null,
)
@Serializable data class SessionRoute(val classId: String, val sessionId: String) // "/classes/:id/sessions/:sessionId"
/**
 * "Tạo / Sửa bài kiểm tra". From Sổ điểm ("Thêm cột điểm"): [manual], starting on [date], and back to Sổ điểm after
 * saving ([openAfter] false) instead of opening the new exam.
 */
@Serializable data class ExamFormRoute(
    val examId: String? = null,
    val classId: String? = null,
    val manual: Boolean = false,
    val date: String? = null,
    val openAfter: Boolean = true,
)
@Serializable data class OpenExamRoute(val id: String) // "/exams/:id" from Buổi học, Sổ điểm, or a new exam

// Phase 5, also outside the tab graphs. Sổ điểm is a focused task (no bottom bar); Bảng điểm is not.
@Serializable data class GradebookRoute(val classId: String) // "/classes/:id/gradebook"
@Serializable data class ReportRoute(val examId: String) // "/exams/:id/report"

// Phase 6, outside the tab graphs; focused tasks (no bottom bar).
/** "Nhập từ Excel": [type] "students" for class [targetId], or "answer-keys" for exam [targetId]. */
@Serializable data class ImportRoute(val type: String, val targetId: String)
@Serializable data class AiAnswerRoute(val examId: String) // "Soạn đáp án bằng AI"
@Serializable data class ExamDslRoute(val examId: String) // "Soạn đề bằng ExamDSL" ("/exams/:id/dsl")

// Phase 7. Góp ý's detail and form sit in the Tài khoản graph; the account and role forms sit outside the tab graphs,
// since Quản lý nhân sự opens from Tài khoản or from its own tab. Forms and the matrix are focused tasks.
@Serializable data class FeedbackDetailRoute(val id: String) // the web's FeedbackDrawer
@Serializable data object FeedbackFormRoute // "Gửi góp ý / báo lỗi"
/** "Cấp tài khoản" ([mode] create), "Sửa tài khoản" (edit) or "Đặt lại mật khẩu" (reset); the row travels along. */
@Serializable data class UserFormRoute(
    val mode: String,
    val userId: String? = null,
    val username: String = "",
    val fullName: String = "",
    val roleId: String? = null,
)
@Serializable data class RoleRoute(val id: String) // "Quyền của vai trò …": the permission matrix
@Serializable data object RoleFormRoute // "Tạo vai trò"

// Under Tài khoản
@Serializable data object AccountRoute
@Serializable data object ChangePasswordRoute // "/change-password", opened voluntarily
@Serializable data object UsersRoute // "/admin/users"
@Serializable data object RolesRoute // "/admin/roles"
@Serializable data object AiAdminRoute // "/admin/ai"
@Serializable data object ReportTemplateRoute // "/admin/report-template"
@Serializable data object GradebookSettingsRoute // "/admin/gradebook-settings"
@Serializable data object AuditRoute // "/admin/audit-logs"
@Serializable data object FeedbackRoute // "/feedback"

/** What a bottom tab opens and how it looks. */
data class TabDestination(
    val graph: Any,
    val root: Any,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
)

val MainTab.destination: TabDestination
    get() = when (this) {
        MainTab.Home -> TabDestination(HomeGraph, HomeRoute, R.string.tab_home, R.drawable.ic_appstore)
        MainTab.Classes -> TabDestination(ClassesGraph, ClassesRoute, R.string.tab_classes, R.drawable.ic_team)
        MainTab.Capture -> TabDestination(CaptureGraph, CaptureRoute, R.string.tab_capture, R.drawable.ic_camera)
        MainTab.ReviewInbox -> TabDestination(ReviewInboxGraph, ReviewInboxRoute, R.string.tab_review, R.drawable.ic_bell)
        MainTab.Exams -> TabDestination(ExamsGraph, ExamsRoute, R.string.tab_exams, R.drawable.ic_file_text)
        MainTab.Users -> TabDestination(UsersGraph, UsersTabRoute, R.string.tab_users, R.drawable.ic_team)
        MainTab.Account -> TabDestination(AccountGraph, AccountRoute, R.string.tab_account, R.drawable.ic_user)
    }

/** Screens reachable from Tài khoản: route, title, icon, permission. */
data class AccountDestination(val route: Any?, @StringRes val title: Int, @DrawableRes val icon: Int)

val AccountItem.destination: AccountDestination
    get() = when (this) {
        AccountItem.Users -> AccountDestination(UsersRoute, R.string.title_users, R.drawable.ic_user)
        AccountItem.Roles -> AccountDestination(RolesRoute, R.string.title_roles, R.drawable.ic_safety)
        AccountItem.AiAdmin -> AccountDestination(AiAdminRoute, R.string.title_ai_admin, R.drawable.ic_spark)
        AccountItem.ReportTemplate -> AccountDestination(ReportTemplateRoute, R.string.title_report_template, R.drawable.ic_bg_colors)
        AccountItem.GradebookSettings -> AccountDestination(GradebookSettingsRoute, R.string.title_gradebook_settings, R.drawable.ic_table)
        AccountItem.AuditLogs -> AccountDestination(AuditRoute, R.string.title_audit, R.drawable.ic_audit)
        AccountItem.Feedback -> AccountDestination(FeedbackRoute, R.string.title_feedback, R.drawable.ic_comment)
        AccountItem.Guide -> AccountDestination(null, R.string.guide_title, R.drawable.ic_question_circle)
        AccountItem.Reload -> AccountDestination(null, R.string.reload_data, R.drawable.ic_reload)
        AccountItem.ChangePassword -> AccountDestination(ChangePasswordRoute, R.string.change_password_title, R.drawable.ic_key)
        AccountItem.Logout -> AccountDestination(null, R.string.logout, R.drawable.ic_logout)
    }

/** Permission of each route that needs one; a route opened without it shows "Không có quyền". */
fun requiredFor(route: Any): List<String> = when (route) {
    is StudentCaptureRoute -> PermissionGroups.CAPTURE
    is ClassRoute -> PermissionGroups.VIEW_CLASSES
    is CaptureExamRoute, is ClassExamRoute, is ExamRoute, is HomeExamRoute, HomeExamsRoute -> PermissionGroups.VIEW_EXAMS
    is HomeClassRoute -> PermissionGroups.VIEW_CLASSES
    is ReviewQueueRoute -> PermissionGroups.CAPTURE
    is SubmissionReviewRoute -> PermissionGroups.VIEW_SUBMISSION
    is ClassFormRoute, is StudentFormRoute -> listOf(Pms.CLS_AD)
    is SessionRoute -> PermissionGroups.VIEW_CLASSES
    is ExamFormRoute -> PermissionGroups.EDIT_EXAMS
    is OpenExamRoute -> PermissionGroups.VIEW_EXAMS
    is GradebookRoute -> PermissionGroups.VIEW_CLASSES
    is ReportRoute -> PermissionGroups.VIEW_REPORT
    is ImportRoute -> listOf(if (route.type == "students") Pms.CLS_AD else Pms.EXAM_AD)
    is AiAnswerRoute, is ExamDslRoute -> listOf(Pms.EXAM_AD)
    is UserFormRoute, is RoleRoute, RoleFormRoute -> PermissionGroups.USERS
    HomeRoute -> MainTab.Home.required
    ClassesRoute -> MainTab.Classes.required
    CaptureRoute, ReviewInboxRoute -> PermissionGroups.CAPTURE
    ExamsRoute -> PermissionGroups.VIEW_EXAMS
    UsersTabRoute, UsersRoute, RolesRoute -> PermissionGroups.USERS
    AiAdminRoute, ReportTemplateRoute, GradebookSettingsRoute, AuditRoute -> PermissionGroups.SYSTEM
    else -> emptyList()
}
