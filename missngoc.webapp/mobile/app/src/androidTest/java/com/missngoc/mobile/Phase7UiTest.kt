package com.missngoc.mobile

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import com.missngoc.mobile.core.designsystem.previewWindow
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.AssistantStatusDto
import com.missngoc.mobile.data.remote.ChatMessage
import com.missngoc.mobile.data.remote.FeedbackDetailDto
import com.missngoc.mobile.data.remote.FeedbackListDto
import com.missngoc.mobile.data.remote.FeedbackReplyDto
import com.missngoc.mobile.data.remote.FeedbackRowDto
import com.missngoc.mobile.data.remote.PermissionGroupDto
import com.missngoc.mobile.data.remote.PermissionItemDto
import com.missngoc.mobile.data.remote.PersonRef
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.data.remote.RoleRef
import com.missngoc.mobile.data.remote.UserRowDto
import com.missngoc.mobile.data.repository.AssistantSource
import com.missngoc.mobile.data.repository.FeedbackFilter
import com.missngoc.mobile.data.repository.FeedbackSource
import com.missngoc.mobile.feature.admin.LoginDetails
import com.missngoc.mobile.feature.admin.LoginDetailsDialog
import com.missngoc.mobile.feature.admin.RoleMatrixActions
import com.missngoc.mobile.feature.admin.RoleMatrixContent
import com.missngoc.mobile.feature.admin.RoleMatrixUiState
import com.missngoc.mobile.feature.admin.UserFormContent
import com.missngoc.mobile.feature.admin.UserFormMode
import com.missngoc.mobile.feature.admin.UserFormUiState
import com.missngoc.mobile.feature.admin.UsersActions
import com.missngoc.mobile.feature.admin.UsersContent
import com.missngoc.mobile.feature.admin.UsersUiState
import com.missngoc.mobile.feature.assistant.AssistantActions
import com.missngoc.mobile.feature.assistant.AssistantChat
import com.missngoc.mobile.feature.assistant.AssistantViewModel
import com.missngoc.mobile.feature.common.PageState
import com.missngoc.mobile.feature.feedback.FeedbackDetailActions
import com.missngoc.mobile.feature.feedback.FeedbackDetailContent
import com.missngoc.mobile.feature.feedback.FeedbackDetailUiState
import com.missngoc.mobile.feature.feedback.FeedbackFormActions
import com.missngoc.mobile.feature.feedback.FeedbackFormContent
import com.missngoc.mobile.feature.feedback.FeedbackFormViewModel
import com.missngoc.mobile.feature.feedback.FeedbackListActions
import com.missngoc.mobile.feature.feedback.FeedbackListContent
import com.missngoc.mobile.feature.feedback.FeedbackListUiState
import com.missngoc.mobile.feature.feedback.FeedbackScope
import com.missngoc.mobile.feature.feedback.FeedbackSent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody

/**
 * Phase 7 screens in a portrait phone window and a landscape one: Góp ý (list, detail, form with a refused photo),
 * Trợ lý AI with its real view model, Quản lý nhân sự and the read-only matrix of ADMIN.
 */
@RunWith(AndroidJUnit4::class)
class Phase7UiTest {
    @get:Rule
    val compose = createComposeRule()

    private val portrait = previewWindow(411, 891)
    private val landscape = previewWindow(891, 411)
    private var window by mutableStateOf(previewWindow(411, 891))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @After
    fun tearDown() = scope.cancel()

    private fun show(size: WindowSizeClass, content: @Composable () -> Unit) {
        window = size
        compose.setContent {
            MissNgocTheme { CompositionLocalProvider(LocalWindowSizeClass provides window) { content() } }
        }
    }

    private fun bothWindows(content: @Composable () -> Unit, check: () -> Unit) {
        show(portrait, content)
        check()
        window = landscape
        compose.waitForIdle()
        check()
    }

    // ───── Góp ý & báo lỗi ─────

    private val lan = PersonRef("u1", "Nguyễn Thị Lan")

    private fun row(id: String, unread: Boolean = false, images: Int = 0) = FeedbackRowDto(
        id, "BUG", "Lỗi $id", "Nội dung", "IN_PROGRESS", lan, imageCount = images, createdAt = "2026-12-01T02:00:00.000Z", unread = unread,
    )

