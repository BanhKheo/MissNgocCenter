package com.missngoc.mobile.core.auth

/**
 * Permission codes and groups, as in packages/core/src/permissions.ts and apps/web/src/auth/permissions.ts.
 * The server decides; the app only hides what is not allowed, like the web's `isRender={false}`.
 */
object Pms {
    const val SYS_AD = "SYS.AD"
    const val USER_AD = "USER.AD"
    const val CLS_AD = "CLS.AD"
    const val ATT_USER = "ATT.USER"
    const val EXAM_AD = "EXAM.AD"
    const val GRD_USER = "GRD.USER"
    const val RPT_AD = "RPT.AD"
    const val RPT_USER = "RPT.USER"
}

/** Groups shared by menu, routes and pages: same lists as the web. */
object PermissionGroups {
    val VIEW_EXAMS = listOf(Pms.EXAM_AD, Pms.GRD_USER, Pms.RPT_AD, Pms.RPT_USER, Pms.CLS_AD, Pms.ATT_USER)
    val VIEW_CLASSES = listOf(Pms.CLS_AD, Pms.ATT_USER, Pms.EXAM_AD, Pms.GRD_USER, Pms.RPT_AD, Pms.RPT_USER)
    val VIEW_REPORT = listOf(Pms.RPT_AD, Pms.RPT_USER)

    /** View a graded paper of one student. */
    val VIEW_SUBMISSION = listOf(Pms.GRD_USER, Pms.EXAM_AD) + VIEW_REPORT

    /**
     * The student list of a class (GET classes/:id/students). Not ATT.USER: the server refuses it, so a teacher with
     * only ATT.USER sees Lớp without the Học sinh tab.
     */
    val VIEW_STUDENTS = listOf(Pms.CLS_AD, Pms.EXAM_AD, Pms.GRD_USER, Pms.RPT_AD, Pms.RPT_USER)

    /** Create and edit exams: EXAM.AD; ATT.USER for manual exams (the server checks which). */
    val EDIT_EXAMS = listOf(Pms.EXAM_AD, Pms.ATT_USER)

    /** Attendance, homework, sessions, manual scores. */
    val EDIT_SESSIONS = listOf(Pms.ATT_USER, Pms.GRD_USER)

    /** Take and upload photos of answer sheets. */
    val CAPTURE = listOf(Pms.GRD_USER)

    val USERS = listOf(Pms.USER_AD)
    val SYSTEM = listOf(Pms.SYS_AD)
}

/** True when [required] is empty (everyone signed in) or any of its codes is granted. */
fun Collection<String>.hasAny(required: Collection<String>): Boolean = required.isEmpty() || required.any { it in this }

/** Bottom bar tabs (UI-SCREENS.md section 1). */
enum class MainTab(val required: List<String>) {
    Home(PermissionGroups.VIEW_EXAMS + PermissionGroups.VIEW_CLASSES),
    Classes(PermissionGroups.VIEW_CLASSES),
    Capture(PermissionGroups.CAPTURE),
    ReviewInbox(PermissionGroups.CAPTURE), // Cần duyệt: only GRD.USER, since the papers open in review
    Exams(PermissionGroups.VIEW_EXAMS), // in place of Cần duyệt for accounts without GRD.USER
    Users(PermissionGroups.USERS), // in place of Tổng quan when neither Tổng quan nor Lớp học is allowed
    Account(emptyList()),
}

/** Side tabs in order, left to right, and the raised center tab (null: a flat bar without notch). */
data class TabLayout(val tabs: List<MainTab>, val center: MainTab?) {
    val all: List<MainTab> get() = tabs + listOfNotNull(center)
}

fun tabLayoutFor(permissions: Collection<String>): TabLayout {
    val home = permissions.hasAny(MainTab.Home.required)
    val classes = permissions.hasAny(MainTab.Classes.required)
    val capture = permissions.hasAny(PermissionGroups.CAPTURE)
    val tabs = buildList {
        if (home) add(MainTab.Home)
        if (classes) add(MainTab.Classes)
        if (!home && !classes && permissions.hasAny(PermissionGroups.USERS)) add(MainTab.Users)
        when {
            capture -> add(MainTab.ReviewInbox)
            permissions.hasAny(PermissionGroups.VIEW_EXAMS) -> add(MainTab.Exams)
        }
        add(MainTab.Account)
    }
    return TabLayout(tabs, center = if (capture) MainTab.Capture else null)
}

/** Accounts that photograph papers open on Chụp bài, as on the web's phone layout; others on the first tab. */
fun startTabFor(permissions: Collection<String>): MainTab {
    val layout = tabLayoutFor(permissions)
    return layout.center ?: layout.tabs.first()
}

/** Tài khoản screen: the web's left menu items that have no tab, its account menu, in the web's order. */
enum class AccountGroup { Staff, System, Support, Mine }

enum class AccountItem(val group: AccountGroup, val required: List<String>) {
    Users(AccountGroup.Staff, PermissionGroups.USERS),
    Roles(AccountGroup.Staff, PermissionGroups.USERS),
    AiAdmin(AccountGroup.System, PermissionGroups.SYSTEM),
    ReportTemplate(AccountGroup.System, PermissionGroups.SYSTEM),
    GradebookSettings(AccountGroup.System, PermissionGroups.SYSTEM),
    AuditLogs(AccountGroup.System, PermissionGroups.SYSTEM),
    Feedback(AccountGroup.Support, emptyList()),
    Guide(AccountGroup.Support, emptyList()),
    Reload(AccountGroup.Mine, emptyList()),
    ChangePassword(AccountGroup.Mine, emptyList()),
    Logout(AccountGroup.Mine, emptyList()),
}

/** Allowed items by group; groups left empty disappear. */
fun accountGroupsFor(permissions: Collection<String>): List<Pair<AccountGroup, List<AccountItem>>> =
    AccountItem.entries
        .filter { permissions.hasAny(it.required) }
        .groupBy { it.group }
        .toList()
        .sortedBy { it.first.ordinal }
