package com.missngoc.mobile

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import com.missngoc.mobile.feature.review.ANSWER_GRID_TAG
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import com.missngoc.mobile.core.designsystem.previewWindow
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.remote.AnswerDto
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ClassRef
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.PersonRef
import com.missngoc.mobile.data.remote.StudentRef
import com.missngoc.mobile.data.remote.SubmissionDetailDto
import com.missngoc.mobile.data.remote.SubmissionExam
import com.missngoc.mobile.data.remote.SubmissionImage
import com.missngoc.mobile.data.remote.SubmissionResult
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.feature.home.HomeActions
import com.missngoc.mobile.feature.home.HomeContent
import com.missngoc.mobile.feature.home.HomeUiState
import com.missngoc.mobile.feature.review.LoadedList
import com.missngoc.mobile.feature.review.ReviewActions
import com.missngoc.mobile.feature.review.ReviewInboxContent
import com.missngoc.mobile.feature.review.ReviewQueueContent
import com.missngoc.mobile.feature.review.ReviewQueueUiState
import com.missngoc.mobile.feature.review.ReviewUiState
import com.missngoc.mobile.feature.review.SubmissionReviewContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Phase 3 screens with fixed data, in a portrait phone window and a landscape one (UI-SCREENS.md section 2). */
@RunWith(AndroidJUnit4::class)
class Phase3UiTest {
    @get:Rule
    val compose = createComposeRule()

    private val portrait = previewWindow(411, 891)
    private val landscape = previewWindow(891, 411)
    private var window by mutableStateOf(previewWindow(411, 891))

    /** The same screen in a portrait window, then in a landscape one: one composition, as a rotation keeps state. */
    private fun bothWindows(content: @Composable () -> Unit, check: () -> Unit) {
        window = portrait
        compose.setContent {
            MissNgocTheme { CompositionLocalProvider(LocalWindowSizeClass provides window) { content() } }
        }
        check()
        window = landscape
        compose.waitForIdle()
        check()
    }

    private fun exam(id: String, title: String, className: String, counts: Map<String, Int>, date: String = "2026-10-16") = ExamDto(
        id = id, title = title, examDate = date, gradingMode = "AI", questionCount = 40, maxScore = 10.0, status = "OPEN",
        classRef = ClassRef("c-$id", className), counts = counts,
    )

    private fun row(id: String, name: String, uncertain: Int = 0, mismatch: Boolean = false, code: String? = "A") = SubmissionRowDto(
        id, id.uppercase(), name, true, "sub-$id", SubmissionStatus.NEEDS_REVIEW, 1, code, 8.0, 30, uncertain, mismatch, null,
    )

    // ───── Cần duyệt ─────

    @Test
    fun inboxCardsShowExamClassAndCount() {
        val exams = listOf(exam("e1", "Unit 5 Test", "Lớp 6A", mapOf("NEEDS_REVIEW" to 3)), exam("e2", "Unit 6 Quiz", "Lớp 7B", mapOf("NEEDS_REVIEW" to 12)))
        var opened: String? = null
        bothWindows({ ReviewInboxContent(LoadedList(exams), {}) { opened = it.id } }) {
            compose.onNodeWithText("Unit 5 Test").assertIsDisplayed()
            compose.onNodeWithText("Lớp 7B").assertIsDisplayed()
            compose.onNodeWithText("12 bài").assertIsDisplayed()
        }
        compose.onNodeWithText("Unit 6 Quiz").performClick()
        assertEquals("e2", opened)
    }

    @Test
    fun inboxEmpty() {
        bothWindows({ ReviewInboxContent(LoadedList(emptyList()), {}, {}) }) {
            compose.onNodeWithText("Không có bài nào cần duyệt").assertIsDisplayed()
        }
    }

    @Test
    fun inboxOfflineKeepsDataUnderAWarning() {
        val exams = listOf(exam("e1", "Unit 5 Test", "Lớp 6A", mapOf("NEEDS_REVIEW" to 3)))
        bothWindows({ ReviewInboxContent(LoadedList(exams, error = "offline"), {}, {}) }) {
            compose.onNodeWithText("Chưa cập nhật được bài cần duyệt, đang hiện dữ liệu cũ").assertIsDisplayed()
            compose.onNodeWithText("Unit 5 Test").assertIsDisplayed()
        }
    }

    // ───── Bài cần duyệt ─────

    @Test
    fun queueStartsWithTheFirstPaperAndShowsWarnings() {
        val rows = listOf(row("a", "Nguyễn Văn An", uncertain = 3, mismatch = true, code = null), row("b", "Trần Thị Bình"))
        var opened: String? = null
        bothWindows({ ReviewQueueContent(ReviewQueueUiState("Unit 5 Test", LoadedList(rows)), {}, {}, onOpen = { opened = it }) }) {
            compose.onNodeWithText("Bắt đầu duyệt (2 bài)").assertIsDisplayed()
            compose.onNodeWithText("3 câu không chắc").assertIsDisplayed()
            compose.onNodeWithText("Tên trên bài khác").assertIsDisplayed()
            compose.onNodeWithText("Thiếu mã đề?").assertIsDisplayed()
        }
        compose.onNodeWithText("Bắt đầu duyệt (2 bài)").performClick()
        assertEquals("sub-a", opened)
        compose.onNodeWithText("Trần Thị Bình").performClick()
        assertEquals("sub-b", opened)
    }

