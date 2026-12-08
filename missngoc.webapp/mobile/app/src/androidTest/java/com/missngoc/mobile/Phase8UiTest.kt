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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import com.missngoc.mobile.core.designsystem.previewWindow
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.AiFeatureUsage
import com.missngoc.mobile.data.remote.AiSettingsDto
import com.missngoc.mobile.data.remote.AiUsageDto
import com.missngoc.mobile.data.remote.AiUserUsage
import com.missngoc.mobile.data.remote.AttendanceCode
import com.missngoc.mobile.data.remote.AuditActor
import com.missngoc.mobile.data.remote.AuditLogDto
import com.missngoc.mobile.data.remote.CategoryDto
import com.missngoc.mobile.data.remote.DslCompileResult
import com.missngoc.mobile.data.remote.DslDiagnostic
import com.missngoc.mobile.data.remote.DslJson
import com.missngoc.mobile.data.remote.DslPreview
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.remote.HomeworkCode
import com.missngoc.mobile.data.remote.ReportTemplateDto
import com.missngoc.mobile.data.remote.ScoreBand
import com.missngoc.mobile.feature.common.PageState
import com.missngoc.mobile.feature.dsl.ExamDslActions
import com.missngoc.mobile.feature.dsl.ExamDslContent
import com.missngoc.mobile.feature.dsl.ExamDslUiState
import com.missngoc.mobile.feature.settings.AiAdminActions
import com.missngoc.mobile.feature.settings.AiAdminContent
import com.missngoc.mobile.feature.settings.AiAdminUiState
import com.missngoc.mobile.feature.settings.AuditActions
import com.missngoc.mobile.feature.settings.AuditContent
import com.missngoc.mobile.feature.settings.AuditUiState
import com.missngoc.mobile.feature.settings.GradebookSettingsActions
import com.missngoc.mobile.feature.settings.GradebookSettingsContent
import com.missngoc.mobile.feature.settings.GradebookSettingsUiState
import com.missngoc.mobile.feature.settings.ReportTemplateActions
import com.missngoc.mobile.feature.settings.ReportTemplateContent
import com.missngoc.mobile.feature.settings.ReportTemplateUiState
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase 8 screens in a portrait phone window and a landscape one: Soạn đề bằng ExamDSL, Trợ lý AI (quản trị),
 * Mẫu bảng điểm, Sổ điểm và hệ số and Nhật ký thao tác.
 */
@RunWith(AndroidJUnit4::class)
class Phase8UiTest {
    @get:Rule
    val compose = createComposeRule()

    private val portrait = previewWindow(411, 891)
    private val landscape = previewWindow(891, 411)
    private var window by mutableStateOf(previewWindow(411, 891))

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

    // ───── Soạn đề bằng ExamDSL ─────

    private val exam = ExamDto(
        id = "e1", title = "Unit 5 Test", examDate = "2026-10-16T00:00:00.000Z", gradingMode = "AI",
        questionCount = 2, maxScore = 10.0, status = "OPEN",
    )
    private val source = "exam \"Unit 5 Test\" {\n  questions 2\n  optons A B\n}"
    private val error = DslDiagnostic("error", "syntax", "E100", "Không mong đợi 'optons'", 3, 3, 3, 9)

    private fun valid(): DslCompileResult = DslCompileResult(
        ok = true,
        outputs = DslJson.parseToJsonElement(
            """{"exam":{"title":"Unit 5 Test","questionCount":2},"keys":{"_":{"items":[{"q":1,"kind":"choice","correct":["B"],"points":5},
            {"q":2,"kind":"text","correct":["went","had gone"],"points":5}]}}}""",
        ).jsonObject,
        preview = DslPreview(title = "Unit 5 Test", questions = 2, options = "ABCD", max = 10.0, versions = listOf("")),
    )

    @Test
    fun dslShowsErrorsAndBlocksSaving() {
        val state = ExamDslUiState(loading = false, exam = exam, source = source, baseline = source, result = DslCompileResult(ok = false, diagnostics = listOf(error)))
        bothWindows({ ExamDslContent(state, TextFieldValue(source), ExamDslActions(), canTemplate = true) }) {
            compose.onNodeWithText("Soạn đề bằng ExamDSL").assertIsDisplayed()
            compose.onNodeWithText("1 lỗi").assertIsDisplayed()
            compose.onNodeWithText("Chưa lưu").assertIsDisplayed()
            compose.onNodeWithText("Lưu vào bài kiểm tra").assertIsNotEnabled()
        }
    }

    @Test
    fun dslPortraitUsesTabsLandscapePutsSourceBeside() {
        show(portrait) { ExamDslContent(ExamDslUiState(loading = false, exam = exam, source = source, baseline = source, result = valid()), TextFieldValue(source), ExamDslActions(), canTemplate = false) }
        compose.onNodeWithText("Mã nguồn").assertIsDisplayed()
        compose.onNodeWithText("Đáp án").performClick()
        compose.onNodeWithText("B").assertIsDisplayed()
        compose.onNodeWithText("went / had gone").assertIsDisplayed()
        compose.onAllNodesWithText("Cập nhật cả mẫu bảng điểm").assertCountEquals(0) // only with SYS.AD
        window = landscape
        compose.waitForIdle()
        // Side by side: the source panel and the other tabs; Mã nguồn is no longer a tab
        compose.onNodeWithText("Tổng quan").assertIsDisplayed()
        compose.onNodeWithText("Hợp lệ").assertIsDisplayed()
    }

