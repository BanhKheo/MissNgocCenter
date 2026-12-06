package com.missngoc.mobile.feature.classes

import androidx.lifecycle.SavedStateHandle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.ClassRef
import com.missngoc.mobile.data.remote.GenerateResult
import com.missngoc.mobile.data.remote.SessionDetailDto
import com.missngoc.mobile.data.remote.SessionRef
import com.missngoc.mobile.data.repository.AttendanceItem
import com.missngoc.mobile.data.repository.ClassInput
import com.missngoc.mobile.data.repository.StudentInput
import com.missngoc.mobile.feature.exams.ExamFormViewModel
import com.missngoc.mobile.feature.exams.ExamSaved
import com.missngoc.mobile.testing.FakeClassSource
import com.missngoc.mobile.testing.FakeClassroom
import com.missngoc.mobile.testing.classDto
import com.missngoc.mobile.testing.exam
import com.missngoc.mobile.testing.session
import com.missngoc.mobile.testing.sessionStudent
import com.missngoc.mobile.testing.student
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Lớp, Buổi học, the class, student and exam forms, and Lưu trữ lớp on Quản lý lớp học, against [FakeClassroom]. */
@OptIn(ExperimentalCoroutinesApi::class)
class ClassroomViewModelTest {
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

    // ───── Thêm lớp học / Sửa lớp ─────

    @Test
    fun newClassNeedsANameThenOpensTheNewClass() = runTest(dispatcher) {
        val source = FakeClassroom()
        val vm = ClassFormViewModel(null, SavedStateHandle(), source)
        val events = collect(vm.events)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.teachers.size)

