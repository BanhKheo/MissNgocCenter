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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import com.missngoc.mobile.core.designsystem.previewWindow
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.local.entity.ClassEntity
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.local.entity.UploadStatus
import com.missngoc.mobile.data.remote.AnswerKeySummary
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.GradingRunDto
import com.missngoc.mobile.data.remote.PersonRef
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.feature.capture.CaptureContent
import com.missngoc.mobile.feature.capture.CaptureUiState
import com.missngoc.mobile.feature.capture.StudentCaptureActions
import com.missngoc.mobile.feature.capture.StudentCaptureContent
import com.missngoc.mobile.feature.capture.StudentCaptureUiState
import com.missngoc.mobile.feature.classes.ClassListContent
import com.missngoc.mobile.feature.classes.ClassListUiState
import com.missngoc.mobile.feature.common.PageState
import com.missngoc.mobile.feature.exams.ExamAbilities
import com.missngoc.mobile.feature.exams.ExamActions
import com.missngoc.mobile.feature.exams.ExamContent
import com.missngoc.mobile.feature.exams.ExamUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Phase 2 screens with fixed data, in a portrait phone window and a landscape one (UI-SCREENS.md section 2). */
@RunWith(AndroidJUnit4::class)
class Phase2UiTest {
    @get:Rule
    val compose = createComposeRule()

    private val portrait = previewWindow(411, 891)
    private val landscape = previewWindow(891, 411)

    private var window by mutableStateOf(previewWindow(411, 891))

