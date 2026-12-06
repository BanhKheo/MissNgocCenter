package com.missngoc.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import com.missngoc.mobile.core.designsystem.previewWindow
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.AttendanceCode
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ClassRef
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.remote.HomeworkCode
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.remote.PersonRef
import com.missngoc.mobile.data.remote.SessionDetailDto
import com.missngoc.mobile.data.remote.SessionDto
import com.missngoc.mobile.data.remote.SessionStudent
import com.missngoc.mobile.data.remote.StudentDto
import com.missngoc.mobile.feature.classes.ClassAbilities
import com.missngoc.mobile.feature.classes.ClassActions
import com.missngoc.mobile.feature.classes.ClassContent
import com.missngoc.mobile.feature.classes.ClassFormActions
import com.missngoc.mobile.feature.classes.ClassFormContent
import com.missngoc.mobile.feature.classes.ClassFormUiState
import com.missngoc.mobile.feature.classes.ClassLinks
import com.missngoc.mobile.feature.classes.ClassUiState
import com.missngoc.mobile.feature.classes.SessionActions
import com.missngoc.mobile.feature.classes.SessionContent
import com.missngoc.mobile.feature.classes.SessionUiState
import com.missngoc.mobile.feature.classes.StudentFormActions
import com.missngoc.mobile.feature.classes.StudentFormContent
import com.missngoc.mobile.feature.classes.StudentFormUiState
import com.missngoc.mobile.feature.exams.ExamFormActions
import com.missngoc.mobile.feature.exams.ExamFormContent
import com.missngoc.mobile.feature.exams.ExamFormUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Phase 4 screens with fixed data, in a portrait phone window and a landscape one (UI-SCREENS.md section 2). */
@RunWith(AndroidJUnit4::class)
class Phase4UiTest {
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

    private val today = "2026-11-24"

    private val cls = ClassDto(
        id = "c1", name = "Starters 3A", level = "Starters", status = "ACTIVE", studentCount = 2, examCount = 1, code = "ST3A",
        scheduleDays = listOf(2, 4), scheduleStart = "18:00", scheduleEnd = "19:30", teacher = PersonRef("t1", "Nguyễn Lan"),
    )

    private val students = listOf(
        StudentDto("s1", "HS001", "Nguyễn Văn An", parentPhone = "0912345678"),
        StudentDto("s2", "HS002", "Trần Thị Bình"),
        StudentDto("s3", "HS003", "Lê Minh Châu", leftAt = "2026-10-01T00:00:00.000Z"),
    )

    private val sessions = listOf(
        SessionDto("x1", "2026-11-17T00:00:00.000Z", number = 11, attendanceCount = 2),
        SessionDto("x2", "2026-11-24T00:00:00.000Z", number = 12),
        SessionDto("x3", "2026-11-26T00:00:00.000Z", number = 13),
    )

    private val all = ClassAbilities(canEditClass = true, canStudents = true, canSessions = true, canExam = true)

    private fun classState(abilities: ClassAbilities = all) =
        ClassUiState(abilities = abilities, today = today, cls = cls, students = students, sessions = sessions, exams = emptyList(), loading = false)

    // ───── Lớp ─────

    @Test
    fun classOpensOnStudentsAndHidesLeftOnes() {
        var added = false
        bothWindows({ ClassContent(classState(), ClassLinks(addStudent = { added = true }), ClassActions()) }) {
            compose.onNodeWithText("Starters 3A").assertIsDisplayed()
            compose.onNodeWithText("Nguyễn Văn An").assertIsDisplayed()
            compose.onNodeWithText("Trần Thị Bình").assertIsDisplayed()
            assertEquals(0, compose.onAllNodesWithText("Lê Minh Châu").fetchSemanticsNodes().size)
            compose.onNodeWithText("Đã nghỉ (1)").assertExists()
        }
        compose.onNodeWithText("Thêm học sinh").performClick()
        assertEquals(true, added)
    }

    @Test
    fun scheduleTabShowsWeeklyCardAndSessionTags() {
        bothWindows({ ClassContent(classState(), ClassLinks(), ClassActions()) }) {
            compose.onNodeWithText("Lịch học").performClick()
            compose.onNodeWithText("Lịch cố định trong tuần").assertExists()
            compose.onNodeWithText("Tạo buổi theo lịch").assertExists()
            compose.onAllNodesWithText("Hôm nay").onFirst().assertExists()
        }
    }