        vm.save()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.nameMissing)
        assertTrue(source.writes.isEmpty())

        vm.setCode("ie22")
        vm.setName("IELTS 22")
        vm.toggleDay(4)
        vm.toggleDay(2)
        vm.setHours("18:00", "19:30")
        vm.save()
        advanceUntilIdle()
        assertEquals(ClassInput("IE22", "IELTS 22", null, listOf(2, 4), "18:00", "19:30"), source.classInputs.single())
        assertEquals(listOf(com.missngoc.mobile.feature.classes.FormSaved(UiText.Res(R.string.class_created), "new")), events)
    }

    @Test
    fun editFillsFromTheServerOnceAndKeepsEditsAfterProcessDeath() = runTest(dispatcher) {
        val source = FakeClassroom()
        val handle = SavedStateHandle()
        val vm = ClassFormViewModel("c1", handle, source)
        advanceUntilIdle()
        assertEquals("ST3A", vm.uiState.value.code)
        assertEquals(listOf(2, 4), vm.uiState.value.days)
        vm.setName("Starters 3B")

        // Process death: a new ViewModel on the same handle does not load over the edit
        val again = ClassFormViewModel("c1", handle, source)
        advanceUntilIdle()
        assertFalse(again.uiState.value.loading)
        assertEquals("Starters 3B", again.uiState.value.name)
        val events = collect(again.events)
        again.save()
        advanceUntilIdle()
        assertEquals(listOf("updateClass c1"), source.writes)
        assertEquals(UiText.Res(R.string.class_saved), events.single().message)
        assertNull(events.single().classId)
    }

    @Test
    fun refusedSaveShowsTheErrorAndStays() = runTest(dispatcher) {
        val source = FakeClassroom().apply { fail = "Mã lớp đã tồn tại" }
        val vm = ClassFormViewModel(null, SavedStateHandle(), source)
        val events = collect(vm.events)
        vm.setName("IELTS 22")
        vm.save()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.saving)
        assertTrue(events.isEmpty())
    }

    // ───── Thêm học sinh / Sửa học sinh ─────

    @Test
    fun studentFormChecksNameAndPhone() = runTest(dispatcher) {
        val source = FakeClassroom()
        val vm = StudentFormViewModel("c1", null, SavedStateHandle(), source)
        val events = collect(vm.events)
        vm.setPhone("09-123")
        assertEquals("09123", vm.uiState.value.phone)
        vm.save()
        assertTrue(vm.uiState.value.nameMissing)
        assertTrue(vm.uiState.value.phoneInvalid)

        vm.setName("Phạm Gia Huy")
        vm.setPhone("0912345678")
        vm.setDob("2015-03-09")
        vm.save()
        advanceUntilIdle()
        assertEquals("add" to StudentInput("", "Phạm Gia Huy", "2015-03-09", "0912345678"), source.studentInputs.single())
        assertEquals(UiText.Res(R.string.student_saved), events.single().message)
    }

    @Test
    fun editingAStudentStartsFromTheRow() = runTest(dispatcher) {
        val source = FakeClassroom()
        val row = student("s1", "Nguyễn Văn An").copy(dob = "2015-01-02T00:00:00.000Z", parentPhone = "0987654321")
        val vm = StudentFormViewModel("c1", row, SavedStateHandle(), source)
        assertEquals("2015-01-02", vm.uiState.value.dob)
        vm.setDob(null)
        vm.save()
        advanceUntilIdle()
        assertEquals("s1" to StudentInput("S1", "Nguyễn Văn An", null, "0987654321"), source.studentInputs.single())
    }

    // ───── Lớp ─────

    private fun TestScope.classVm(
        source: FakeClassroom,
        abilities: ClassAbilities = ClassAbilities(canEditClass = true, canStudents = true, canSessions = true, canExam = true),
        handle: SavedStateHandle = SavedStateHandle(),
    ): Pair<ClassViewModel, MutableList<ClassEvent>> {
        val vm = ClassViewModel("c1", handle, source, abilities) { today }
        val events = collect(vm.events)
        advanceUntilIdle()
        return vm to events
    }

    @Test
    fun attendanceOnlyAccountsSkipStudentsAndOpenOnSchedule() = runTest(dispatcher) {
        val source = FakeClassroom()
        val abilities = ClassAbilities(canStudents = false, canSessions = true)
        val (vm, _) = classVm(source, abilities)
        assertEquals(0, source.studentsCalls)
        assertEquals(listOf(ClassTab.Info, ClassTab.Schedule, ClassTab.Tracking, ClassTab.Exams), classTabs(abilities))
        assertEquals(ClassTab.Schedule, firstClassTab(abilities))
        // Sĩ số falls back to the class's count
        assertEquals(20, vm.uiState.value.classSize)
    }

    @Test
    fun studentsLeaveAndTheListReloads() = runTest(dispatcher) {
        val source = FakeClassroom()
        val (vm, events) = classVm(source)
        assertEquals(listOf("s1", "s2"), vm.uiState.value.visibleStudents.map { it.id })
        assertEquals(2, vm.uiState.value.classSize)

        vm.askRemove(source.studentList[0])
        vm.confirmRemove()
        advanceUntilIdle()
        assertEquals(listOf("remove s1"), source.writes)
        assertEquals(UiText.Res(R.string.student_left_class, listOf("Nguyễn Văn An")), (events.single() as ClassEvent.Message).text)
        assertEquals(listOf("s2"), vm.uiState.value.visibleStudents.map { it.id })
        assertEquals(2, vm.uiState.value.leftCount)
    }

    @Test
    fun transferOffersOtherClassesAndKeepsTheSheetOnRefusal() = runTest(dispatcher) {
        val source = FakeClassroom()
        val (vm, events) = classVm(source)
        vm.openTransfer(source.studentList[1])
        advanceUntilIdle()
        assertEquals(listOf("c2"), vm.uiState.value.transferChoices.map { it.id })

        vm.chooseTransfer("c2")
        source.fail = "Học sinh đã ở lớp này"
        vm.confirmTransfer()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.transfer)

        vm.confirmTransfer()
        advanceUntilIdle()
        assertNull(vm.uiState.value.transfer)
        assertEquals(listOf("transfer s2 c2"), source.writes)
        assertEquals(UiText.Res(R.string.transferred), (events.last() as ClassEvent.Message).text)
    }

    @Test
    fun scheduleSavesOnlyWhenChangedAndSurvivesProcessDeath() = runTest(dispatcher) {
        val source = FakeClassroom()
        val handle = SavedStateHandle()
        val (vm, events) = classVm(source, handle = handle)
        assertEquals(listOf(2, 4), vm.uiState.value.days)
        vm.saveSchedule()
        advanceUntilIdle()
        assertTrue(source.writes.isEmpty())

        vm.toggleDay(6)
        assertTrue(vm.uiState.value.scheduleDirty)
        val (again, _) = classVm(source, handle = handle)
        assertEquals(listOf(2, 4, 6), again.uiState.value.days)

        again.saveSchedule()
        advanceUntilIdle()
        assertEquals(Triple(listOf(2, 4, 6), "18:00", "19:30"), source.schedules.single())
        assertFalse(again.uiState.value.scheduleDirty)
        assertTrue(events.isEmpty()) // the first screen's events
    }

    @Test
    fun generateNeedsASavedScheduleAndShowsTheResult() = runTest(dispatcher) {
        val source = FakeClassroom(cls = classDto("c1"))
        val (vm, events) = classVm(source)
        vm.generate("create")
        advanceUntilIdle()
        assertTrue(source.writes.isEmpty())

        source.cls = source.cls.copy(scheduleDays = listOf(2), scheduleStart = "18:00", scheduleEnd = "19:30")
        vm.refresh()
        advanceUntilIdle()
        source.generated = GenerateResult(3, 1)
        vm.generate("sync")
        advanceUntilIdle()
        assertEquals(listOf("generate sync"), source.writes)
        assertEquals(UiText.Res(R.string.sessions_created_removed, listOf(3, 1)), (events.single() as ClassEvent.Message).text)
    }

    @Test
    fun extraSessionAndDeleteSession() = runTest(dispatcher) {
        val source = FakeClassroom(sessionList = listOf(session("x1", "2026-11-17", 7)))
        val (vm, events) = classVm(source)
        vm.addExtra()
        advanceUntilIdle()
        assertTrue(source.writes.isEmpty())

        vm.setExtraDate("2026-11-28")
        vm.addExtra()
        advanceUntilIdle()
        assertNull(vm.uiState.value.extraDate)

        vm.askDelete(source.sessionList[0])
        vm.confirmDelete()
        advanceUntilIdle()
        assertEquals(listOf("addSession 2026-11-28", "deleteSession x1"), source.writes)
        assertEquals(
            listOf(UiText.Res(R.string.session_added), UiText.Res(R.string.session_deleted, listOf(7))),
            events.map { (it as ClassEvent.Message).text },
        )
    }

    @Test
    fun sessionsShowFifteenAtATimeAndSortChangeStartsAgain() = runTest(dispatcher) {
        val list = (1..40).map { session("x$it", "2026-${if (it <= 20) "10" else "11"}-${((it - 1) % 20 + 1).toString().padStart(2, '0')}", it) }
        val (vm, _) = classVm(FakeClassroom(sessionList = list))
        assertEquals(15, vm.uiState.value.shownSessions)
        vm.showMoreSessions()
        vm.showMoreSessions()
        vm.showMoreSessions()
        assertEquals(45, vm.uiState.value.shownSessions)
        vm.showMoreSessions()
        assertEquals(45, vm.uiState.value.shownSessions)
        vm.setOrder(SessionOrder.Number)
        assertEquals(15, vm.uiState.value.shownSessions)
        assertEquals("x1", vm.uiState.value.orderedSessions.first().id)
    }

    @Test
    fun archiveAsksThenTellsUpdated() = runTest(dispatcher) {
        val source = FakeClassroom()
        val (vm, events) = classVm(source)
        vm.askArchive()
        assertTrue(vm.uiState.value.confirmArchive)
        vm.confirmArchive()
        advanceUntilIdle()
        assertEquals(listOf("archive c1 true"), source.writes)
        assertEquals("ARCHIVED", vm.uiState.value.cls?.status)
        assertEquals(UiText.Res(R.string.updated), (events.single() as ClassEvent.Message).text)
    }

    @Test
    fun aFailedReloadKeepsTheOldData() = runTest(dispatcher) {
        val source = FakeClassroom()
        val (vm, _) = classVm(source)
        source.classDetailFails = true
        vm.refresh()
        advanceUntilIdle()
        assertEquals("Starters 3A", vm.uiState.value.cls?.name)
        assertNotNull(vm.uiState.value.error)
    }

    // ───── Buổi học ─────

    private val detail = SessionDetailDto(
        id = "x1", classId = "c1", className = "Starters 3A", date = "2026-11-24T00:00:00.000Z", number = 12, total = 3,
        students = listOf(
            sessionStudent("s1", "Nguyễn Văn An", status = "P", homework = "D"),
            sessionStudent("s2", "Trần Thị Bình"),
            sessionStudent("s3", "Lê Minh Châu"),
        ),
    )

    private fun TestScope.sessionVm(source: FakeClassroom, canEdit: Boolean = true, handle: SavedStateHandle = SavedStateHandle()): Pair<SessionViewModel, MutableList<SessionEvent>> {
        val vm = SessionViewModel("x1", handle, source, canEdit) { today }
        val events = collect(vm.events)
        advanceUntilIdle()
        return vm to events
    }

    @Test
    fun tapsCountAndSaveOnlyChangedStudents() = runTest(dispatcher) {
        val source = FakeClassroom(detail = detail)
        val (vm, events) = sessionVm(source)
        assertEquals(1, vm.uiState.value.counts.here)

        vm.tapStatus("s2", "A")
        vm.tapStatus("s3", "P")
        vm.tapStatus("s3", "P") // the selected code clears
        vm.tapHomework("s2", "N")
        assertEquals(1, vm.uiState.value.counts.away)
        assertTrue(vm.uiState.value.dirty)

        vm.save()
        advanceUntilIdle()
        assertEquals(listOf(AttendanceItem("s2", "A", "N")), source.attendance.single())
        assertEquals(UiText.Res(R.string.attendance_saved, listOf(1)), (events.single() as SessionEvent.Message).text)
        assertFalse(vm.uiState.value.dirty)
        assertEquals("A", vm.uiState.value.statusOf(vm.uiState.value.detail!!.students[1]))
    }

    @Test
    fun restBoxesFillEmptyStudentsOnSave() = runTest(dispatcher) {
        val source = FakeClassroom(detail = detail)
        val (vm, _) = sessionVm(source)
        vm.setRestPresent(true)
        vm.setRestHomework(true)
        vm.save()
        advanceUntilIdle()
        assertEquals(listOf(AttendanceItem("s2", "P", "D"), AttendanceItem("s3", "P", "D")), source.attendance.single())
    }

    @Test
    fun nothingToSaveAndDiscard() = runTest(dispatcher) {
        val source = FakeClassroom(detail = detail)
        val (vm, events) = sessionVm(source)
        vm.save()
        advanceUntilIdle()
        assertEquals(UiText.Res(R.string.nothing_to_save), (events.single() as SessionEvent.Message).text)

        vm.tapStatus("s1", "A")
        vm.discard()
        assertFalse(vm.uiState.value.dirty)
        assertTrue(source.writes.isEmpty())
    }

    @Test
    fun leavingWithChangesAsksFirst() = runTest(dispatcher) {
        val (vm, _) = sessionVm(FakeClassroom(detail = detail))
        assertTrue(vm.requestLeave())
        vm.tapStatus("s2", "P")
        assertFalse(vm.requestLeave())
        assertTrue(vm.uiState.value.askLeave)
        vm.stay()
        assertFalse(vm.uiState.value.askLeave)
    }

    @Test
    fun editsSurviveProcessDeath() = runTest(dispatcher) {
        val source = FakeClassroom(detail = detail)
        val handle = SavedStateHandle()
        val (vm, _) = sessionVm(source, handle = handle)
        vm.tapStatus("s1", "P") // clears the saved P
        vm.setRestHomework(true)
        val (again, _) = sessionVm(source, handle = handle)
        assertNull(again.uiState.value.statusOf(detail.students[0]))
        assertTrue(again.uiState.value.edited(detail.students[0]))
        assertTrue(again.uiState.value.restHomework)
    }

    @Test
    fun viewOnlyIgnoresTaps() = runTest(dispatcher) {
        val (vm, _) = sessionVm(FakeClassroom(detail = detail), canEdit = false)
        vm.tapStatus("s2", "P")
        assertFalse(vm.uiState.value.dirty)
    }

    @Test
    fun aFailedSaveKeepsTheEdits() = runTest(dispatcher) {
        val source = FakeClassroom(detail = detail)
        val (vm, events) = sessionVm(source)
        vm.tapStatus("s2", "P")
        source.fail = "Buổi học không tồn tại"
        vm.save()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.dirty)
        assertEquals(1, events.size)
    }

    // ───── Tạo bài kiểm tra / Sửa bài kiểm tra ─────

    private val classSessions = listOf(session("x1", "2026-11-17", 11), session("x2", "2026-11-24", 12), session("x3", "2026-11-26", 13))

    @Test
    fun newExamLinksTodaysSessionAndFirstCategory() = runTest(dispatcher) {
        val source = FakeClassroom(sessionList = classSessions)
        val vm = ExamFormViewModel(null, "c1", SavedStateHandle(), source, canAi = true) { today }
        advanceUntilIdle()
        val s = vm.uiState.value
        assertEquals("2026-11-24", s.date)
        assertEquals("x2", s.sessionId)
        assertEquals("k1", s.categoryId)
        assertEquals(listOf("x2", "x3", "x1"), s.sessionChoices.map { it.id })
    }

    @Test
    fun dateAndSessionFollowEachOther() = runTest(dispatcher) {
        val source = FakeClassroom(sessionList = classSessions)
        val vm = ExamFormViewModel(null, "c1", SavedStateHandle(), source, canAi = true) { today }
        advanceUntilIdle()
        vm.setSession("x3")
        assertEquals("2026-11-26", vm.uiState.value.date)
        vm.setDate("2026-11-25")
        assertNull(vm.uiState.value.sessionId)
        vm.setDate("2026-11-17")
        assertEquals("x1", vm.uiState.value.sessionId)
        vm.setSession(null)
        assertEquals("2026-11-17", vm.uiState.value.date)
    }

    @Test
    fun newExamSavesWithTheAccountsGradingMode() = runTest(dispatcher) {
        val source = FakeClassroom(sessionList = classSessions)
        val vm = ExamFormViewModel(null, "c1", SavedStateHandle(), source, canAi = false) { today }
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.save()
        assertTrue(vm.uiState.value.titleMissing)
        vm.setTitle("Kiểm tra Unit 5")
        vm.setMaxScore("5000")
        vm.save()
        advanceUntilIdle()
        val (classId, mode, input) = source.examInputs.single()
        assertEquals("c1", classId)
        assertEquals("MANUAL", mode)
        assertEquals(1000.0, input.maxScore, 0.0)
        assertNull(input.questionCount)
        assertEquals(ExamSaved("e-new", created = true, UiText.Res(R.string.exam_created)), events.single())
    }

    @Test
    fun newExamWithoutAClassAsksForOne() = runTest(dispatcher) {
        val source = FakeClassroom()
        val vm = ExamFormViewModel(null, null, SavedStateHandle(), source, canAi = true) { today }
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.classes.size)
        vm.setTitle("Kiểm tra")
        vm.save()
        assertTrue(vm.uiState.value.classMissing)
        assertTrue(source.writes.isEmpty())
    }

    @Test
    fun gradedAiExamLocksQuestionCount() = runTest(dispatcher) {
        val graded = exam(mapOf(SubmissionStatus.GRADED to 3)).copy(
            classRef = ClassRef("c1", "Starters 3A"), session = SessionRef("x1", "2026-11-17T00:00:00.000Z"), options = "ABCDE",
        )
        val source = FakeClassroom(sessionList = classSessions, examList = listOf(graded))
        val vm = ExamFormViewModel("e1", null, SavedStateHandle(), source, canAi = true) { today }
        val events = collect(vm.events)
        advanceUntilIdle()
        val s = vm.uiState.value
        assertTrue(s.aiFields)
        assertTrue(s.graded)
        assertEquals("x1", s.sessionId)
        assertEquals("2026-10-16", s.date)
        assertEquals("ABCDE", s.options)
        assertNull(s.categoryId) // editing never picks a category on its own
        vm.save()
        advanceUntilIdle()
        assertEquals(40, source.examInputs.single().third.questionCount)
        assertEquals(ExamSaved("e1", created = false, UiText.Res(R.string.saved)), events.single())
    }

    // ───── Quản lý lớp học: Lưu trữ lớp / Mở lại lớp ─────

    @Test
    fun classListArchivesAfterConfirmAndReopens() = runTest(dispatcher) {
        val classroom = FakeClassroom()
        val list = FakeClassSource(listOf(classDto("c1", "Starters 3A")))
        val vm = ClassListViewModel(list, canPickTeacher = true, classroom = classroom, canEdit = true)
        val events = collect(vm.events)
        collect(vm.uiState)
        advanceUntilIdle()
        val calls = list.calls.size

        vm.askArchive(classDto("c1", "Starters 3A"))
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.confirmArchive)
        vm.confirmArchive()
        advanceUntilIdle()
        vm.reopen(classDto("c1", "Starters 3A"))
        advanceUntilIdle()
        assertEquals(listOf("archive c1 true", "archive c1 false"), classroom.writes)
        assertEquals(
            listOf(UiText.Res(R.string.class_archived_done, listOf("Starters 3A")), UiText.Res(R.string.class_reopened_done, listOf("Starters 3A"))),
            events,
        )
        assertTrue(list.calls.size > calls) // the list reloads after each change
    }
}