    @Test
    fun queueDoneHasNoReportButtonYet() {
        bothWindows({ ReviewQueueContent(ReviewQueueUiState("Unit 5 Test", LoadedList(emptyList())), {}, {}, {}) }) {
            compose.onNodeWithText("Không còn bài nào cần duyệt").assertIsDisplayed()
            compose.onNodeWithText("Mở bảng điểm").assertDoesNotExist()
        }
    }

    // ───── Duyệt bài ─────

    private fun a(q: Int, final: String?, ok: Boolean?, correct: List<String>?, status: String = "clear", needs: Boolean = false, reviewed: Boolean = false, kind: String = "choice") =
        AnswerDto(q, kind, final, status, final, ok, correct, reviewed, needs)

    private val paper = SubmissionDetailDto(
        id = "sub-a", status = SubmissionStatus.NEEDS_REVIEW, version = 2, versionCode = null, studentNameRead = "Nguyen An",
        nameMismatch = true, student = StudentRef("st1", "HS1", "Nguyễn Văn An"),
        exam = SubmissionExam("e1", "Unit 5 Test", 20, "ABCD", 10.0, "Lớp 6A", listOf("A", "B")),
        images = listOf(SubmissionImage("i1", 1, "x"), SubmissionImage("i2", 2, "x")),
        answers = listOf(
            a(1, "A", true, listOf("A")),
            a(7, "B", false, listOf("C"), status = "unclear", needs = true),
            a(9, null, false, listOf("D"), status = "blank"),
            a(12, "D", true, listOf("D"), status = "multiple", reviewed = true),
            a(16, "higter", false, listOf("higher"), status = "unclear", needs = true, kind = "text"),
        ),
        result = SubmissionResult(8.5, 34),
    )

    @Test
    fun reviewShowsWarningsCellsAndActionsInBothOrientations() {
        var confirmed = 0
        var opened: Int? = null
        bothWindows({ SubmissionReviewContent(ReviewUiState("sub-a", paper, canEdit = true), ReviewActions(confirm = { confirmed++ }, openCell = { opened = it })) }) {
            compose.onNodeWithText("Nguyễn Văn An").assertIsDisplayed()
            compose.onNodeWithText("Trang 2").assertIsDisplayed()
            compose.onNodeWithText("8.5 điểm · đúng 34/20").assertExists()
            compose.onNodeWithText("Chỉ câu cần duyệt").assertExists()
            compose.onNodeWithContentDescription("Mã đề").assertExists()
            // Only uncertain and reviewed cells: 7, 12, 16
            compose.onNode(hasContentDescription("Câu 7, B, sai, Đúng: C, Không chắc")).assertExists()
            compose.onNode(hasContentDescription("Câu 12, D, đúng, Nhiều đáp án · đã duyệt")).assertExists()
            compose.onNode(hasContentDescription("Câu 1, ", substring = true)).assertDoesNotExist()
            compose.onNodeWithText("Duyệt xong").assertIsDisplayed().assertIsEnabled()
            compose.onNodeWithText("Bỏ qua").assertIsDisplayed()
        }
        compose.onNodeWithText("Duyệt xong").performClick()
        assertEquals(1, confirmed)
        compose.onNode(hasContentDescription("Câu 7", substring = true)).performClick()
        assertEquals(7, opened)
    }

    @Test
    fun reviewWarnsAboutNameAndVersionCode() {
        bothWindows({ SubmissionReviewContent(ReviewUiState("sub-a", paper, canEdit = true), ReviewActions()) }) {
            compose.onNode(hasText("Tên đọc được trên bài: \"Nguyen An\"", substring = true)).assertExists()
            compose.onNodeWithText("AI không đọc được mã đề. Chọn mã đề để tính điểm.").assertExists()
        }
    }

    @Test
    fun allCellsWhenTheSwitchIsOff() {
        bothWindows({ SubmissionReviewContent(ReviewUiState("sub-a", paper, canEdit = true, onlyUncertain = false), ReviewActions()) }) {
            compose.onNode(hasContentDescription("Câu 1, A, đúng")).assertExists()
            compose.onNodeWithTag(ANSWER_GRID_TAG).performScrollToNode(hasContentDescription("Câu 9, –, sai, Đúng: D, Bỏ trống"))
        }
    }

    @Test
    fun theOpenSheetSaysWhatTheAiRead() {
        var chosen: String? = "x"
        show(portrait) {
            SubmissionReviewContent(ReviewUiState("sub-a", paper, canEdit = true, openQ = 7), ReviewActions(choose = { _, c -> chosen = c }))
        }
        compose.onNodeWithText("Câu 7: AI đọc B (Không chắc) · Đáp án: C").assertIsDisplayed()
        compose.onNodeWithContentDescription("Bỏ trống (–)").assertIsDisplayed()
        compose.onNodeWithText("C").performClick()
        assertEquals("C", chosen)
    }

