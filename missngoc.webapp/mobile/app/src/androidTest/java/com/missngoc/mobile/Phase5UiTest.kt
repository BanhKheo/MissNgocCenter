package com.missngoc.mobile

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import com.missngoc.mobile.core.designsystem.previewWindow
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.AttendanceCode
import com.missngoc.mobile.data.remote.CellStyleDto
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ClassRef
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.GbCellDto
import com.missngoc.mobile.data.remote.GbColumnDto
import com.missngoc.mobile.data.remote.GbRowDto
import com.missngoc.mobile.data.remote.GradebookDto
import com.missngoc.mobile.data.remote.HomeworkCode
import com.missngoc.mobile.data.remote.QuestionStatDto
import com.missngoc.mobile.data.remote.QuestionStatsVersionDto
import com.missngoc.mobile.data.remote.ReportCellDto
import com.missngoc.mobile.data.remote.ReportColumnDto
import com.missngoc.mobile.data.remote.ReportDto
import com.missngoc.mobile.data.remote.ReportRowDto
import com.missngoc.mobile.data.remote.ReportSummaryDto
import com.missngoc.mobile.data.remote.SessionDto
import com.missngoc.mobile.data.remote.TopWrongDto
import com.missngoc.mobile.data.repository.CodeItem
import com.missngoc.mobile.data.repository.ExportedFile
import com.missngoc.mobile.data.repository.GradebookSource
import com.missngoc.mobile.feature.classes.ClassAbilities
import com.missngoc.mobile.feature.classes.ClassActions
import com.missngoc.mobile.feature.classes.ClassContent
import com.missngoc.mobile.feature.classes.ClassLinks
import com.missngoc.mobile.feature.classes.ClassUiState
import com.missngoc.mobile.feature.exams.ExamAbilities
import com.missngoc.mobile.feature.exams.ExamActions
import com.missngoc.mobile.feature.exams.ExamContent
import com.missngoc.mobile.feature.exams.ExamUiState
import com.missngoc.mobile.feature.gradebook.GradebookLinks
import com.missngoc.mobile.feature.gradebook.GradebookScreen
import com.missngoc.mobile.feature.gradebook.GradebookViewModel
import com.missngoc.mobile.feature.gradebook.patchCodes
import com.missngoc.mobile.feature.report.QuestionStatsContent
import com.missngoc.mobile.feature.report.ReportContent
import com.missngoc.mobile.feature.report.ReportLinks
import com.missngoc.mobile.feature.report.ReportUiState
import com.missngoc.mobile.feature.report.StatsUiState
import com.missngoc.mobile.feature.review.LoadedList
import com.missngoc.mobile.feature.review.ReviewQueueContent
import com.missngoc.mobile.feature.review.ReviewQueueUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase 5 screens in a portrait phone window and a landscape one (UI-SCREENS.md section 2): Sổ điểm with its real view
 * model over an in-memory server, Bảng điểm, Thống kê câu sai, and the links that open them.
 */
@RunWith(AndroidJUnit4::class)
class Phase5UiTest {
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

    /** The same screen in a portrait window, then in a landscape one: one composition, as a rotation keeps state. */
    private fun bothWindows(content: @Composable () -> Unit, check: () -> Unit) {
        show(portrait, content)
        check()
        window = landscape
        compose.waitForIdle()
        check()
    }

    // ───── Sổ điểm ─────

    private val white = CellStyleDto("#FFFFFF", "#000000")

    private fun column(key: String, kind: String, title: String, subtitle: String? = null) =
        GbColumnDto(key, kind, title, subtitle, header = white)

    /** The web's GradebookPage.test.tsx gradebook: An and Bình, session 01/09, a manual "Miệng" and an AI "Unit 1". */
    private fun gradebook() = GradebookDto(
        title = "Sổ điểm",
        subtitle = "Cả khoá · 2 học sinh",
        columns = listOf(
            column("fullName", "fullName", "Họ tên"),
            column("att:b1", "attendance", "01/09", "T3").copy(sessionId = "b1"),
            column("score:m", "score", "Miệng").copy(examId = "m", gradingMode = "MANUAL", maxScore = 10.0, weight = 1.0),
            column("score:a", "score", "Unit 1").copy(examId = "a", gradingMode = "AI", maxScore = 10.0, weight = 1.0),
            column("average", "average", "TB"),
        ),
        rows = listOf(
            GbRowDto("an", "an", cells = mapOf("fullName" to GbCellDto("An"), "att:b1" to GbCellDto("X"), "score:a" to GbCellDto(8.0, submissionId = "sub1"))),
            GbRowDto("binh", "binh", cells = mapOf("fullName" to GbCellDto("Bình"))),
        ),
        attendanceCodes = listOf(
            AttendanceCode("X", "Có mặt", present = true, fill = "#D9F7BE"),
            AttendanceCode("P", "Vắng có phép", present = false, fill = "#FFF1B8", font = "#874D00"),
        ),
        homeworkCodes = listOf(HomeworkCode("D", "Đã làm")),
    )