    private fun show(window: WindowSizeClass, content: @Composable () -> Unit) {
        this.window = window
        compose.setContent {
            MissNgocTheme { CompositionLocalProvider(LocalWindowSizeClass provides this.window) { content() } }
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

    private fun row(id: String, name: String, status: String = SubmissionStatus.NO_IMAGE, images: Int = 0, score: Double? = null) =
        SubmissionRowDto(id, id.uppercase(), name, true, if (images > 0) "sub-$id" else null, status, images, null, score, null, 0, false, null)

    private val rows = listOf(
        row("hs1", "Nguyễn Văn An", SubmissionStatus.GRADED, images = 2, score = 8.5),
        row("hs2", "Trần Thị Bình"),
        row("hs3", "Lê Minh Châu"),
    )

    private val captureState = CaptureUiState(
        classesLoaded = true,
        classes = listOf(ClassEntity("c1", "Lớp 6A", null, "ACTIVE", 3)),
        classId = "c1",
        exams = listOf(ExamEntity("e1", "c1", "Unit 5 Test", "2026-10-16", "AI", 40, "OPEN")),
        examsLoaded = true,
        examId = "e1",
        rows = rows,
        pending = listOf(PendingUpload(_id = 1, examId = "e1", studentId = "hs2", filePath = "/a.jpg", status = UploadStatus.PENDING, userId = "u1")),
    )

    private fun capture(window: WindowSizeClass, onStudent: (String) -> Unit = {}) = show(window) {
        CaptureContent(captureState, {}, {}, {}, {}, {}, {}, { onStudent(it.studentId) }, {})
    }

    @Test
    fun capturePortraitShowsProgressQueueAndRows() {
        var opened: String? = null
        capture(portrait) { opened = it }
        compose.onNodeWithText("2/3 đã có ảnh").assertIsDisplayed()
        compose.onNodeWithText("1 ảnh đang chờ, sẽ tự tải khi có mạng. Ảnh đã được giữ trên máy.").assertIsDisplayed()
        compose.onNodeWithText("Chờ tải").assertExists() // the photo on the phone replaces the status
        compose.onNodeWithText("Lê Minh Châu").performClick()
        assertEquals("hs3", opened)
    }

    @Test
    fun captureLandscapeHasBothPanes() {
        capture(landscape)
        compose.onNodeWithText("Lớp 6A").assertIsDisplayed()
        compose.onNodeWithText("Nguyễn Văn An").assertIsDisplayed()
        compose.onNodeWithText("Mở trang chấm").assertIsDisplayed()
    }

    private val studentState = StudentCaptureUiState(
        examId = "e1", studentId = "hs2", rows = rows, lastSavedId = "hs1", lastSavedName = "Nguyễn Văn An",
        exam = ExamEntity("e1", "c1", "Unit 5 Test", "2026-10-16", "AI", 40, "OPEN"),
    )

    @Test
    fun studentCaptureInBothOrientationsKeepsNameAndShootButtonVisible() {
        var shot = 0
        bothWindows({ StudentCaptureContent(studentState, {}, StudentCaptureActions(shoot = { shot++ })) }) {
            compose.onNodeWithText("Trần Thị Bình").assertIsDisplayed()
            compose.onNodeWithText("Vừa lưu ảnh cho Nguyễn Văn An").assertIsDisplayed()
            compose.onNodeWithText("Chụp bài").assertIsDisplayed().performClick()
            compose.onNodeWithText("Vắng").assertIsEnabled()
        }
        assertEquals(2, shot)
    }

    @Test
    fun absentStudentCannotBePhotographed() {
        val absent = studentState.copy(rows = listOf(row("hs2", "Trần Thị Bình", SubmissionStatus.ABSENT)))
        show(portrait) { StudentCaptureContent(absent, {}, StudentCaptureActions()) }
        compose.onNodeWithText("Unit 5 Test").assertExists()
        compose.onNodeWithText("Chụp bài").assertIsNotEnabled()
        compose.onNodeWithText("Bỏ đánh vắng").assertIsEnabled()
    }

    @Test
    fun classListShowsCardsAndFilters() {
        run {
            val classes = listOf(
                ClassDto("c1", "Lớp 6A", null, "ACTIVE", 28, 3, code = "L6A", teacher = PersonRef("t1", "Nguyễn Lan"), scheduleDays = listOf(2, 4), scheduleStart = "18:00", scheduleEnd = "19:30"),
                ClassDto("c2", "Lớp 7B", null, "ARCHIVED", 20, 1),
            )
            val content = @Composable {
                ClassListContent(
                    ClassListUiState(canPickTeacher = true, page = PageState(classes, 2, 1, loading = false)),
                    {}, {}, {}, {}, {}, {}, {}, {},
                )
            }
            bothWindows(content) {
                compose.onNodeWithText("L6A · Nguyễn Lan\nT3 + T5 (18h00-19h30)").assertExists()
                compose.onNodeWithText("Chưa có giáo viên").assertExists()
                compose.onNodeWithText("Có lịch học hôm nay").assertIsDisplayed()
                compose.onNodeWithText("Đã kết thúc").assertExists()
            }
        }
    }

    private val exam = ExamDto(
        id = "e1", title = "Unit 5 Test", examDate = "2026-10-16", gradingMode = "AI", questionCount = 40, maxScore = 10.0,
        status = "OPEN", answerKeys = listOf(AnswerKeySummary("A", 40, true)),
        counts = mapOf("total" to 3, SubmissionStatus.GRADED to 1, SubmissionStatus.UPLOADED to 1, SubmissionStatus.NO_IMAGE to 1),
    )

    @Test
    fun papersShowGradingBlockTilesAndRows() {
        var graded = 0
        val content = @Composable {
            ExamContent(ExamUiState(exam = exam, rows = rows, loading = false), ExamAbilities(canGrade = true), false, {}, ExamActions(gradeNew = { graded++ }))
        }
        bothWindows(content) {
            compose.onNodeWithText("Bài làm (1/3)").assertIsDisplayed()
            compose.onNodeWithText("Đã chấm 1/3 bài").assertIsDisplayed()
            compose.onNodeWithText("Chấm 1 bài mới").assertIsDisplayed().performClick()
            compose.onNodeWithContentDescription("Có ảnh, 2/3").assertExists()
            compose.onNodeWithText("Nguyễn Văn An").assertExists()
        }
        assertEquals(2, graded)
    }

    @Test
    fun runningGradingDisablesTheButtons() {
        val run = GradingRunDto("r1", "e1", false, "2026-10-16", 4, 1, false, emptyMap())
        show(portrait) {
            ExamContent(ExamUiState(exam = exam, rows = rows, loading = false, run = run), ExamAbilities(canGrade = true), true, {}, ExamActions())
        }
        compose.onNodeWithText("Đang chấm 1/4 bài…").assertIsDisplayed()
        compose.onNodeWithText("Ứng dụng sẽ báo khi chấm xong.").assertIsDisplayed()
        compose.onNodeWithText("Chấm 1 bài mới").assertIsNotEnabled()
    }

    @Test
    fun withoutGradingPermissionThereAreNoButtons() {
        show(portrait) { ExamContent(ExamUiState(exam = exam, rows = rows, loading = false), ExamAbilities(canGrade = false), false, {}, ExamActions()) }
        compose.onNodeWithText("Chấm 1 bài mới").assertDoesNotExist()
        compose.onNodeWithText("Tải cả xấp ảnh").assertDoesNotExist()
    }
}
