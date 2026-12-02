package com.missngoc.mobile

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.missngoc.mobile.core.auth.MainTab
import com.missngoc.mobile.core.auth.Pms
import com.missngoc.mobile.core.auth.accountGroupsFor
import com.missngoc.mobile.core.auth.tabLayoutFor
import com.missngoc.mobile.core.designsystem.components.BottomTab
import com.missngoc.mobile.core.designsystem.components.MissNgocBottomBar
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.navigation.destination
import com.missngoc.mobile.data.remote.AuthUser
import com.missngoc.mobile.feature.login.LoginContent
import com.missngoc.mobile.feature.login.LoginErrors
import com.missngoc.mobile.feature.login.LoginUiState
import com.missngoc.mobile.feature.shell.AccountContent
import com.missngoc.mobile.feature.shell.AccountUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The bottom bar and Tài khoản follow permissions; Login shows the web's field messages. */
@RunWith(AndroidJUnit4::class)
class ShellUiTest {
    @get:Rule
    val compose = createComposeRule()

    private fun bar(permissions: List<String>, selected: MainTab, onSelect: (MainTab) -> Unit = {}) {
        val layout = tabLayoutFor(permissions)
        val toTab = { tab: MainTab -> BottomTab(tab, tab.destination.label, tab.destination.icon) }
        compose.setContent {
            MissNgocTheme {
                MissNgocBottomBar(layout.tabs.map(toTab), layout.center?.let(toTab), selected, { onSelect(it.route as MainTab) })
            }
        }
    }

    @Test
    fun staffBarHasCenterCaptureAndReviewInbox() {
        var chosen: MainTab? = null
        bar(listOf(Pms.CLS_AD, Pms.ATT_USER, Pms.GRD_USER, Pms.RPT_AD), MainTab.Capture) { chosen = it }
        compose.onNodeWithText("Chụp bài").assertIsSelected()
        compose.onNodeWithText("Cần duyệt").performClick()
        assertEquals(MainTab.ReviewInbox, chosen)
    }

    @Test
    fun teacherBarHasExamsAndNoCapture() {
        bar(listOf(Pms.ATT_USER, Pms.RPT_USER), MainTab.Home)
        compose.onNodeWithText("Bài kiểm tra").assertExists()
        compose.onNodeWithText("Chụp bài").assertDoesNotExist()
        compose.onNodeWithText("Cần duyệt").assertDoesNotExist()
    }

    @Test
    fun teacherAccountHasNoAdministration() {
        val teacher = AuthUser("u2", "minh", "Trần Minh", "Teacher", listOf(Pms.ATT_USER, Pms.RPT_USER), false)
        compose.setContent {
            MissNgocTheme { AccountContent(AccountUiState(teacher, accountGroupsFor(teacher.permissions)), {}, {}, {}, {}) }
        }
        compose.onNodeWithText("Trần Minh").assertExists()
        compose.onNodeWithText("Góp ý & báo lỗi").assertExists()
        compose.onNodeWithText("Đổi mật khẩu").assertExists()
        compose.onNodeWithText("Quản lý nhân sự").assertDoesNotExist()
        compose.onNodeWithText("Nhật ký thao tác").assertDoesNotExist()
    }

    @Test
    fun loginShowsFieldMessages() {
        compose.setContent {
            MissNgocTheme {
                LoginContent(
                    LoginUiState(errors = LoginErrors(R.string.username_required, R.string.password_required)),
                    expired = false, serverUrl = "http://test/", {}, {}, {}, {},
                )
            }
        }
        compose.onNodeWithText("Nhập tên đăng nhập").assertExists()
        compose.onNodeWithText("Nhập mật khẩu").assertExists()
        compose.onNodeWithText("Quên mật khẩu? Liên hệ Admin").assertExists()
    }
}