    /** The server of Sổ điểm in memory: it keeps the codes it receives and records each write. */
    private class Server(var gb: GradebookDto) : GradebookSource {
        private val _changes = MutableStateFlow(0)
        override val changes: StateFlow<Int> = _changes
        val codes = mutableListOf<List<CodeItem>>()
        val scores = mutableListOf<Triple<String, Double?, Boolean>>()

        override suspend fun gradebook(classId: String, from: String?, to: String?) = gb
        override suspend fun setCodes(sessionId: String, homework: Boolean, items: List<CodeItem>) {
            codes += items
            gb.columns.first { it.sessionId == sessionId }.let { gb = patchCodes(gb, it, items) }
            _changes.value++
        }
        override suspend fun setScore(examId: String, studentId: String, score: Double?, absent: Boolean) {
            scores += Triple("$examId/$studentId", score, absent)
            _changes.value++
        }
        override suspend fun addSession(classId: String, date: String, note: String?) {}
        override suspend fun deleteSession(id: String) {}
        override suspend fun gradebookFile(classId: String, from: String?, to: String?) = ExportedFile("/x.xlsx", "so-diem.xlsx")
        override suspend fun report(examId: String) = error("not used")
        override suspend fun reportFile(examId: String) = error("not used")
        override suspend fun stats(examId: String) = error("not used")
    }

    private fun showGradebook(size: WindowSizeClass, server: Server, canEdit: Boolean = true, links: GradebookLinks = GradebookLinks()) {
        val vm = GradebookViewModel("c1", SavedStateHandle(), server, canEdit = canEdit, canAddExam = canEdit) { "2026-11-24" }
        show(size) { GradebookScreen(vm, links) }
        compose.waitForIdle()
    }

    private fun cell(description: String): SemanticsNodeInteraction = compose.onNodeWithContentDescription(description)

    private fun codeIsChosenOnce(size: WindowSizeClass) {
        val server = Server(gradebook())
        showGradebook(size, server)
        cell("An").assertIsDisplayed()
        cell("Bình · 01/09 · T3: chưa có").performClick()
        // The sheet: "{student} · {column}" with the codes
        compose.onNodeWithText("Bình · 01/09 · T3").assertIsDisplayed()
        compose.onNodeWithContentDescription("P, Vắng có phép").performClick()
        compose.waitForIdle()
        assertEquals(listOf(listOf(CodeItem("binh", "P"))), server.codes)
        // The sheet stays open; the cell shows the code at once
        compose.onNodeWithText("Bình · 01/09 · T3").assertIsDisplayed()
        cell("Bình · 01/09 · T3: P").assertExists()
    }

    @Test
    fun cellTakesACodeInPortrait() = codeIsChosenOnce(portrait)

    @Test
    fun cellTakesACodeInLandscape() = codeIsChosenOnce(landscape)

    private fun scoreIsSaved(size: WindowSizeClass) {
        val server = Server(gradebook())
        showGradebook(size, server)
        cell("Bình · Miệng: chưa có").performClick()
        compose.onNodeWithText("Bình · Miệng").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextReplacement("7,5")
        compose.onNodeWithText("Lưu").performClick()
        compose.waitForIdle()
        assertEquals(listOf(Triple("m/binh", 7.5, false)), server.scores)
        // "Học sinh trước" goes back to An, the sheet still open
        compose.onNodeWithContentDescription("Học sinh trước").performClick()
        compose.onNodeWithText("An · Miệng").assertIsDisplayed()
        compose.onNodeWithText("Vắng").performClick()
        compose.waitForIdle()
        assertEquals(Triple("m/an", null, true), server.scores.last())
    }

    @Test
    fun manualScoreIsSavedInPortrait() = scoreIsSaved(portrait)