    @Test
    fun textQuestionSheetHasTheStudentsWordsField() {
        show(portrait) {
            SubmissionReviewContent(ReviewUiState("sub-a", paper, canEdit = true, openQ = 16, draft = "higter"), ReviewActions())
        }
        compose.onNodeWithText("Câu 16: AI đọc \"higter\" (Không chắc) · Đáp án: higher").assertIsDisplayed()
        compose.onNodeWithText("Chép đúng chữ trên bài, kể cả sai chính tả. Để trống là bỏ trống.").assertExists()
        compose.onNodeWithText("Lưu").assertIsDisplayed()
    }

    @Test
    fun viewOnlyHasNoActionsAndCellsAreNotButtons() {
        bothWindows({ SubmissionReviewContent(ReviewUiState("sub-a", paper, canEdit = false), ReviewActions()) }) {
            compose.onNodeWithText("Duyệt xong").assertDoesNotExist()
            compose.onNodeWithText("Bỏ qua").assertDoesNotExist()
            compose.onNode(hasContentDescription("Câu 7", substring = true) and hasClickAction()).assertDoesNotExist()
        }
    }

    @Test
    fun gradedPaperWithMatchingNameCannotBeConfirmedAgain() {
        val graded = paper.copy(status = SubmissionStatus.GRADED, nameMismatch = false)
        show(portrait) { SubmissionReviewContent(ReviewUiState("sub-a", graded, canEdit = true), ReviewActions()) }
        compose.onNodeWithText("Duyệt xong").assertIsNotEnabled()
    }

    private fun show(window: WindowSizeClass, content: @Composable () -> Unit) {
        this.window = window
        compose.setContent { MissNgocTheme { CompositionLocalProvider(LocalWindowSizeClass provides this.window) { content() } } }
    }

    // ───── Tổng quan ─────

    private val homeExams = listOf(
        exam("e1", "Unit 4 Test", "Lớp 6A", mapOf("UPLOADED" to 5, "GRADED" to 20, "total" to 28), date = "2026-10-01"),
        exam("e2", "Unit 5 Test", "Lớp 7B", mapOf("NEEDS_REVIEW" to 3, "GRADED" to 21, "ABSENT" to 1, "total" to 32), date = "2026-10-16"),
    )
    private val homeClasses = listOf(
        ClassDto("c1", "Lớp 6A", null, "ACTIVE", 28, 3, teacher = PersonRef("t1", "Nguyễn Lan")),
        ClassDto("c2", "Lớp 7B", null, "ACTIVE", 32, 2),
    )

    @Test
    fun homeShowsTheNextTaskTilesAndLists() {
        var openedExam: String? = null
        var openedClasses = 0
        val state = HomeUiState(true, true, classes = homeClasses, classTotal = 2, exams = homeExams, examTotal = 2)
        bothWindows({ HomeContent(state, "Nguyễn Lan", HomeActions(openExam = { openedExam = it.id }, openClasses = { openedClasses++ })) }) {
            compose.onNodeWithText("Xin chào, Nguyễn Lan").assertIsDisplayed()
            compose.onNodeWithText("3 bài cần duyệt").assertIsDisplayed()
            compose.onNodeWithText("và 5 bài chờ chấm").assertIsDisplayed()
            compose.onNodeWithText("Mở Unit 5 Test").assertIsDisplayed()
            compose.onNodeWithText("Đã chấm 41 / 59 bài của các bài kiểm tra đang mở").assertExists()
            compose.onNodeWithContentDescription("Lớp đang hoạt động, 2").assertIsDisplayed()
            compose.onNodeWithContentDescription("Học sinh, 60").assertIsDisplayed()
            compose.onNodeWithContentDescription("Bài kiểm tra đang mở, 2").assertIsDisplayed()
        }
        compose.onNodeWithText("Mở Unit 5 Test").performClick()
        assertEquals("e2", openedExam)
        compose.onNodeWithContentDescription("Lớp đang hoạt động, 2").performClick()
        assertEquals(1, openedClasses)
    }

    @Test
    fun homeTileWithoutDataShowsDash() {
        val state = HomeUiState(true, true, exams = homeExams, examTotal = 2, classesFailed = true)
        bothWindows({ HomeContent(state, "Nguyễn Lan", HomeActions()) }) {
            compose.onNodeWithContentDescription("Lớp đang hoạt động, —").assertExists()
            compose.onNodeWithContentDescription("Học sinh, —").assertExists()
            compose.onNodeWithText("Không tải được dữ liệu").assertExists()
        }
    }

    @Test
    fun homeWithNothingWaiting() {
        val idle = listOf(exam("e1", "Unit 4 Test", "Lớp 6A", mapOf("GRADED" to 28, "total" to 28)))
        bothWindows({ HomeContent(HomeUiState(true, true, classes = homeClasses, classTotal = 2, exams = idle, examTotal = 1), "Lan", HomeActions()) }) {
            compose.onNodeWithText("Không có bài nào đang chờ").assertIsDisplayed()
            compose.onNodeWithText("Mở Unit 4 Test").assertDoesNotExist()
        }
    }
}