    @Test
    fun feedbackListShowsTabsDotTagsAndAuthorOnlyForTheCentre() {
        var state by mutableStateOf(
            FeedbackListUiState(page = PageState(listOf(row("1", unread = true, images = 2), row("2")), total = 2, page = 1, loading = false), unread = 1),
        )
        bothWindows({ FeedbackListContent(state, FeedbackListActions(), onBack = {}) }) {
            compose.onNodeWithText("Góp ý của tôi ●").assertIsDisplayed()
            compose.onNodeWithText("Cả trung tâm").assertIsDisplayed()
            compose.onNodeWithText("● Lỗi 1").assertIsDisplayed()
            compose.onAllNodesWithText("Đang xử lý")[0].assertIsDisplayed()
            compose.onNodeWithContentDescription("Có ảnh").assertIsDisplayed()
            compose.onAllNodesWithText("Nguyễn Thị Lan", substring = true).assertCountEquals(0)
        }
        state = state.copy(scope = FeedbackScope.All)
        compose.onAllNodesWithText("Nguyễn Thị Lan", substring = true)[0].assertIsDisplayed()
    }

    @Test
    fun feedbackEmptyTextsFollowTheTab() {
        var state by mutableStateOf(FeedbackListUiState(page = PageState(emptyList(), page = 1, loading = false)))
        show(portrait) { FeedbackListContent(state, FeedbackListActions(), onBack = {}) }
        compose.onNodeWithText("Bạn chưa gửi góp ý nào").assertIsDisplayed()
        state = state.copy(scope = FeedbackScope.All)
        compose.onNodeWithText("Chưa có góp ý nào").assertIsDisplayed()
    }

    @Test
    fun wideFeedbackShowsTheDetailBesideTheList() {
        show(landscape) {
            FeedbackListContent(
                FeedbackListUiState(page = PageState(listOf(row("1")), total = 1, page = 1, loading = false), selectedId = "1"),
                FeedbackListActions(),
                onBack = {},
                detail = { id -> androidx.compose.material3.Text("Chi tiết $id") },
            )
        }
        compose.onNodeWithText("Chi tiết 1").assertIsDisplayed()
    }

    private fun detail(replies: List<FeedbackReplyDto> = emptyList()) = FeedbackDetailDto(
        "1", "SUGGESTION", "Thêm nút Sửa", "Nội dung góp ý", "NEW", lan, "2026-12-01T02:00:00.000Z", canReply = true, replies = replies,
    )

    @Test
    fun statusSelectorOnlyForSysAd() {
        var state by mutableStateOf(FeedbackDetailUiState(loading = false, detail = detail(), canAdmin = false, meId = "u1"))
        bothWindows({ FeedbackDetailContent(state, FeedbackDetailActions(), onBack = {}) }) {
            compose.onNodeWithText("Chưa có phản hồi. Quản trị hệ thống sẽ trả lời tại đây.").assertIsDisplayed()
            compose.onAllNodesWithContentDescription("Trạng thái").assertCountEquals(0)
            compose.onNodeWithText("Trả lời thêm...").assertIsDisplayed()
        }
        state = state.copy(canAdmin = true, meId = "a1")
        compose.onNodeWithContentDescription("Trạng thái").assertExists()
        compose.onNodeWithText("Viết phản hồi...").assertIsDisplayed()
    }

    @Test
    fun repliesFromAdminsAreTagged() {
        val reply = FeedbackReplyDto("r1", "Đã nhận, cảm ơn bạn", "2026-12-01T03:00:00.000Z", PersonRef("a1", "Quản trị viên"), fromAuthor = false)
        show(portrait) {
            FeedbackDetailContent(FeedbackDetailUiState(loading = false, detail = detail(listOf(reply)), meId = "u1"), FeedbackDetailActions(), onBack = {})
        }
        compose.onNodeWithText("Phản hồi (1)").assertIsDisplayed()
        compose.onNodeWithText("Quản trị").assertIsDisplayed()
        compose.onNodeWithText("Đã nhận, cảm ơn bạn").assertIsDisplayed()
    }

    /** Feedback in memory; photos named "big…" are refused as the server does above 15 MB. */
    private class Feedback : FeedbackSource {
        override val unread: StateFlow<Int> = MutableStateFlow(0)
        override val changes: StateFlow<Int> = MutableStateFlow(0)
        val photos = mutableListOf<String>()
        override suspend fun list(filter: FeedbackFilter, page: Int) = FeedbackListDto()
        override suspend fun item(id: String) = throw UnsupportedOperationException()
        override suspend fun reply(id: String, content: String) = throw UnsupportedOperationException()
        override suspend fun setStatus(id: String, status: String) = throw UnsupportedOperationException()
        override suspend fun create(type: String, title: String, content: String) = "f9"
        override suspend fun addImage(id: String, photo: PickedFile) {
            if (photo.name.startsWith("big")) throw retrofit2.HttpException(
                retrofit2.Response.error<Unit>(
                    413,
                    """{"statusCode":413,"message":"Ảnh quá lớn, tối đa 15 MB"}""".toResponseBody("application/json".toMediaType()),
                ),
            )
            photos += photo.name
        }
        override suspend fun refreshUnread() {}
    }