    @Test
    fun manualScoreIsSavedInLandscape() = scoreIsSaved(landscape)

    @Test
    fun aiScoreOpensReview() {
        var opened: Pair<String, String>? = null
        showGradebook(landscape, Server(gradebook()), links = GradebookLinks(openReview = { e, s -> opened = e to s }))
        cell("An · Unit 1: 8").performClick()
        compose.waitForIdle()
        assertEquals("a" to "sub1", opened)
    }

    @Test
    fun withoutPermissionCellsOnlyShow() {
        val server = Server(gradebook())
        showGradebook(portrait, server, canEdit = false)
        cell("Bình · 01/09 · T3: chưa có").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Bình · 01/09 · T3").assertDoesNotExist()
        compose.onNodeWithContentDescription("Thao tác với sổ điểm").performClick()
        compose.onNodeWithText("Thêm buổi học").assertDoesNotExist()
        compose.onNodeWithText("Xuất Excel").assertIsDisplayed()
        assertTrue(server.codes.isEmpty())
    }

    // ───── Bảng điểm ─────

    private fun reportRow(key: String, name: String, status: String, score: Double?, fill: String? = null) = ReportRowDto(
        key = key, studentId = key, submissionId = if (score != null) "sub-$key" else null, status = status,
        style = fill?.let { CellStyleDto(fill = it) },
        cells = mapOf(
            "stt" to ReportCellDto(1.0), "fullName" to ReportCellDto(name), "score" to ReportCellDto(score),
            "correctCount" to ReportCellDto(if (score != null) 34.0 else null), "note" to ReportCellDto(if (score == null) "Vắng" else null),
        ),
    )

    private val report = ReportDto(
        title = "Bảng điểm",
        subtitle = "Starters 3A · Unit 1",
        columns = listOf(ReportColumnDto("stt", "STT"), ReportColumnDto("fullName", "Họ tên"), ReportColumnDto("score", "Điểm")),
        rows = listOf(
            reportRow("an", "Nguyễn Văn An", "GRADED", 8.5),
            reportRow("binh", "Trần Thị Bình", "NEEDS_REVIEW", 6.0, fill = "#FFF7CC"),
            reportRow("chau", "Lê Minh Châu", "ABSENT", null),
        ),
        summary = ReportSummaryDto(total = 3, graded = 1, needsReview = 1, absent = 1, average = 7.25, max = 8.5, min = 6.0),
    )

