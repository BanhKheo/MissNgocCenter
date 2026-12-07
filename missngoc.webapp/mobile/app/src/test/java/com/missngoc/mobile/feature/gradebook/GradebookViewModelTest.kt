package com.missngoc.mobile.feature.gradebook

import androidx.lifecycle.SavedStateHandle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.CellStyleDto
import com.missngoc.mobile.data.repository.CodeItem
import com.missngoc.mobile.data.repository.ExportedFile
import com.missngoc.mobile.feature.exams.ExamEvent
import com.missngoc.mobile.feature.exams.ExamFormViewModel
import com.missngoc.mobile.feature.exams.ExamViewModel
import com.missngoc.mobile.feature.report.ReportEvent
import com.missngoc.mobile.feature.report.ReportViewModel
import com.missngoc.mobile.feature.report.StatsViewModel
import com.missngoc.mobile.testing.FakeClassroom
import com.missngoc.mobile.testing.FakeGrading
import com.missngoc.mobile.testing.FakeGradebook
import com.missngoc.mobile.testing.FakePapers
import com.missngoc.mobile.testing.exam
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Sổ điểm, Bảng điểm, Thống kê câu sai and Xuất Excel against [FakeGradebook]. The web's GradebookPage tests are
 * about the keyboard; their cases are here as taps: open a cell, choose a code once, enter a score, an AI cell opens
 * Duyệt bài, no editing without permission.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GradebookViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = "2026-11-24"

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun <T> TestScope.collect(flow: Flow<T>): MutableList<T> {
        val list = mutableListOf<T>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { list += it } }
        return list
    }

    private fun gradebook(
        server: FakeGradebook = FakeGradebook(),
        canEdit: Boolean = true,
        canAddExam: Boolean = true,
        handle: SavedStateHandle = SavedStateHandle(),
    ) = GradebookViewModel("c1", handle, server, canEdit, canAddExam) { today }

    private fun GradebookViewModel.cell(row: String, col: String) = uiState.value.gradebook!!.rows.first { it.key == row }.cells[col]

    // ───── Period ─────

    @Test
    fun wholeCourseThenAMonth() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        advanceUntilIdle()
        assertEquals(listOf(null to null), server.loads)
        assertEquals("Sổ điểm", vm.uiState.value.gradebook!!.title)

        vm.setMonthMode(true) // Theo tháng starts on this month
        advanceUntilIdle()
        assertEquals("2026-11", vm.uiState.value.month)
        assertEquals("2026-11-01" to "2026-11-30", server.loads.last())

        vm.setMonth("2026-10")
        advanceUntilIdle()
        assertEquals("2026-10-01" to "2026-10-31", server.loads.last())

        vm.setMonthMode(false)
        advanceUntilIdle()
        assertEquals(null to null, server.loads.last())
    }

    @Test
    fun periodSurvivesProcessDeath() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val server = FakeGradebook()
        gradebook(server, handle = handle).apply { setMonthMode(true); setMonth("2026-09") }
        advanceUntilIdle()
        val again = gradebook(server, handle = handle)
        advanceUntilIdle()
        assertTrue(again.uiState.value.monthMode)
        assertEquals("2026-09-01" to "2026-09-30", server.loads.last())
    }

    @Test
    fun loadFailureKeepsWhatIsShown() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        advanceUntilIdle()
        server.fail = "Không kết nối được máy chủ"
        vm.refresh()
        advanceUntilIdle()
        assertEquals("Không kết nối được máy chủ", vm.uiState.value.error)
        assertTrue(vm.uiState.value.gradebook != null)
        assertFalse(vm.uiState.value.refreshing)
    }

    // ───── Codes ─────

    @Test
    fun choosingACodeSavesOnceShowsItAtOnceThenReloads() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        advanceUntilIdle()
        vm.tapCell("an", "att:b1")
        assertEquals(GbSheet("an", "att:b1"), vm.uiState.value.sheet)

        vm.pickCode("P")
        // On screen before the server answers, with the code's colors
        assertEquals("P", vm.cell("an", "att:b1")!!.value)
        assertEquals(CellStyleDto("#FFF1B8", "#874D00"), vm.cell("an", "att:b1")!!.style)
        advanceUntilIdle()
        assertEquals(listOf(Triple("b1", false, listOf(CodeItem("an", "P")))), server.codes)
        assertEquals(2, server.loads.size) // reloaded to count totals and averages again
        // The sheet stays open for the next student
        assertEquals(GbSheet("an", "att:b1"), vm.uiState.value.sheet)
    }

    @Test
    fun sameCodeAgainSendsNothingAndXoaClears() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        advanceUntilIdle()
        vm.tapCell("an", "att:b1")
        vm.pickCode("X") // already X
        advanceUntilIdle()
        assertTrue(server.codes.isEmpty())
        vm.pickCode(null)
        advanceUntilIdle()
        assertEquals(listOf(CodeItem("an", null)), server.codes.single().third)
    }

    @Test
    fun homeworkSendsOnlyTheHomeworkField() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        advanceUntilIdle()
        vm.tapCell("binh", "hw:b1")
        vm.pickCode("D")
        advanceUntilIdle()
        assertEquals(Triple("b1", true, listOf(CodeItem("binh", "D"))), server.codes.single())
    }

    @Test
    fun refusedCodeShowsServerWordsAndPutsServerValuesBack() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.tapCell("binh", "att:b1")
        server.fail = "Bạn không dạy lớp này"
        vm.pickCode("P")
        assertEquals("P", vm.cell("binh", "att:b1")!!.value)
        advanceUntilIdle()
        assertEquals(GradebookEvent.Message(UiText.Raw("Bạn không dạy lớp này")), events.single())
        assertNull(vm.cell("binh", "att:b1")!!.value) // reloaded from the server
    }

    @Test
    fun headerFillsOnlyEmptyCellsOfStudentsInClass() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        advanceUntilIdle()
        vm.fillUnrecorded("att:b1")
        assertEquals("X", vm.cell("binh", "att:b1")!!.value)
        advanceUntilIdle()
        // An already has X; Châu left the class
        assertEquals(Triple("b1", false, listOf(CodeItem("binh", "X"))), server.codes.single())

        // Nothing left to fill: nothing is sent
        vm.fillUnrecorded("att:b1")
        advanceUntilIdle()
        assertEquals(1, server.codes.size)
    }

    // ───── Scores ─────

    @Test
    fun manualScoreSavesInRangeWithTwoDecimals() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        advanceUntilIdle()
        vm.tapCell("binh", "score:m")
        assertEquals("", vm.uiState.value.scoreText)
        vm.setScoreText("7")
        vm.saveScore()
        advanceUntilIdle()
        assertEquals(Triple("m/binh", 7.0, false), server.scores.single())

        vm.setScoreText("12") // above the maximum
        vm.saveScore()
        vm.setScoreText("7,333")
        vm.saveScore()
        advanceUntilIdle()
        assertEquals(listOf(10.0, 7.33), server.scores.drop(1).map { it.second })
        assertEquals("7.33", vm.uiState.value.scoreText)
    }

    @Test
    fun absentAndClearScore() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        advanceUntilIdle()
        vm.tapCell("an", "score:m")
        vm.stepScoreBy(SCORE_STEP)
        assertEquals("0.25", vm.uiState.value.scoreText)
        vm.markAbsent()
        vm.clearScore()
        vm.setScoreText("")
        vm.saveScore() // empty "Lưu" clears, as on the web
        advanceUntilIdle()
        assertEquals(listOf(Triple("m/an", null, true), Triple("m/an", null, false), Triple("m/an", null, false)), server.scores)
    }

    @Test
    fun aiScoreOpensReviewWithoutSheet() = runTest(dispatcher) {
        val vm = gradebook()
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.tapCell("an", "score:a")
        advanceUntilIdle()
        assertNull(vm.uiState.value.sheet)
        assertEquals(GradebookEvent.OpenReview("a", "sub1"), events.single())
        vm.tapCell("binh", "score:a") // no paper: nothing
        advanceUntilIdle()
        assertEquals(1, events.size)
    }

    @Test
    fun noEditingWithoutPermission() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server, canEdit = false, canAddExam = false)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.tapCell("an", "att:b1")
        vm.tapCell("binh", "score:m")
        vm.fillUnrecorded("att:b1")
        advanceUntilIdle()
        assertNull(vm.uiState.value.sheet)
        assertTrue(server.codes.isEmpty())
        // Duyệt bài still opens
        vm.tapCell("an", "score:a")
        advanceUntilIdle()
        assertEquals(GradebookEvent.OpenReview("a", "sub1"), events.single())
    }

    @Test
    fun arrowsFillAColumnWithoutClosing() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        advanceUntilIdle()
        vm.tapCell("an", "score:m")
        assertNull(vm.uiState.value.previousRow)
        assertEquals("binh", vm.uiState.value.nextRow)
        vm.setScoreText("9")
        vm.saveScore()
        vm.moveSheet(1)
        assertEquals(GbSheet("binh", "score:m"), vm.uiState.value.sheet)
        assertEquals("", vm.uiState.value.scoreText)
        assertNull(vm.uiState.value.nextRow) // Châu left the class
        vm.setScoreText("6.5")
        vm.saveScore()
        advanceUntilIdle()
        assertEquals(listOf("m/an" to 9.0, "m/binh" to 6.5), server.scores.map { it.first to it.second })
    }

    @Test
    fun sheetClosesWhenItsColumnIsGone() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        advanceUntilIdle()
        vm.tapCell("an", "att:b1")
        server.gb = server.gb.copy(columns = server.gb.columns.filter { it.key != "att:b1" })
        vm.refresh()
        advanceUntilIdle()
        assertNull(vm.uiState.value.sheet)
    }

    // ───── Headers and menu ─────

    @Test
    fun scoreHeaderOpensExamAndSessionCanBeDeleted() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.openColumn("score:m")
        advanceUntilIdle()
        assertEquals(GradebookEvent.OpenExam("m"), events.single())

        vm.askDeleteSession("att:b1")
        assertEquals("att:b1", vm.uiState.value.confirmDelete!!.key)
        vm.dismissDelete()
        vm.askDeleteSession("att:b1")
        vm.confirmDelete()
        advanceUntilIdle()
        assertEquals(listOf("deleteSession b1"), server.writes)
        assertNull(vm.uiState.value.confirmDelete)
    }

    @Test
    fun addSessionWithNote() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.openAddSession()
        assertEquals(today, vm.uiState.value.sessionDraft!!.date)
        vm.setDraftDate("2026-11-26")
        vm.setDraftNote("  Unit 2 lesson 3 ")
        vm.addSession()
        advanceUntilIdle()
        assertEquals(listOf("addSession 2026-11-26 Unit 2 lesson 3"), server.writes)
        assertEquals(GradebookEvent.Message(UiText.Res(R.string.session_added_on, listOf("26/11"))), events.single())
        assertNull(vm.uiState.value.sessionDraft)
    }

    @Test
    fun refusedSessionKeepsTheDialog() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.openAddSession()
        server.fail = "Lớp đã có buổi học ngày này"
        vm.addSession()
        advanceUntilIdle()
        assertEquals(GradebookEvent.Message(UiText.Raw("Lớp đã có buổi học ngày này")), events.single())
        assertTrue(vm.uiState.value.sessionDraft != null)
        assertFalse(vm.uiState.value.addingSession)
    }

    @Test
    fun addedScoreColumnStartsOnTheChosenMonth() = runTest(dispatcher) {
        val vm = gradebook()
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.addExam()
        vm.setMonthMode(true)
        vm.addExam() // this month: today
        vm.setMonth("2026-10")
        vm.addExam()
        advanceUntilIdle()
        assertEquals(listOf(GradebookEvent.AddExam(null), GradebookEvent.AddExam(null), GradebookEvent.AddExam("2026-10-01")), events)
    }

    // ───── Xuất Excel ─────

    @Test
    fun exportUsesThePeriodAndHandsTheFileOver() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = gradebook(server)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.setMonthMode(true)
        advanceUntilIdle()
        vm.export()
        assertTrue(vm.uiState.value.exporting)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.exporting)
        assertEquals("2026-11-01" to "2026-11-30", server.files.single())
        assertEquals(GradebookEvent.Exported(ExportedFile("/cache/exports/so-diem.xlsx", "Sổ điểm - Starters 3A.xlsx")), events.single())

        server.fail = "Không có quyền"
        vm.export()
        advanceUntilIdle()
        assertEquals(GradebookEvent.Message(UiText.Raw("Không có quyền")), events.last())
    }

    // ───── Bảng điểm and Thống kê câu sai ─────

    @Test
    fun reportOpensPapersOnlyWhenAllowed() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = ReportViewModel("e1", server, canReview = true)
        val events = collect(vm.events)
        vm.reload()
        advanceUntilIdle()
        val rows = vm.uiState.value.report!!.rows
        rows.forEach(vm::openRow) // GRADED, NEEDS_REVIEW, ABSENT
        advanceUntilIdle()
        assertEquals(listOf(ReportEvent.OpenPaper("sub-an"), ReportEvent.OpenPaper("sub-binh")), events)

        val viewOnly = ReportViewModel("e1", server, canReview = false)
        val none = collect(viewOnly.events)
        viewOnly.reload()
        advanceUntilIdle()
        viewOnly.uiState.value.report!!.rows.forEach(viewOnly::openRow)
        advanceUntilIdle()
        assertTrue(none.isEmpty())
    }

    @Test
    fun reportExportAndLoadError() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = ReportViewModel("e1", server, canReview = false)
        val events = collect(vm.events)
        server.fail = "Bạn không có quyền xem bảng điểm"
        vm.reload()
        advanceUntilIdle()
        assertEquals("Bạn không có quyền xem bảng điểm", vm.uiState.value.error)
        assertNull(vm.uiState.value.report)
        vm.export()
        advanceUntilIdle()
        assertEquals(ReportEvent.Exported(ExportedFile("/cache/exports/bang-diem.xlsx", "Bảng điểm - Starters 3A - Unit 1.xlsx")), events.single())
    }

    @Test
    fun statsLoadWhenShown() = runTest(dispatcher) {
        val server = FakeGradebook()
        val vm = StatsViewModel("e1", server)
        advanceUntilIdle()
        assertEquals(0, server.statsLoads) // not before its tab shows
        vm.reload()
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.versions!!.single().questions.size)
        server.fail = "Bạn không có quyền xem thống kê"
        vm.reload()
        advanceUntilIdle()
        assertEquals("Bạn không có quyền xem thống kê", vm.uiState.value.error)
    }

    @Test
    fun examExportsItsReport() = runTest(dispatcher) {
        val file = ExportedFile("/cache/exports/x.xlsx", "Bảng điểm - 3A - Unit 1.xlsx")
        val vm = ExamViewModel("e1", { exam() }, FakePapers(emptyList()), FakeGrading(), exportReport = { file })
        val events = collect(vm.events)
        vm.export()
        advanceUntilIdle()
        assertEquals(ExamEvent.Exported(file), events.single())
        assertFalse(vm.uiState.value.exporting)
    }

    // ───── "Thêm cột điểm": the exam form ─────

    @Test
    fun addedColumnIsAManualExamOnTheGivenDate() = runTest(dispatcher) {
        val server = FakeClassroom()
        val vm = ExamFormViewModel(null, "c1", SavedStateHandle(), server, canAi = true, today = { today }, manual = true, defaultDate = "2026-10-01")
        advanceUntilIdle()
        assertEquals("2026-10-01", vm.uiState.value.date)
        vm.setTitle("Miệng")
        vm.save()
        advanceUntilIdle()
        val (classId, mode, input) = server.examInputs.single()
        assertEquals("c1", classId)
        assertEquals("MANUAL", mode) // even with EXAM.AD
        assertEquals("2026-10-01", input.examDate)
    }
}