    @Test
    fun feedbackFormChecksThenSendsAndARefusedPhotoKeepsTheFeedback() {
        val server = Feedback()
        val vm = FeedbackFormViewModel(SavedStateHandle(), server)
        val sent = mutableListOf<FeedbackSent>()
        scope.launch { vm.events.collect { sent += it } }
        bothWindows({
            val state by vm.uiState.collectAsStateWithLifecycle()
            FeedbackFormContent(
                state,
                FeedbackFormActions(vm::setType, vm::setTitle, vm::setContent, vm::addPhotos, vm::removePhoto, vm::send),
                onClose = {},
                onPickPhotos = { vm.addPhotos(listOf(PickedFile("content://m/1", "a.jpg"), PickedFile("content://m/2", "big.jpg"))) },
            )
        }) {
            compose.onNodeWithText("Gửi góp ý / báo lỗi").assertIsDisplayed()
            compose.onNodeWithText("Ảnh minh hoạ (tối đa 5)").performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("Gửi").performClick()
        compose.onNodeWithText("Nhập tiêu đề").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tiêu đề").performTextInput("Lỗi ảnh")
        compose.onNodeWithContentDescription("Nội dung").performTextInput("Không gửi được ảnh lớn")
        compose.onNodeWithText("Thêm ảnh").performScrollTo().performClick()
        compose.onNodeWithText("Gửi").performClick()
        compose.waitUntil(5_000) { sent.isNotEmpty() }
        assertEquals(listOf("a.jpg"), server.photos)
        val message = sent.single().message.resolve(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext)
        assertEquals("Đã gửi góp ý, nhưng 1 ảnh không tải lên được: Ảnh quá lớn, tối đa 15 MB", message)
    }

    // ───── Trợ lý AI ─────

    private class Assistant(paused: Boolean = false) : AssistantSource {
        override val status = MutableStateFlow<AssistantStatusDto?>(AssistantStatusDto(enabled = true, paused = paused))
        override suspend fun refreshStatus() {}
        override suspend fun chat(messages: List<ChatMessage>) = "Vào Lớp → Lịch học → Tạo buổi học."
    }

    private fun chat(vm: AssistantViewModel) = @Composable {
        val state by vm.uiState.collectAsStateWithLifecycle()
        AssistantChat(state, AssistantActions(vm::setText, { q -> if (q == null) vm.send() else vm.send(q) }, vm::reset), "Nguyễn Thị Lan", onClose = {})
    }

    @Test
    fun chatWelcomeSuggestionAndNewChat() {
        val vm = AssistantViewModel(Assistant(), MutableStateFlow("u1"))
        bothWindows(chat(vm)) {
            compose.onNodeWithContentDescription("Mình giúp gì được cho bạn?").assertIsDisplayed()
            compose.onNodeWithContentDescription("Cách tạo các buổi học theo lịch của lớp?").assertIsEnabled()
        }
        compose.onAllNodesWithContentDescription("Lan!", substring = true)[0].assertExists()
        compose.onNodeWithContentDescription("Cách tạo các buổi học theo lịch của lớp?").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Vào Lớp → Lịch học → Tạo buổi học.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Cách tạo các buổi học theo lịch của lớp?").assertIsDisplayed()
        compose.onNodeWithText("Trò chuyện mới").performClick()
        compose.onNodeWithContentDescription("Mình giúp gì được cho bạn?").assertIsDisplayed()
    }

    @Test
    fun chatSendsATypedQuestion() {
        val vm = AssistantViewModel(Assistant(), MutableStateFlow("u1"))
        show(portrait, chat(vm))
        compose.onNodeWithContentDescription("Gửi").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Câu hỏi cho Trợ lý AI").performTextInput("Tạo buổi học?")
        compose.onNodeWithContentDescription("Gửi").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Vào Lớp → Lịch học → Tạo buổi học.").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(vm.uiState.value.messages.size == 2)
    }

    @Test
    fun pausedChatDisablesInput() {
        val vm = AssistantViewModel(Assistant(paused = true), MutableStateFlow("u1"))
        bothWindows(chat(vm)) {
            compose.onNodeWithText("Trợ lý đã chạm ngân sách tháng này, tạm dừng đến đầu tháng sau.").assertIsDisplayed()
            compose.onNodeWithContentDescription("Câu hỏi cho Trợ lý AI").assertIsNotEnabled()
            compose.onNodeWithContentDescription("Cách xuất bảng điểm ra Excel?").assertIsNotEnabled()
        }
    }

    // ───── Quản lý nhân sự ─────

    private fun user(id: String, name: String, status: String = "ACTIVE", role: String = "STAFF") =
        UserRowDto(id, "user.$id", name, status, lastLoginAt = null, role = RoleRef("r-$role", role))

    @Test
    fun usersCannotLockThemselves() {
        val state = UsersUiState(meId = "me", page = PageState(listOf(user("me", "Quản trị", role = "ADMIN"), user("a", "Trần Minh")), total = 2, page = 1, loading = false))
        bothWindows({ UsersContent(state, UsersActions(), onBack = {}) }) {
            compose.onNodeWithText("Bạn").assertIsDisplayed()
            compose.onNodeWithText("ADMIN").assertIsDisplayed()
            compose.onAllNodesWithText("Hoạt động")[0].assertIsDisplayed()
        }
        compose.onNodeWithContentDescription("Thao tác với user.me").performClick()
        compose.onNodeWithText("Đặt lại mật khẩu").assertIsDisplayed()
        compose.onAllNodesWithText("Khoá").assertCountEquals(0)
        // Close the menu by choosing an item (a no-op here): on API 17 images the popup never takes window focus,
        // so Espresso.pressBack times out and a raw Back key closes the activity instead
        compose.onNodeWithText("Đặt lại mật khẩu").performClick()
        compose.onNodeWithContentDescription("Thao tác với user.a").performClick()
        compose.onNodeWithText("Khoá").assertIsDisplayed()
    }

    @Test
    fun userFormsShowTheirFields() {
        var state by mutableStateOf(UserFormUiState(UserFormMode.Create, password = "abcdefghjk", submitted = true))
        bothWindows({ UserFormContent(state, com.missngoc.mobile.feature.admin.UserFormActions(), onClose = {}, onDone = {}) }) {
            compose.onNodeWithText("Cấp tài khoản").assertIsDisplayed()
            compose.onNodeWithText("Nhập tên đăng nhập").assertIsDisplayed()
            compose.onNodeWithText("Tạo ngẫu nhiên").performScrollTo().assertIsDisplayed()
        }
        state = UserFormUiState(UserFormMode.Edit, target = "user.a", fullName = "Trần Minh")
        compose.onNodeWithText("Sửa tài khoản user.a").assertIsDisplayed()
        compose.onNodeWithText("Đổi vai trò có hiệu lực ngay, không cần đăng nhập lại").assertIsDisplayed()
        compose.onAllNodesWithText("Tạo ngẫu nhiên").assertCountEquals(0)
        state = UserFormUiState(UserFormMode.Reset, target = "user.a", password = "abcdefghjk")
        compose.onNodeWithText("Đặt lại mật khẩu cho user.a").assertIsDisplayed()
        compose.onNodeWithText("Sao chép").assertIsDisplayed()
    }

    @Test
    fun loginDetailsDialogShowsThePassword() {
        show(portrait) { LoginDetailsDialog(LoginDetails("giaovu.lan", "Ab3dEf7hJk"), onCopy = {}, onClose = {}) }
        compose.onNodeWithText("Gửi thông tin đăng nhập cho người dùng").assertIsDisplayed()
        compose.onNodeWithText("giaovu.lan", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Ab3dEf7hJk", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Lần đầu đăng nhập, người dùng phải đổi mật khẩu này.").assertIsDisplayed()
    }

    // ───── Vai trò và quyền ─────

    @Test
    fun adminMatrixIsReadOnly() {
        val groups = listOf(PermissionGroupDto("g1", "Hệ thống", listOf(PermissionItemDto("p1", "SYS.AD", "Mẫu bảng điểm", isInRole = true))))
        val admin = RoleMatrixUiState("r1").loaded("ADMIN", "Chủ trung tâm", groups, listOf("SYS.AD"), editable = false)
        bothWindows({ RoleMatrixContent(admin, RoleMatrixActions(), onClose = {}) }) {
            compose.onNodeWithText("Quyền của vai trò ADMIN").assertIsDisplayed()
            compose.onNodeWithText("SYS.AD — Mẫu bảng điểm").performScrollTo().assertIsNotEnabled()
            compose.onNodeWithText("Lưu").assertIsNotEnabled()
        }
    }
}