    @Test
    fun reportShowsTilesRowsAndStatsTab() {
        val opened = mutableListOf<String>()
        bothWindows({
            ReportContent(
                ReportUiState(canReview = true, report = report, loading = false),
                ReportLinks(),
                onRefresh = {},
                onExport = {},
                onOpenRow = { opened += it.key },
                statsTab = { Text("Nội dung thống kê") },
            )
        }) {
            compose.onNodeWithContentDescription("Đã chấm, 1/3").assertExists()
            compose.onNodeWithContentDescription("Điểm trung bình, 7.25").assertExists()
            compose.onNodeWithContentDescription("Cần duyệt, 1").assertExists()
            compose.onNodeWithText("Dòng tô vàng là bài chưa duyệt xong, điểm có thể còn đổi").assertIsDisplayed()
            compose.onNode(hasText("Nguyễn Văn An"), useUnmergedTree = true).assertExists()
        }
        // Landscape: the full table, whose header shows the server's titles
        compose.onNodeWithText("Điểm", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Thống kê câu sai").performClick()
        compose.onNodeWithText("Nội dung thống kê").assertIsDisplayed()
    }

    @Test
    fun reportCardOpensGradedPaperOnly() {
        val opened = mutableListOf<String>()
        show(portrait) {
            ReportContent(ReportUiState(canReview = true, report = report, loading = false), ReportLinks(), {}, {}, { opened += it.key }) {}
        }
        compose.onNode(hasText("Nguyễn Văn An", substring = true)).performClick()
        compose.onNode(hasText("Lê Minh Châu", substring = true)).performClick()
        assertEquals(listOf("an"), opened)
    }

    @Test
    fun statsShowMostMissedFirst() {
        val stats = listOf(
            QuestionStatsVersionDto(
                "A", 2,
                listOf(
                    QuestionStatDto(1, correct = listOf("A"), answered = 2, correctRate = 1.0),
                    QuestionStatDto(3, correct = listOf("C"), answered = 2, correctRate = 0.0, topWrong = TopWrongDto("D", 2)),
                ),
            ),
        )
        bothWindows({ QuestionStatsContent(StatsUiState(versions = stats), {}) }) {
            compose.onNodeWithText("Câu 3", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Sai nhiều nhất: D (2 bài)", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Đáp án: C", useUnmergedTree = true).assertExists()
            val q3 = compose.onNodeWithText("Câu 3", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val q1 = compose.onNodeWithText("Câu 1", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            // Most missed first: above, or on the same line to the left
            assertTrue(q3.top < q1.top || (q3.top == q1.top && q3.left < q1.left))
        }
    }

    // ───── Links to Sổ điểm and Bảng điểm ─────

    private val aiExam = ExamDto(
        id = "e1", title = "Unit 1", examDate = "2026-10-16", gradingMode = "AI", questionCount = 40, maxScore = 10.0,
        status = "OPEN", classRef = ClassRef("c1", "Starters 3A"), counts = mapOf("total" to 0),
    )

    @Test
    fun examStatsTabOnlyWithReportPermission() {
        show(portrait) {
            ExamContent(ExamUiState(exam = aiExam, rows = emptyList(), loading = false), ExamAbilities(canGrade = true), false, {}, ExamActions())
        }
        compose.onNodeWithText("Thống kê câu sai").assertDoesNotExist()
        compose.onNodeWithContentDescription("Xuất Excel").assertDoesNotExist()
        window = landscape
        compose.waitForIdle()
        compose.onNodeWithText("Thống kê câu sai").assertDoesNotExist()
    }

    @Test
    fun examWithReportPermissionHasStatsAndExcel() {
        var exported = 0
        bothWindows({
            ExamContent(
                ExamUiState(exam = aiExam, rows = emptyList(), loading = false),
                ExamAbilities(canGrade = true, canReport = true),
                false, {}, ExamActions(export = { exported++ }),
                statsTab = { Text("Nội dung thống kê") },
            )
        }) {
            compose.onNodeWithContentDescription("Xuất Excel").assertIsDisplayed()
        }
        compose.onNodeWithContentDescription("Xuất Excel").performClick()
        assertEquals(1, exported)
        compose.onNodeWithText("Thống kê câu sai").performClick()
        compose.onNodeWithText("Nội dung thống kê").assertIsDisplayed()
    }

    @Test
    fun manualExamOpensTheGradebook() {
        var opened: String? = null
        val manual = aiExam.copy(gradingMode = "MANUAL", questionCount = 0)
        bothWindows({
            ExamContent(ExamUiState(exam = manual, rows = emptyList(), loading = false), ExamAbilities(canGrade = true), false, {}, ExamActions(openGradebook = { opened = it }))
        }) {
            compose.onNodeWithText("Nhập điểm trong sổ điểm").assertExists()
        }
        window = portrait
        compose.waitForIdle()
        compose.onNodeWithText("Nhập điểm trong sổ điểm").performClick()
        assertEquals("c1", opened)
    }

    @Test
    fun emptyReviewQueueOffersTheReport() {
        var opened = 0
        bothWindows({ ReviewQueueContent(ReviewQueueUiState("Unit 1", LoadedList(emptyList())), {}, {}, {}, onOpenReport = { opened++ }) }) {
            compose.onNodeWithText("Mở bảng điểm").assertIsDisplayed()
        }
        compose.onNodeWithText("Mở bảng điểm").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun classTrackingOpensTheGradebook() {
        var opened = 0
        val cls = ClassDto(id = "c1", name = "Starters 3A", level = "Starters", status = "ACTIVE", studentCount = 0, examCount = 0, code = "ST3A")
        val state = ClassUiState(
            abilities = ClassAbilities(canEditClass = true, canStudents = true, canSessions = true, canExam = true),
            today = "2026-11-24", cls = cls, students = emptyList(),
            sessions = listOf(SessionDto("x1", "2026-11-17T00:00:00.000Z", number = 1, attendanceCount = 2)),
            exams = emptyList(), loading = false,
        )
        bothWindows({ ClassContent(state, ClassLinks(openGradebook = { opened++ }), ClassActions()) }) {
            compose.onNodeWithText("Theo dõi").performClick()
            compose.onNodeWithText("Mở sổ điểm").assertExists()
        }
        window = portrait
        compose.waitForIdle()
        compose.onNodeWithText("Mở sổ điểm").performClick()
        assertEquals(1, opened)
    }
}