    @Test
    fun dslCompilerOfflineAndManualExam() {
        var state by mutableStateOf(ExamDslUiState(loading = false, exam = exam, source = source, baseline = source, serviceDown = true))
        show(portrait) { ExamDslContent(state, TextFieldValue(source), ExamDslActions(), canTemplate = true) }
        compose.onNodeWithText("Chưa gọi được trình biên dịch ExamDSL", substring = true).assertIsDisplayed()
        state = state.copy(exam = exam.copy(gradingMode = "MANUAL"), serviceDown = false)
        compose.onNodeWithText("Bài nhập điểm tay không có đáp án, không soạn bằng ExamDSL.").assertIsDisplayed()
    }

    // ───── Trợ lý AI (quản trị) ─────

    @Test
    fun aiAdminShowsBudgetUsersAndSettings() {
        val usage = AiUsageDto(
            month = "2026-12", enabled = true, budgetUsd = 5.0, spentUsd = 2.385, percent = 48, chatQuestions = 12, activeUsers = 3, errors = 1,
            byUser = listOf(AiUserUsage("u1", "Nguyễn Thị Lan", questions = 10, costUsd = 1.2)),
            byFeature = listOf(AiFeatureUsage("grading", "Chấm bài", calls = 11, errors = 1, costUsd = 1.18)),
        )
        val state = AiAdminUiState(
            usageLoading = false, usage = usage, settingsLoading = false,
            settings = AiSettingsDto(true, 5.0, "gemini", "claude"), enabled = true, budget = "5",
        )
        bothWindows({ AiAdminContent(state, AiAdminActions(), onBack = {}) }) {
            compose.onNodeWithText("2,39 $").assertIsDisplayed()
            compose.onNodeWithText("48%").assertIsDisplayed()
            compose.onNodeWithText("Nguyễn Thị Lan").performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("Cài đặt").performClick()
        compose.onNodeWithText("Bật trợ lý AI").assertIsDisplayed()
        compose.onNodeWithText("Kiểm tra kết nối").performScrollTo().assertIsDisplayed()
    }

    // ───── Mẫu bảng điểm ─────

    @Test
    fun reportTemplateShowsBandsAndSample() {
        val config = ReportTemplateDto(
            title = "Bảng điểm {className}",
            columns = listOf("stt", "fullName", "score", "rank"),
            scoreBands = listOf(ScoreBand(8.0, "Giỏi", "#C6EFCE", "#006100"), ScoreBand(0.0, "Yếu")),
        )
        var added = 0
        bothWindows({ ReportTemplateContent(ReportTemplateUiState(loading = false, config = config, saved = config), ReportTemplateActions(addBand = { added++ }), onBack = {}) }) {
            compose.onNodeWithText("Bảng điểm Lớp 6A").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Thêm dải").performScrollTo().performClick()
        }
        assertEquals(2, added)
    }

    // ───── Sổ điểm và hệ số ─────

    @Test
    fun gradebookSettingsShowsCategoriesAndCodeCards() {
        val config = GradebookTemplateDto(
            title = "Sổ điểm {className}",
            attendanceCodes = listOf(AttendanceCode("C", "Có mặt", true), AttendanceCode("V", "Vắng")),
            homeworkCodes = listOf(HomeworkCode("D", "Đủ")),
        )
        var opened: Pair<Boolean, Int?>? = null
        val state = GradebookSettingsUiState(
            categoriesLoading = false, categories = listOf(CategoryDto("k1", "Giữa kỳ", 2.0, 1, examCount = 3)),
            templateLoading = false, config = config, saved = config,
        )
        bothWindows({ GradebookSettingsContent(state, GradebookSettingsActions(openCode = { h, i -> opened = h to i }), onBack = {}) }) {
            compose.onNodeWithText("Sổ điểm và hệ số").assertIsDisplayed()
            compose.onNodeWithText("Số bài: 3").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Lưu mẫu sổ điểm").assertIsDisplayed()
            compose.onNodeWithText("V · Vắng").performScrollTo().performClick()
        }
        assertEquals(false to 1, opened)
    }

    // ───── Nhật ký thao tác ─────

    @Test
    fun auditCardsOpenToShowTheChange() {
        val row = AuditLogDto(
            id = "l1", action = "answer-key.save", entity = "exam", entityId = "0a1b2c3d4e5f", at = "2026-12-08T02:03:04.000Z",
            actor = AuditActor("u1", "admin", "Quản trị"), after = DslJson.parseToJsonElement("""{"questionCount":20}"""),
        )
        var state by mutableStateOf(AuditUiState(page = PageState(listOf(row), total = 51, page = 1, loading = false)))
        bothWindows({ AuditContent(state, AuditActions(toggle = { id -> state = state.copy(expanded = state.expanded + id) }), onBack = {}) }) {
            compose.onNodeWithText("Lưu đáp án").assertIsDisplayed()
            compose.onNodeWithText("Quản trị", substring = true).assertIsDisplayed()
            compose.onNodeWithText("Xem thêm (còn 50)").performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("Lưu đáp án").performClick()
        compose.onNodeWithText("\"questionCount\": 20", substring = true).assertIsDisplayed()
    }
}
