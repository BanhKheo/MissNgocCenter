package com.missngoc.mobile.feature.phase7

import androidx.lifecycle.SavedStateHandle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.data.remote.RoleRowDto
import com.missngoc.mobile.feature.admin.LoginDetails
import com.missngoc.mobile.feature.admin.RoleMatrixViewModel
import com.missngoc.mobile.feature.admin.RoleSaved
import com.missngoc.mobile.feature.admin.RolesViewModel
import com.missngoc.mobile.feature.admin.UserFormMode
import com.missngoc.mobile.feature.admin.UserFormViewModel
import com.missngoc.mobile.feature.admin.UserSaved
import com.missngoc.mobile.feature.admin.UsersViewModel
import com.missngoc.mobile.feature.assistant.AssistantViewModel
import com.missngoc.mobile.feature.feedback.FeedbackDetailViewModel
import com.missngoc.mobile.feature.feedback.FeedbackFormViewModel
import com.missngoc.mobile.feature.feedback.FeedbackListViewModel
import com.missngoc.mobile.feature.feedback.FeedbackScope
import com.missngoc.mobile.feature.feedback.FeedbackSent
import com.missngoc.mobile.data.remote.AssistantStatusDto
import com.missngoc.mobile.testing.FakeAssistant
import com.missngoc.mobile.testing.FakeFeedback
import com.missngoc.mobile.testing.FakeIam
import com.missngoc.mobile.testing.feedbackRow
import com.missngoc.mobile.testing.userRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** Góp ý, Trợ lý AI, Quản lý nhân sự and Vai trò ViewModels against in-memory servers. */
@OptIn(ExperimentalCoroutinesApi::class)
class Phase7ViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun <T> TestScope.collect(flow: Flow<T>): MutableList<T> {
        val list = mutableListOf<T>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { list += it } }
        return list
    }

    // ───── Góp ý: danh sách ─────

    @Test
    fun `feedback list loads mine, then the whole centre, with the unread dot`() = runTest {
        val server = FakeFeedback(
            (1..25).map { FakeFeedback.FeedbackRow(feedbackRow("m$it", unread = it == 1)) } +
                FakeFeedback.FeedbackRow(feedbackRow("o1"), mine = false),
        )
        server.unreadCount = 1
        val vm = FeedbackListViewModel(SavedStateHandle(), server)
        collect(vm.uiState)
        advanceUntilIdle()
        assertEquals(20, vm.uiState.value.page.items.size)
        assertEquals(25, vm.uiState.value.page.total)
        assertEquals(1, vm.uiState.value.unread)
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(25, vm.uiState.value.page.items.size)

        vm.setScope(FeedbackScope.All)
        advanceUntilIdle()
        assertEquals("all", server.queries.last().first.scope)
        assertEquals(26, vm.uiState.value.page.total)
    }

    @Test
    fun `search runs on the search key, filters at once`() = runTest {
        val server = FakeFeedback(listOf(FakeFeedback.FeedbackRow(feedbackRow("1")), FakeFeedback.FeedbackRow(feedbackRow("2"))))
        val vm = FeedbackListViewModel(SavedStateHandle(), server)
        collect(vm.uiState)
        advanceUntilIdle()
        val before = server.queries.size
        vm.setText("Lỗi 2")
        advanceUntilIdle()
        assertEquals(before, server.queries.size) // typing alone does not search
        vm.search()
        vm.setStatus("NEW")
        vm.setType("BUG")
        advanceUntilIdle()
        val filter = server.queries.last().first
        assertEquals("Lỗi 2", filter.keyword)
        assertEquals("NEW", filter.status)
        assertEquals("BUG", filter.type)
        assertTrue(vm.uiState.value.filtered)
        vm.clearFilters()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.filtered)
        assertEquals("", vm.uiState.value.text)
    }

    @Test
    fun `a new feedback opens on Gop y cua toi`() = runTest {
        val vm = FeedbackListViewModel(SavedStateHandle(), FakeFeedback())
        collect(vm.uiState)
        vm.setScope(FeedbackScope.All)
        advanceUntilIdle()
        vm.openCreated("f-new")
        advanceUntilIdle()
        assertEquals(FeedbackScope.Mine, vm.uiState.value.scope)
        assertEquals("f-new", vm.uiState.value.selectedId)
    }

    // ───── Góp ý: chi tiết ─────

    @Test
    fun `opening a feedback marks it read and reloads the list`() = runTest {
        val server = FakeFeedback(listOf(FakeFeedback.FeedbackRow(feedbackRow("1", unread = true))))
        server.unreadCount = 1
        val list = FeedbackListViewModel(SavedStateHandle(), server)
        collect(list.uiState)
        advanceUntilIdle()
        assertEquals(1, list.uiState.value.unread)
        val queries = server.queries.size

        val detail = FeedbackDetailViewModel("1", server, canAdmin = false, meId = "u1")
        advanceUntilIdle()
        assertEquals("Lỗi 1", detail.uiState.value.detail?.title)
        assertEquals(0, list.uiState.value.unread)
        assertTrue(server.queries.size > queries)
    }

    @Test
    fun `reply is sent trimmed and the box empties`() = runTest {
        val server = FakeFeedback()
        val vm = FeedbackDetailViewModel("1", server, canAdmin = true, meId = "u9")
        advanceUntilIdle()
        vm.setReply("  Đã sửa  ")
        vm.send()
        advanceUntilIdle()
        assertEquals(listOf("1" to "Đã sửa"), server.replies)
        assertEquals("", vm.uiState.value.reply)
        assertEquals(1, vm.uiState.value.detail?.replies?.size)
    }

    @Test
    fun `only SYS AD changes the status`() = runTest {
        val server = FakeFeedback()
        val staff = FeedbackDetailViewModel("1", server, canAdmin = false, meId = "u1")
        advanceUntilIdle()
        staff.setStatus("DONE")
        advanceUntilIdle()
        assertTrue(server.statuses.isEmpty())

        val admin = FeedbackDetailViewModel("1", server, canAdmin = true, meId = "u9")
        val events = collect(admin.events)
        advanceUntilIdle()
        admin.setStatus("DONE")
        advanceUntilIdle()
        assertEquals(listOf("1" to "DONE"), server.statuses)
        assertEquals("DONE", admin.uiState.value.detail?.status)
        assertEquals(listOf<UiText>(UiText.Res(R.string.fb_status_changed)), events)
    }

    // ───── Góp ý: gửi ─────

    private val photo1 = PickedFile("content://media/1", "a.jpg")
    private val photo2 = PickedFile("content://media/2", "big.jpg")

    @Test
    fun `form checks, sends, then each photo, at most five`() = runTest {
        val server = FakeFeedback()
        val vm = FeedbackFormViewModel(SavedStateHandle(), server)
        val events = collect(vm.events)
        vm.send()
        advanceUntilIdle()
        assertEquals(R.string.fb_title_required, vm.uiState.value.titleError)
        assertTrue(server.created.isEmpty())

        vm.setType("SUGGESTION")
        vm.setTitle("Thêm nút")
        vm.setContent("Thêm nút Sửa cho bài kiểm tra")
        vm.addPhotos((1..7).map { PickedFile("content://media/$it", "$it.jpg") })
        assertEquals(5, vm.uiState.value.photos.size)
        assertFalse(vm.uiState.value.canAddPhoto)
        vm.send()
        advanceUntilIdle()
        assertEquals(Triple("SUGGESTION", "Thêm nút", "Thêm nút Sửa cho bài kiểm tra"), server.created.single())
        assertEquals(5, server.images.size)
        assertEquals(listOf(FeedbackSent("f-new", UiText.Res(R.string.fb_sent))), events)
    }

    @Test
    fun `a failed photo does not lose the feedback`() = runTest {
        val server = FakeFeedback()
        server.failPhotos = setOf("big.jpg")
        val vm = FeedbackFormViewModel(SavedStateHandle(), server)
        val events = collect(vm.events)
        vm.setTitle("Lỗi ảnh")
        vm.setContent("Không gửi được ảnh")
        vm.addPhotos(listOf(photo1, photo2))
        vm.send()
        advanceUntilIdle()
        assertEquals(listOf("f-new" to "a.jpg"), server.images)
        assertEquals(UiText.Res(R.string.fb_sent_photos_failed_reason, listOf(1, "Không kết nối được máy chủ. Kiểm tra Wi-Fi và địa chỉ máy chủ.")), events.single().message)
    }

    @Test
    fun `a refused feedback keeps the input and shows the reason`() = runTest {
        val server = FakeFeedback()
        server.failCreate = IOException()
        val handle = SavedStateHandle()
        val vm = FeedbackFormViewModel(handle, server)
        vm.setTitle("Lỗi ảnh")
        vm.setContent("Không gửi được ảnh")
        vm.addPhotos(listOf(photo1))
        vm.send()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.error)
        // The fields survive process death
        val again = FeedbackFormViewModel(handle, server)
        assertEquals("Lỗi ảnh", again.uiState.value.title)
        assertEquals(listOf(photo1), again.uiState.value.photos)
    }

    // ───── Trợ lý AI ─────

    @Test
    fun `chat sends the last 20 messages and shows the reply`() = runTest {
        val server = FakeAssistant()
        val vm = AssistantViewModel(server, MutableStateFlow("u1"))
        collect(vm.uiState)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.enabled)
        repeat(11) { i ->
            vm.send("Câu $i")
            advanceUntilIdle()
        }
        assertEquals(22, vm.uiState.value.messages.size)
        assertEquals(20, server.sent.last().size)
        assertEquals("Câu 10", server.sent.last().last().content)
        assertFalse(vm.uiState.value.busy)

        vm.reset()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.messages.isEmpty())
    }

    @Test
    fun `an error shows and the status is asked again`() = runTest {
        val server = FakeAssistant()
        server.fail = IOException()
        server.statusAfterError = AssistantStatusDto(enabled = true, paused = true)
        val vm = AssistantViewModel(server, MutableStateFlow("u1"))
        collect(vm.uiState)
        vm.setText("Cách xuất điểm?")
        vm.send()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.error)
        assertEquals(1, server.statusChecks)
        assertTrue(vm.uiState.value.paused)
        // Paused: nothing more goes out
        vm.send("Lần nữa")
        advanceUntilIdle()
        assertEquals(1, server.sent.size)
    }

    @Test
    fun `the chat goes when the account changes`() = runTest {
        val user = MutableStateFlow<String?>("u1")
        val vm = AssistantViewModel(FakeAssistant(), user)
        collect(vm.uiState)
        vm.send("Xin chào")
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.messages.size)
        user.value = null
        advanceUntilIdle()
        assertTrue(vm.uiState.value.messages.isEmpty())
    }

    // ───── Quản lý nhân sự ─────

    @Test
    fun `users search after typing, never lock yourself, lock asks first`() = runTest {
        val server = FakeIam(users = listOf(userRow("me"), userRow("a"), userRow("b", status = "BANNED")))
        val vm = UsersViewModel(server, meId = "me")
        val events = collect(vm.events)
        collect(vm.uiState)
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.page.items.size)

        vm.search("user.a")
        advanceTimeBy(100)
        assertEquals(3, vm.uiState.value.page.items.size)
        advanceUntilIdle()
        assertEquals(listOf("a"), vm.uiState.value.page.items.map { it.id })

        vm.askLock(userRow("me"))
        advanceUntilIdle()
        assertNull(vm.uiState.value.confirmLock)
        vm.askLock(userRow("a"))
        advanceUntilIdle()
        assertEquals("a", vm.uiState.value.confirmLock?.id)
        vm.confirmLock()
        advanceUntilIdle()
        assertTrue("status:a:BANNED" in server.calls)
        vm.unlock(userRow("b", status = "BANNED"))
        advanceUntilIdle()
        assertTrue("status:b:ACTIVE" in server.calls)
        assertEquals(listOf<UiText>(UiText.Res(R.string.user_locked), UiText.Res(R.string.user_unlocked)), events)
    }

    @Test
    fun `create starts with a random password and ends with the login details`() = runTest {
        val server = FakeIam()
        val vm = UserFormViewModel(UserFormMode.Create, null, "", "", null, SavedStateHandle(), server)
        advanceUntilIdle()
        assertEquals(10, vm.uiState.value.password.length)
        vm.save()
        assertEquals(R.string.user_username_required, vm.uiState.value.usernameError)
        assertEquals(R.string.user_role_required, vm.uiState.value.roleError)

        vm.setUsername("GiaoVu Lan")
        vm.setFullName("Nguyễn Thị Lan")
        vm.setRole("r-STAFF")
        val first = vm.uiState.value.password
        vm.newPassword()
        val password = vm.uiState.value.password
        assertTrue(first != password || password.length == 10)
        vm.save()
        advanceUntilIdle()
        assertEquals("create:giaovulan:Nguyễn Thị Lan:r-STAFF:10", server.calls.last())
        assertEquals(LoginDetails("giaovulan", password), vm.uiState.value.done)
    }

    @Test
    fun `edit saves name and role, reset shows the new password`() = runTest {
        val server = FakeIam()
        val edit = UserFormViewModel(UserFormMode.Edit, "u2", "user.2", "Người 2", "r-STAFF", SavedStateHandle(), server)
        val events = collect(edit.events)
        edit.setRole("r-ADMIN")
        edit.save()
        advanceUntilIdle()
        assertEquals("update:u2:Người 2:r-ADMIN", server.calls.last())
        assertEquals(listOf(UserSaved(UiText.Res(R.string.saved_done))), events)

        val reset = UserFormViewModel(UserFormMode.Reset, "u2", "user.2", "Người 2", null, SavedStateHandle(), server)
        reset.setPassword("short")
        reset.save()
        assertEquals(R.string.user_password_short, reset.uiState.value.passwordError)
        reset.setPassword("abcdefgh")
        reset.save()
        advanceUntilIdle()
        assertEquals("reset:u2:8", server.calls.last())
        assertEquals(LoginDetails("user.2", "abcdefgh"), reset.uiState.value.done)
    }

    // ───── Vai trò và quyền ─────

    @Test
    fun `roles delete asks first and shows the server's refusal`() = runTest {
        val staff = RoleRowDto("r2", "STAFF", isSystem = true)
        val custom = RoleRowDto("r3", "GIAOVU_GIAOVIEN", userCount = 1)
        val server = FakeIam(roles = listOf(staff, custom))
        val vm = RolesViewModel(server)
        val events = collect(vm.events)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.roles.size)
        vm.askDelete(staff)
        assertNull(vm.uiState.value.confirmDelete)
        vm.askDelete(custom)
        server.fail = IOException()
        vm.confirmDelete()
        advanceUntilIdle()
        assertTrue(events.single() is UiText.Raw)
        server.fail = null
        vm.askDelete(custom)
        vm.confirmDelete()
        advanceUntilIdle()
        assertEquals(UiText.Res(R.string.role_deleted), events.last())
        assertEquals(listOf("STAFF"), vm.uiState.value.roles.map { it.name })
    }

    @Test
    fun `matrix loads the role, tracks changes and saves`() = runTest {
        val server = FakeIam()
        val vm = RoleMatrixViewModel("r2", SavedStateHandle(), server)
        val events = collect(vm.events)
        advanceUntilIdle()
        assertEquals(listOf("CLS.AD"), vm.uiState.value.selected)
        assertFalse(vm.uiState.value.dirty)
        vm.toggle("ATT.USER")
        assertTrue(vm.uiState.value.dirty)
        vm.toggle("ATT.USER")
        assertFalse(vm.uiState.value.dirty)
        vm.toggle("ATT.USER")
        vm.save()
        advanceUntilIdle()
        assertEquals("updateRole:r2:Giáo vụ:CLS.AD,ATT.USER", server.calls.last())
        assertEquals(listOf(RoleSaved(UiText.Res(R.string.role_saved))), events)
    }

    @Test
    fun `ADMIN is read only`() = runTest {
        val server = FakeIam()
        server.detail = { id -> FakeIam().detail(id).copy(name = "ADMIN", editable = false) }
        val vm = RoleMatrixViewModel("r1", SavedStateHandle(), server)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.editable)
        vm.toggle("ATT.USER")
        vm.save()
        advanceUntilIdle()
        assertEquals(listOf("CLS.AD"), vm.uiState.value.selected)
        assertTrue(server.calls.none { it.startsWith("updateRole") })
    }

    @Test
    fun `create role checks the name and sends the matrix`() = runTest {
        val server = FakeIam()
        val vm = RoleMatrixViewModel(null, SavedStateHandle(), server)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.save()
        assertEquals(R.string.role_name_required, vm.uiState.value.nameError)
        vm.setName("giao vu")
        vm.setDescription("Giáo vụ kiêm giáo viên")
        vm.toggle("CLS.AD")
        assertTrue(vm.uiState.value.dirty)
        vm.save()
        advanceUntilIdle()
        assertEquals("createRole:GIAO_VU:Giáo vụ kiêm giáo viên:CLS.AD", server.calls.last())
        assertEquals(listOf(RoleSaved(UiText.Res(R.string.role_created))), events)
    }
}
