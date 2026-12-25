package com.missngoc.mobile

import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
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
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.AiInfoDto
import com.missngoc.mobile.data.remote.AiPreviewDto
import com.missngoc.mobile.data.remote.AiResultDto
import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.AnswerKeyItemDto
import com.missngoc.mobile.data.remote.ClassRef
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.ExamPart
import com.missngoc.mobile.data.remote.ImportColumnDto
import com.missngoc.mobile.data.remote.ImportErrorDto
import com.missngoc.mobile.data.remote.ImportPreviewDto
import com.missngoc.mobile.data.remote.ImportRowDto
import com.missngoc.mobile.data.remote.ImportSpecDto
import com.missngoc.mobile.data.remote.ImportSummaryDto
import com.missngoc.mobile.data.remote.KeySaveResult
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.data.repository.AnswerKeySource
import com.missngoc.mobile.feature.answerkeys.AiAnswerActions
import com.missngoc.mobile.feature.answerkeys.AiAnswerContent
import com.missngoc.mobile.feature.answerkeys.AiAnswerUiState
import com.missngoc.mobile.feature.answerkeys.AnswerKeyContent
import com.missngoc.mobile.feature.answerkeys.AnswerKeyDialogs
import com.missngoc.mobile.feature.answerkeys.AnswerKeyEvent
import com.missngoc.mobile.feature.answerkeys.AnswerKeyViewModel
import com.missngoc.mobile.feature.answerkeys.actions
import com.missngoc.mobile.feature.classes.ClassAbilities
import com.missngoc.mobile.feature.classes.ClassActions
import com.missngoc.mobile.feature.classes.ClassContent
import com.missngoc.mobile.feature.classes.ClassLinks
import com.missngoc.mobile.feature.classes.ClassUiState
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.feature.exams.ExamAbilities
import com.missngoc.mobile.feature.exams.ExamActions
import com.missngoc.mobile.feature.exams.ExamContent
import com.missngoc.mobile.feature.exams.ExamUiState
import com.missngoc.mobile.feature.imports.ImportActions
import com.missngoc.mobile.feature.imports.ImportContent
import com.missngoc.mobile.feature.imports.ImportType
import com.missngoc.mobile.feature.imports.ImportUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase 6 screens in a portrait phone window and a landscape one: Đáp án with its real view model over an in-memory
 * server (the web's AnswerKeyPanel.test.tsx as taps), Nhập từ Excel, Soạn đáp án bằng AI, and the tab on Bài kiểm tra.
 */
@RunWith(AndroidJUnit4::class)
class Phase6UiTest {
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

    // ───── Đáp án ─────

    private val exam = ExamDto(
        id = "e1", title = "Unit 1", examDate = "2026-10-16", gradingMode = "AI", questionCount = 2, maxScore = 10.0,
        status = "OPEN", classRef = ClassRef("c1", "Starters 3A"), counts = mapOf("total" to 0), options = "ABCD",
    )

    private fun key(code: String, vararg letters: String) =
        AnswerKeyGridDto(code, letters.mapIndexed { i, l -> AnswerKeyItemDto(i + 1, "choice", listOf(l), 5.0) })

    /** The keys of one exam in memory; it records each save. */
    private class Server(vararg keys: AnswerKeyGridDto) : AnswerKeySource {
        private val _changes = MutableStateFlow(0)
        override val changes: StateFlow<Int> = _changes
        var keys = keys.toList()
        val saves = mutableListOf<Pair<String, List<List<String>>>>()

        override suspend fun keys(examId: String) = keys

        override suspend fun save(examId: String, code: String, items: List<AnswerKeyItemDto>): KeySaveResult {
            saves += code to items.map { it.correct }
            keys = (keys.filter { it.versionCode != code } + AnswerKeyGridDto(code, items)).sortedBy { it.versionCode }
            _changes.update { it + 1 }
            return KeySaveResult()
        }

        override suspend fun delete(examId: String, code: String) {}
    }

    private var panel by mutableStateOf<AnswerKeyViewModel?>(null)
    private val messages = mutableListOf<UiText>()

    private fun newPanel(server: Server): AnswerKeyViewModel {
        val vm = AnswerKeyViewModel("e1", SavedStateHandle(), server, canEdit = true, exam = MutableStateFlow(exam))
        scope.launch { vm.events.collect { if (it is AnswerKeyEvent.Message) messages += it.text } }
        vm.reload()
        return vm
    }

    @Composable
    private fun Panel() {
        val vm = panel ?: return
        val state by vm.uiState.collectAsStateWithLifecycle()
        AnswerKeyContent(state, vm.actions(openAi = {}, openImport = {}))
        AnswerKeyDialogs(state, vm::confirmVersion, vm::dismissVersion, vm::confirmDelete, vm::dismissDelete)
    }

    /** Runs [steps] on a fresh panel in a portrait window, then on another in a landscape one. */
    private fun inBothWindows(makeServer: () -> Server, steps: (Server) -> Unit) {
        var server = makeServer()
        panel = newPanel(server)
        show(portrait) { Panel() }
        waitForGrid()
        steps(server)
        server = makeServer()
        messages.clear()
        window = landscape
        panel = newPanel(server)
        waitForGrid()
        steps(server)
    }

    private fun waitForGrid() = compose.waitUntil(5_000) { panel?.uiState?.value?.grid?.isNotEmpty() == true }

    private fun bubble(q: Int, letter: String) = compose.onNodeWithContentDescription("Câu $q, đáp án $letter")

    private fun pickVersion(label: String) {
        compose.onNodeWithContentDescription("Mã đề").performClick()
        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
    }

    private fun startNewVersion(code: String) {
        pickVersion("+ Thêm mã đề mới")
        bubble(1, "A").performClick()
        bubble(2, "B").performClick()
        compose.onNodeWithContentDescription("Mã đề mới").performTextInput(code)
        compose.waitForIdle()
    }

    @Test
    fun newVersionKeepsWhatWasTyped() = inBothWindows({ Server(key("101", "C", "D")) }) {
        startNewVersion("102")
        bubble(1, "A").assertIsOn()
        bubble(2, "B").assertIsOn()
    }

    @Test
    fun newCodeSavesUnderThatCode() = inBothWindows({ Server(key("101", "C", "D")) }) { server ->
        startNewVersion("102")
        compose.onNodeWithText("Lưu đáp án").performClick()
        compose.waitUntil(5_000) { server.saves.isNotEmpty() }
        assertEquals("102" to listOf(listOf("A"), listOf("B")), server.saves.single())
        compose.waitUntil(5_000) { panel?.uiState?.value?.version == "102" }
        compose.onNodeWithText("Mã đề 102").assertIsDisplayed()
    }

    @Test
    fun existingCodeIsRefused() = inBothWindows({ Server(key("101", "C", "D")) }) { server ->
        startNewVersion("101")
        compose.onNodeWithText("Lưu đáp án").performClick()
        compose.waitUntil(5_000) { messages.isNotEmpty() }
        assertEquals(UiText.Res(R.string.keys_code_exists, listOf("101")), messages.single())
        assertTrue(server.saves.isEmpty())
    }

    @Test
    fun switchingVersionsLoadsThatVersion() = inBothWindows({ Server(key("101", "C", "D"), key("102", "A", "B")) }) {
        bubble(1, "C").assertIsOn()
        pickVersion("Mã đề 102")
        bubble(1, "A").assertIsOn()
        bubble(2, "B").assertIsOn()
        bubble(1, "C").assertIsOff()
    }

    @Test
    fun editingThenSwitchingAsksFirst() = inBothWindows({ Server(key("101", "C", "D"), key("102", "A", "B")) }) {
        bubble(1, "B").performClick()
        compose.onNodeWithText("Có thay đổi chưa lưu").assertIsDisplayed()
        pickVersion("Mã đề 102")
        compose.onNodeWithText("Nếu đổi mã đề bây giờ, các đáp án đang sửa sẽ mất.").assertIsDisplayed()
        compose.onNodeWithText("Ở lại").performClick()
        bubble(1, "B").assertIsOn()
    }

    @Test
    fun textQuestionsAndQuickPaste() = inBothWindows({ Server(key("101", "C", "D")) }) {
        compose.onNodeWithContentDescription("Câu 2: Điền từ").performClick()
        compose.onNodeWithContentDescription("Câu 2, đáp án đúng").performTextInput("eight hours")
        compose.onNodeWithContentDescription("Câu 2: + đáp án đúng khác").performClick()
        compose.onNodeWithContentDescription("Câu 2, cách viết đúng khác 1").performTextInput("8 hours")
        compose.waitForIdle()
        assertEquals("eight hours / 8 hours", panel!!.uiState.value.grid[1].text)
        compose.onNodeWithContentDescription("Câu 2: xoá cách viết 1").performClick()
        compose.onNodeWithContentDescription("Câu 2: đổi sang A–D").performClick()
        // Now empty: its number is red and read as missing
        compose.onNodeWithContentDescription("Câu 2, chưa có đáp án").assertExists()

        compose.onNodeWithText("Dán nhanh đáp án").performClick()
        compose.onNodeWithContentDescription("Dán nhanh đáp án").performTextInput("1A 2B")
        compose.onNodeWithText("Điền").performClick()
        compose.waitForIdle()
        bubble(1, "A").assertIsOn()
        bubble(2, "B").assertIsOn()
    }

    @Test
    fun viewOnlyHasNoEditing() {
        val vm = AnswerKeyViewModel("e1", SavedStateHandle(), Server(key("101", "C", "D")), canEdit = false, exam = MutableStateFlow(exam))
        vm.reload()
        bothWindows({
            val state by vm.uiState.collectAsStateWithLifecycle()
            AnswerKeyContent(state, vm.actions({}, {}))
        }) {
            compose.waitUntil(5_000) { vm.uiState.value.grid.isNotEmpty() }
            bubble(1, "C").assertIsOn().assertIsNotEnabled()
            compose.onNodeWithText("Lưu đáp án").assertDoesNotExist()
            compose.onNodeWithText("Soạn đáp án bằng AI").assertDoesNotExist()
            compose.onNodeWithContentDescription("Mã đề").assertDoesNotExist()
        }
    }

    @Test
    fun examPartsNameTheGroups() {
        val parts = listOf(ExamPart("Part 1", "choice", 1, 1, 4.0, firstQ = 1, lastQ = 1), ExamPart("Part 2", "text", 1, 1, 6.0, firstQ = 2, lastQ = 2))
        val vm = AnswerKeyViewModel("e1", SavedStateHandle(), Server(key("101", "C", "D")), canEdit = true, exam = MutableStateFlow(exam.copy(structure = parts)))
        vm.reload()
        bothWindows({
            val state by vm.uiState.collectAsStateWithLifecycle()
            AnswerKeyContent(state, vm.actions({}, {}))
        }) {
            compose.waitUntil(5_000) { vm.uiState.value.grid.isNotEmpty() }
            compose.onNodeWithText("Part 2 · câu 1–1 · Điền từ · 6 điểm").assertExists()
            compose.onNodeWithText("2 câu · lựa chọn A, B, C, D · thang điểm 10 · đã điền 2/2").assertIsDisplayed()
        }
    }

    // ───── Bài kiểm tra ─────

    @Test
    fun keysTabOnlyWhenGiven() {
        var withKeys by mutableStateOf(false)
        bothWindows({
            ExamContent(
                ExamUiState(exam = exam, rows = emptyList(), loading = false), ExamAbilities(canGrade = true), false, {}, ExamActions(),
                keysTab = if (withKeys) ({ Text("Nội dung đáp án") }) else null,
            )
        }) {
            withKeys = false
            compose.waitForIdle()
            compose.onNodeWithText("Đáp án").assertDoesNotExist()
            withKeys = true
            compose.waitForIdle()
            compose.onNodeWithText("Đáp án").performClick()
            compose.onNodeWithText("Nội dung đáp án").assertIsDisplayed()
        }
    }

    // ───── Nhập từ Excel ─────

    private val spec = ImportSpecDto(
        type = "students", title = "Học sinh",
        columns = listOf(ImportColumnDto("Họ tên", true, "Chữ", listOf("Nguyễn An", "Trần Bình")), ImportColumnDto("SĐT phụ huynh", false, "10 số", listOf("0901234567", ""))),
        rules = listOf("Mỗi dòng một học sinh"), prompt = "Prompt", privacyNote = "Không dán thông tin nhạy cảm",
    )

    private val preview = ImportPreviewDto(
        type = "students", headers = listOf("Họ tên", "Mã HS"),
        rows = listOf(
            ImportRowDto(2, mapOf("Họ tên" to "Nguyễn An", "Mã HS" to "HS1"), action = "update"),
            ImportRowDto(3, mapOf("Họ tên" to "", "Mã HS" to "HS2"), listOf(ImportErrorDto("Họ tên", "Đang để trống"))),
        ),
        summary = ImportSummaryDto(total = 2, valid = 1, invalid = 1, update = 1),
    )

    @Test
    fun importShowsFormatThenPreviewWithErrorsFirst() {
        var chosen = 0
        var state by mutableStateOf(ImportUiState(ImportType.STUDENTS, spec = spec))
        bothWindows({ ImportContent(state, ImportActions(chooseFile = { chosen++ })) }) {
            compose.onNodeWithText("Nhập từ Excel: Học sinh").assertIsDisplayed()
            compose.onNodeWithText("File cần đúng định dạng sau").assertIsDisplayed()
            compose.onNodeWithText("Nguyễn An · Trần Bình").assertExists()
            compose.onNodeWithText("Tải file mẫu").assertExists()
            compose.onNodeWithText("Lưu").assertIsNotEnabled()
        }
        compose.onNodeWithText("Chọn file .xlsx / .csv").performScrollTo().performClick()
        assertEquals(1, chosen)

        state = state.copy(file = PickedFile("content://x", "lop.xlsx"), preview = preview)
        compose.waitForIdle()
        compose.onNodeWithText("Đã chọn: lop.xlsx. Chọn file khác để kiểm tra lại").assertExists()
        compose.onNodeWithText("Lỗi 1").assertExists()
        compose.onNodeWithText("Cập nhật 1").assertExists()
        compose.onNodeWithText("Còn dòng lỗi nên chưa lưu được. Sửa file rồi chọn lại.").assertExists()
        compose.onNodeWithText("Họ tên: Đang để trống").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Lưu").assertIsNotEnabled()

        state = state.copy(preview = preview.copy(rows = preview.rows.take(1), summary = ImportSummaryDto(1, 1), canSave = true))
        compose.waitForIdle()
        compose.onNodeWithText("File hợp lệ. Bấm Lưu để lưu.").assertExists()
        compose.onNodeWithText("Lưu 1 dòng").assertIsEnabled()
    }

    @Test
    fun answerKeyImportShowsTheKeysToCheck() {
        val keys = listOf(AnswerKeyGridDto("101", listOf(AnswerKeyItemDto(1, "choice", listOf("C")), AnswerKeyItemDto(2, "text", listOf("twice")))))
        bothWindows({
            ImportContent(
                ImportUiState(ImportType.ANSWER_KEYS, spec = spec.copy(title = "Đáp án"), preview = ImportPreviewDto(canSave = true, summary = ImportSummaryDto(2, 2, create = 2), extra = keys)),
                ImportActions(),
            )
        }) {
            compose.onNodeWithText("Dò lại với đáp án giấy trước khi lưu").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("2-twice").assertExists()
            // Answer keys never show "Tạo mới"
            compose.onNodeWithText("Tạo mới 2").assertDoesNotExist()
        }
    }

    // ───── Soạn đáp án bằng AI ─────

    @Test
    fun aiPreviewShowsPartsAndKeys() {
        var applied = 0
        val ai = AiPreviewDto(
            result = AiResultDto(
                info = AiInfoDto("Unit 1", 10.0, 2, "Phiếu ô", "ABCD"),
                parts = listOf(ExamPart("Part 1", "text", 1, 3, 3.0, readAt = "ô bên phải", firstQ = 1, lastQ = 3)),
                questionCount = 3,
                keys = listOf(AnswerKeyGridDto("", listOf(AnswerKeyItemDto(1, "text", listOf("a", "b", "c", "d"))))),
                warnings = listOf("Câu 3 có hai đáp án"),
            ),
        )
        bothWindows({
            AiAnswerContent(AiAnswerUiState(exam = exam, prompt = "Prompt mẫu AI", preview = ai), AiAnswerActions(apply = { applied++ }))
        }) {
            compose.onNodeWithText("Soạn đáp án bằng AI (Gemini, ChatGPT)").assertIsDisplayed()
            compose.onNodeWithText("Số câu đổi từ 2 thành 3").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Đọc đáp án ở: ô bên phải").assertExists()
            compose.onNodeWithText("Đáp án mã đề chung (1 câu) — dò lại với đáp án giấy").performScrollTo().performClick()
            compose.onNodeWithText("1-[a/b/c…]").assertExists()
            compose.onNodeWithText("Đáp án mã đề chung (1 câu) — dò lại với đáp án giấy").performClick()
        }
        compose.onNodeWithText("Bỏ kết quả này").performScrollTo().assertIsDisplayed()
        assertEquals(0, applied)
    }

    @Test
    fun aiErrorsBlockSaving() {
        val bad = AiPreviewDto(result = AiResultDto(errors = listOf("Thiếu bảng Đáp án")))
        bothWindows({ AiAnswerContent(AiAnswerUiState(exam = exam, prompt = "P", preview = bad), AiAnswerActions()) }) {
            compose.onNodeWithText("Chưa lưu được, cần sửa trong file / bảng rồi đọc lại\n• Thiếu bảng Đáp án").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun classStudentsOfferImportForEditorsOnly() {
        var opened = 0
        val cls = ClassDto(id = "c1", name = "Starters 3A", level = "Starters", status = "ACTIVE", studentCount = 0, examCount = 0, code = "ST3A")
        var canEdit by mutableStateOf(true)
        bothWindows({
            val state = ClassUiState(
                abilities = ClassAbilities(canEditClass = canEdit, canStudents = true),
                today = "2026-11-24", cls = cls, students = emptyList(), sessions = emptyList(), exams = emptyList(), loading = false,
            )
            ClassContent(state, ClassLinks(importStudents = { opened++ }), ClassActions())
        }) {
            canEdit = true
            compose.waitForIdle()
            compose.onNodeWithText("Nhập từ Excel").assertIsDisplayed()
            canEdit = false
            compose.waitForIdle()
            compose.onNodeWithText("Nhập từ Excel").assertDoesNotExist()
        }
        canEdit = true
        compose.waitForIdle()
        compose.onNodeWithText("Nhập từ Excel").performClick()
        assertEquals(1, opened)
    }
}
