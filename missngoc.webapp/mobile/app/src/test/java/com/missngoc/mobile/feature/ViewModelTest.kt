package com.missngoc.mobile.feature

import androidx.lifecycle.SavedStateHandle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.navigation.StudentCaptureRoute
import com.missngoc.mobile.core.util.CropRect
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.repository.SendResult
import com.missngoc.mobile.feature.capture.StudentCaptureEvent
import com.missngoc.mobile.feature.capture.StudentCaptureViewModel
import com.missngoc.mobile.feature.classes.ClassListViewModel
import com.missngoc.mobile.feature.exams.ExamEvent
import com.missngoc.mobile.feature.exams.ExamListViewModel
import com.missngoc.mobile.feature.exams.ExamViewModel
import com.missngoc.mobile.testing.FakeClassSource
import com.missngoc.mobile.testing.FakeExamSource
import com.missngoc.mobile.testing.FakeGrading
import com.missngoc.mobile.testing.FakePapers
import com.missngoc.mobile.testing.FakeSender
import com.missngoc.mobile.testing.classDto
import com.missngoc.mobile.testing.exam
import com.missngoc.mobile.testing.examEntity
import com.missngoc.mobile.testing.row
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ───── Quản lý lớp học ─────

    @Test
    fun classListLoadsPagesOfTwenty() = runTest(dispatcher) {
        val source = FakeClassSource((1..45).map { classDto("$it") })
        val vm = ClassListViewModel(source, canPickTeacher = true)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(20, vm.uiState.value.page.items.size)
        assertEquals(45, vm.uiState.value.page.total)
        assertEquals(1, vm.uiState.value.teachers.size)
        vm.loadMore()
        advanceUntilIdle()
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(45, vm.uiState.value.page.items.size)
        assertFalse(vm.uiState.value.page.hasMore)
    }

    @Test
    fun classSearchWaits300msAndSendsOnce() = runTest(dispatcher) {
        val source = FakeClassSource(listOf(classDto("1", "Lớp 6A"), classDto("2", "Lớp 7B")))
        val vm = ClassListViewModel(source, canPickTeacher = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceUntilIdle()
        source.calls.clear()
        vm.search("6")
        vm.search("6A")
        advanceTimeBy(299)
        assertTrue(source.calls.isEmpty())
        advanceUntilIdle()
        assertEquals(1, source.calls.size)
        assertEquals("6A", source.calls.single().first.keyword)
        assertEquals(listOf("1"), vm.uiState.value.page.items.map { it.id })
        assertTrue(vm.uiState.value.filtered)
        vm.clearFilters()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.page.items.size)
    }

    @Test
    fun failedRefreshKeepsTheClassesShown() = runTest(dispatcher) {
        val source = FakeClassSource(listOf(classDto("1")))
        val vm = ClassListViewModel(source, canPickTeacher = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceUntilIdle()
        source.fail = true
        vm.refresh()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.page.items.size)
        assertEquals("Không kết nối được máy chủ. Kiểm tra Wi-Fi và địa chỉ máy chủ.", vm.uiState.value.page.error)
        assertFalse(vm.uiState.value.page.refreshing)
    }

    @Test
    fun allStatusesIsSentAsNull() = runTest(dispatcher) {
        val source = FakeClassSource(listOf(classDto("1")))
        val vm = ClassListViewModel(source, canPickTeacher = false)
        advanceUntilIdle()
        vm.setStatus("ARCHIVED")
        advanceUntilIdle()
        assertEquals("ARCHIVED", source.calls.last().first.status)
        vm.setStatus(null)
        vm.setTodayOnly(true)
        advanceUntilIdle()
        assertNull(source.calls.last().first.status)
        assertTrue(source.calls.last().first.todayOnly)
    }

    // ───── Danh sách bài kiểm tra ─────

    @Test
    fun examListShowsOpenExamsThenArchived() = runTest(dispatcher) {
        val source = FakeExamSource(listOf(exam(), exam(status = "ARCHIVED").copy(id = "e2")))
        val vm = ExamListViewModel(source)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(listOf("e1"), vm.uiState.value.page.items.map { it.id })
        assertEquals(1, vm.uiState.value.classes.size)
        vm.setStatus("ARCHIVED")
        advanceUntilIdle()
        assertEquals(listOf("e2"), vm.uiState.value.page.items.map { it.id })
    }

    // ───── Chụp một học sinh ─────

    private fun studentVm(
        sender: FakeSender,
        papers: FakePapers,
        handle: SavedStateHandle = SavedStateHandle(mapOf("photoPath" to "/p.jpg")),
        pending: List<PendingUpload> = emptyList(),
        student: String = "b",
    ) = StudentCaptureViewModel(
        args = StudentCaptureRoute("e1", student),
        handle = handle,
        photos = sender,
        papers = papers,
        exam = flowOf(examEntity("e1")),
        pending = MutableStateFlow(pending),
    )

    private val classRows = listOf(row("a", images = 1), row("b", name = "Trần Bình"), row("c", status = SubmissionStatus.ABSENT), row("d"))

    @Test
    fun acceptedPhotoMovesToTheNextStudentWithoutOne() = runTest(dispatcher) {
        val sender = FakeSender(SendResult.Accepted)
        val papers = FakePapers(classRows).apply { rows.value = classRows }
        val vm = studentVm(sender, papers)
        val events = mutableListOf<StudentCaptureEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        advanceUntilIdle()
        assertEquals("/p.jpg", vm.uiState.value.photo?.path) // restored after process death
        vm.setCrop(CropRect(0.1f, 0.1f, 0.5f, 0.5f))
        vm.send()
        advanceUntilIdle()
        assertEquals("b", sender.sent.single().first.studentId)
        assertEquals("Trần Bình", sender.sent.single().first.studentName)
        assertEquals(CropRect(0.1f, 0.1f, 0.5f, 0.5f), sender.sent.single().second)
        assertEquals(StudentCaptureEvent.Message(UiText.Res(R.string.saved_for, listOf("Trần Bình"))), events[0])
        assertEquals(StudentCaptureEvent.Open("d", "b", "Trần Bình"), events[1])
        assertNull(vm.uiState.value.photo)
    }

    @Test
    fun queuedPhotoAlsoMovesOnWithTheOfflineMessage() = runTest(dispatcher) {
        val sender = FakeSender(SendResult.Queued)
        val papers = FakePapers(classRows).apply { rows.value = classRows }
        val vm = studentVm(sender, papers, student = "d")
        val events = mutableListOf<StudentCaptureEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        advanceUntilIdle()
        vm.send()
        advanceUntilIdle()
        assertEquals(StudentCaptureEvent.Message(UiText.Res(R.string.queued_offline)), events[0])
        assertEquals("b", (events[1] as StudentCaptureEvent.Open).studentId)
    }

    @Test
    fun refusedPhotoStaysOnTheCheckStepWithTheServersWords() = runTest(dispatcher) {
        val sender = FakeSender(SendResult.Refused("Bài đã lưu trữ"))
        val papers = FakePapers(classRows).apply { rows.value = classRows }
        val vm = studentVm(sender, papers)
        val events = mutableListOf<StudentCaptureEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        advanceUntilIdle()
        vm.send()
        advanceUntilIdle()
        assertEquals("Bài đã lưu trữ", vm.uiState.value.refused)
        assertEquals("/p.jpg", vm.uiState.value.photo?.path)
        assertFalse(vm.uiState.value.sending)
        assertTrue(events.isEmpty())
    }

    @Test
    fun lastStudentGoesBackToTheList() = runTest(dispatcher) {
        val rows = listOf(row("a", images = 1), row("b"))
        val papers = FakePapers(rows).apply { this.rows.value = rows }
        val vm = studentVm(FakeSender(SendResult.Accepted), papers)
        val events = mutableListOf<StudentCaptureEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        advanceUntilIdle()
        vm.send()
        advanceUntilIdle()
        assertEquals(StudentCaptureEvent.Back, events.last())
    }

    @Test
    fun markingAbsentMovesOnAndRetakeDropsThePhoto() = runTest(dispatcher) {
        val sender = FakeSender(SendResult.Accepted)
        val papers = FakePapers(classRows).apply { rows.value = classRows }
        val vm = studentVm(sender, papers)
        val events = mutableListOf<StudentCaptureEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        advanceUntilIdle()
        vm.retake()
        assertNull(vm.uiState.value.photo)
        assertEquals(listOf("/p.jpg"), sender.discarded)
        vm.toggleAbsent()
        advanceUntilIdle()
        assertEquals(listOf("b" to true), papers.absentCalls)
        assertEquals("d", (events.last() as StudentCaptureEvent.Open).studentId)
    }

    @Test
    fun photoButtonsAreOffWhileGradingOrAbsent() = runTest(dispatcher) {
        val rows = listOf(row("b", status = SubmissionStatus.PROCESSING, images = 1), row("c", status = SubmissionStatus.ABSENT))
        val papers = FakePapers(rows).apply { this.rows.value = rows }
        val busy = studentVm(FakeSender(SendResult.Accepted), papers, SavedStateHandle())
        val absent = studentVm(FakeSender(SendResult.Accepted), papers, SavedStateHandle(), student = "c")
        advanceUntilIdle()
        assertTrue(busy.uiState.value.busy)
        assertFalse(busy.uiState.value.canShoot)
        assertTrue(absent.uiState.value.absent)
        assertFalse(absent.uiState.value.canShoot)
    }

    // ───── Bài làm ─────

    @Test
    fun startingGradingWatchesTheRunAndSaysHowMany() = runTest(dispatcher) {
        val grading = FakeGrading()
        val papers = FakePapers(classRows)
        val vm = ExamViewModel("e1", { exam(mapOf("total" to 4, SubmissionStatus.UPLOADED to 2)) }, papers, grading)
        val events = mutableListOf<ExamEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        vm.refresh()
        advanceUntilIdle()
        vm.gradeNew()
        advanceUntilIdle()
        assertEquals(listOf(false), grading.started)
        assertEquals(listOf("r1"), grading.watched)
        assertTrue(vm.uiState.value.running)
        assertEquals(ExamEvent.Message(UiText.Res(R.string.grading_queued, listOf(3))), events[0])
        assertEquals(ExamEvent.GradingStarted, events[1])
    }

    @Test
    fun progressEveryTwoSecondsUntilFinished() = runTest(dispatcher) {
        val grading = FakeGrading()
        val vm = ExamViewModel("e1", { exam(mapOf("total" to 4)) }, FakePapers(classRows), grading)
        val poll = backgroundScope.launch { vm.keepFresh() }
        advanceTimeBy(100)
        vm.gradeNew()
        advanceTimeBy(100)
        grading.progressDone = 2
        advanceTimeBy(2_000)
        assertEquals(2, vm.uiState.value.run?.done)
        grading.progressDone = 3
        advanceTimeBy(2_000)
        assertFalse(vm.uiState.value.running)
        poll.cancel()
    }

    @Test
    fun regradeAsksFirst() = runTest(dispatcher) {
        val grading = FakeGrading()
        val vm = ExamViewModel("e1", { exam() }, FakePapers(classRows), grading)
        vm.askRegrade()
        assertTrue(vm.uiState.value.confirmRegrade)
        vm.dismissRegrade()
        advanceUntilIdle()
        assertTrue(grading.started.isEmpty())
        vm.askRegrade()
        vm.confirmRegrade()
        advanceUntilIdle()
        assertEquals(listOf(true), grading.started)
    }

    @Test
    fun rowActionsAskThenSendAndReload() = runTest(dispatcher) {
        val papers = FakePapers(classRows)
        val vm = ExamViewModel("e1", { exam() }, papers, FakeGrading())
        val events = mutableListOf<ExamEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        val b = classRows[1]
        vm.askAbsent(b)
        vm.confirmAbsent()
        advanceUntilIdle()
        assertEquals(listOf("b" to true), papers.absentCalls)
        assertEquals(ExamEvent.Message(UiText.Res(R.string.marked_absent, listOf("Trần Bình"))), events.last())
        vm.askClear(classRows[0])
        vm.confirmClear()
        advanceUntilIdle()
        assertEquals(listOf("sub-a"), papers.cleared)
        assertEquals(classRows, vm.uiState.value.rows)
        assertNull(vm.uiState.value.working)
    }
}
