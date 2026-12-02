package com.missngoc.mobile.core.auth

import com.missngoc.mobile.core.auth.AccountItem.AiAdmin
import com.missngoc.mobile.core.auth.AccountItem.AuditLogs
import com.missngoc.mobile.core.auth.AccountItem.ChangePassword
import com.missngoc.mobile.core.auth.AccountItem.Feedback
import com.missngoc.mobile.core.auth.AccountItem.GradebookSettings
import com.missngoc.mobile.core.auth.AccountItem.Guide
import com.missngoc.mobile.core.auth.AccountItem.Logout
import com.missngoc.mobile.core.auth.AccountItem.Reload
import com.missngoc.mobile.core.auth.AccountItem.ReportTemplate
import com.missngoc.mobile.core.auth.AccountItem.Roles
import com.missngoc.mobile.core.auth.AccountItem.Users
import com.missngoc.mobile.core.auth.MainTab.Account
import com.missngoc.mobile.core.auth.MainTab.Capture
import com.missngoc.mobile.core.auth.MainTab.Classes
import com.missngoc.mobile.core.auth.MainTab.Exams
import com.missngoc.mobile.core.auth.MainTab.Home
import com.missngoc.mobile.core.auth.MainTab.ReviewInbox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bottom bar, Tài khoản and first screen for the default roles of packages/core/src/permissions.ts. */
class PermissionsTest {
    private val admin = listOf(Pms.SYS_AD, Pms.USER_AD, Pms.CLS_AD, Pms.ATT_USER, Pms.EXAM_AD, Pms.GRD_USER, Pms.RPT_AD, Pms.RPT_USER)
    private val staff = listOf(Pms.CLS_AD, Pms.ATT_USER, Pms.GRD_USER, Pms.RPT_AD) // Giáo vụ
    private val teacher = listOf(Pms.ATT_USER, Pms.RPT_USER) // Giáo viên
    private val usersOnly = listOf(Pms.USER_AD)

    @Test
    fun adminAndStaffGetCenterCaptureAndReviewInbox() {
        for (permissions in listOf(admin, staff)) {
            val layout = tabLayoutFor(permissions)
            assertEquals(listOf(Home, Classes, ReviewInbox, Account), layout.tabs)
            assertEquals(Capture, layout.center)
        }
    }

    @Test
    fun teacherGetsFlatBarWithExams() {
        val layout = tabLayoutFor(teacher)
        assertEquals(listOf(Home, Classes, Exams, Account), layout.tabs)
        assertNull(layout.center)
    }

    @Test
    fun accountWithOnlyUserAdminGetsStaffTab() {
        val layout = tabLayoutFor(usersOnly)
        assertEquals(listOf(MainTab.Users, Account), layout.tabs)
        assertNull(layout.center)
    }

    @Test
    fun accountWithoutPermissionsHasOnlyAccount() {
        assertEquals(TabLayout(listOf(Account), null), tabLayoutFor(emptyList()))
        assertEquals(Account, startTabFor(emptyList()))
    }

    @Test
    fun captureAccountsOpenOnCaptureOthersOnFirstTab() {
        assertEquals(Capture, startTabFor(admin))
        assertEquals(Capture, startTabFor(staff))
        assertEquals(Capture, startTabFor(listOf(Pms.GRD_USER)))
        assertEquals(Home, startTabFor(teacher))
        assertEquals(MainTab.Users, startTabFor(usersOnly))
    }

    @Test
    fun reviewInboxNeedsGradingNotJustViewingExams() {
        // The web's bell would lead an EXAM.AD-only account to "Không có quyền"; the app shows Bài kiểm tra there
        val layout = tabLayoutFor(listOf(Pms.EXAM_AD))
        assertFalse(ReviewInbox in layout.all)
        assertTrue(Exams in layout.tabs)
    }

    @Test
    fun adminSeesEveryAccountGroupInWebOrder() {
        val groups = accountGroupsFor(admin)
        assertEquals(listOf(AccountGroup.Staff, AccountGroup.System, AccountGroup.Support, AccountGroup.Mine), groups.map { it.first })
        assertEquals(listOf(Users, Roles), groups[0].second)
        assertEquals(listOf(AiAdmin, ReportTemplate, GradebookSettings, AuditLogs), groups[1].second)
        assertEquals(listOf(Feedback, Guide), groups[2].second)
        assertEquals(listOf(Reload, ChangePassword, Logout), groups[3].second)
    }

    @Test
    fun staffAndTeacherSeeOnlySupportAndOwnAccount() {
        for (permissions in listOf(staff, teacher)) {
            assertEquals(listOf(AccountGroup.Support, AccountGroup.Mine), accountGroupsFor(permissions).map { it.first })
        }
    }

    @Test
    fun groupsMatchTheWeb() {
        assertEquals(listOf(Pms.EXAM_AD, Pms.GRD_USER, Pms.RPT_AD, Pms.RPT_USER, Pms.CLS_AD, Pms.ATT_USER), PermissionGroups.VIEW_EXAMS)
        assertEquals(listOf(Pms.GRD_USER, Pms.EXAM_AD, Pms.RPT_AD, Pms.RPT_USER), PermissionGroups.VIEW_SUBMISSION)
        assertEquals(listOf(Pms.ATT_USER, Pms.GRD_USER), PermissionGroups.EDIT_SESSIONS)
        assertTrue(emptyList<String>().hasAny(emptyList()))
        assertFalse(teacher.hasAny(PermissionGroups.CAPTURE))
    }
}