    @Test
    fun trackingTabShowsThreeTiles() {
        bothWindows({ ClassContent(classState(), ClassLinks(), ClassActions()) }) {
            compose.onNodeWithText("Theo dõi").performClick()
            compose.onNodeWithText("Số buổi đã học", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("2/3", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Buổi đã điểm danh", useUnmergedTree = true).assertExists()
        }
    }

    @Test
    fun attendanceOnlyAccountHasNoStudentsTab() {
        val abilities = ClassAbilities(canStudents = false, canSessions = true)
        bothWindows({ ClassContent(classState(abilities).copy(students = null), ClassLinks(), ClassActions()) }) {
            assertEquals(0, compose.onAllNodesWithText("Học sinh").fetchSemanticsNodes().size)
            compose.onNodeWithText("Lịch cố định trong tuần").assertExists()
            // Without CLS.AD there is no class menu
            assertEquals(0, compose.onAllNodes(hasContentDescription("Thao tác với lớp")).fetchSemanticsNodes().size)
        }
    }

    // ───── Buổi học ─────

    private val template = GradebookTemplateDto(
        attendanceCodes = listOf(AttendanceCode("P", "Có mặt", present = true, fill = "#D9F7BE"), AttendanceCode("A", "Vắng", fill = "#FFCCC7")),
        homeworkCodes = listOf(HomeworkCode("D", "Đã làm"), HomeworkCode("N", "Chưa làm")),
    )

    private val detail = SessionDetailDto(
        id = "x2", classId = "c1", className = "Starters 3A", date = "2026-11-24T00:00:00.000Z", number = 12, total = 2,
        students = listOf(SessionStudent("s1", "HS001", "Nguyễn Văn An", status = "P"), SessionStudent("s2", "HS002", "Trần Thị Bình")),
    )

    @Test
    fun sessionShowsCountsChipsAndSaveBar() {
        var tapped: Pair<String, String>? = null
        val state = SessionUiState(canEdit = true, today = today, detail = detail, template = template, loading = false, statusEdits = mapOf("s2" to "A"))
        bothWindows({ SessionContent(state, SessionActions(tapStatus = { id, code -> tapped = id to code })) }) {
            compose.onNodeWithText("Buổi 12 — 24/11/2026").assertIsDisplayed()
            compose.onNodeWithText("Còn lại: Có mặt").assertExists()
            compose.onNodeWithText("1 học sinh có thay đổi chưa lưu").assertExists()
            // The edited row says "Đã sửa" to screen readers, beside its 3dp line
            compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Đã sửa")).assertExists()
        }
        compose.onNodeWithContentDescription("Điểm danh Nguyễn Văn An", useUnmergedTree = true).assertExists()
        compose.onAllNodes(hasContentDescription("A, Vắng")).onFirst().performClick()
        assertEquals("s1" to "A", tapped)
    }

    @Test
    fun sessionViewOnlyHasNoSaveBar() {
        val state = SessionUiState(canEdit = false, today = today, detail = detail, template = template, loading = false)
        bothWindows({ SessionContent(state, SessionActions()) }) {
            compose.onNodeWithText("Buổi 12 — 24/11/2026").assertIsDisplayed()
            assertEquals(0, compose.onAllNodesWithText("Chưa có thay đổi").fetchSemanticsNodes().size)
            assertEquals(0, compose.onAllNodesWithText("Còn lại: Có mặt").fetchSemanticsNodes().size)
        }
    }

    // ───── Forms ─────

    @Test
    fun classFormAsksForAName() {
        var saved = false
        val state = ClassFormUiState(editing = false, submitted = true, teachers = listOf(OptionDto("t1", "Nguyễn Lan")))
        bothWindows({ ClassFormContent(state, ClassFormActions(save = { saved = true }), onClose = {}) }) {
            compose.onAllNodesWithText("Thêm lớp học").onFirst().assertIsDisplayed()
            compose.onNodeWithText("Nhập tên lớp").assertExists()
            compose.onNodeWithText("Thứ học trong tuần").assertExists()
        }
        compose.onAllNodesWithText("Lưu").onFirst().performClick()
        assertEquals(true, saved)
    }

    @Test
    fun studentFormChecksThePhone() {
        val state = StudentFormUiState(editing = true, fullName = "Nguyễn Văn An", code = "HS001", phone = "912", submitted = true)
        bothWindows({ StudentFormContent(state, StudentFormActions(), onClose = {}) }) {
            compose.onAllNodesWithText("Sửa học sinh").onFirst().assertIsDisplayed()
            compose.onNodeWithText("10 chữ số, bắt đầu bằng 0").assertExists()
        }
    }

    @Test
    fun examFormLocksAiFieldsOnceGraded() {
        val exam = ExamDto(
            id = "e1", title = "Unit 5 Test", examDate = "2026-11-24", gradingMode = "AI", questionCount = 40, maxScore = 10.0,
            status = "OPEN", classRef = ClassRef("c1", "Starters 3A"), counts = mapOf("GRADED" to 3),
        )
        val state = ExamFormUiState(
            editing = true, classKnown = true, canAi = true, today = today, exam = exam, sessions = sessions,
            classId = "c1", title = "Unit 5 Test", date = "2026-11-24", sessionId = "x2", questionCount = "40",
        )
        bothWindows({ ExamFormContent(state, ExamFormActions(), onClose = {}) }) {
            compose.onAllNodesWithText("Sửa bài kiểm tra").onFirst().assertIsDisplayed()
            compose.onNodeWithText("Bài đã có kết quả chấm, không đổi được số câu").assertExists()
            compose.onNodeWithText("Buổi 12 · T3 24/11/2026").assertExists()
        }
    }
}
