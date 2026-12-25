package com.missngoc.mobile.feature.review

import androidx.lifecycle.SavedStateHandle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.feature.home.HomeViewModel
import com.missngoc.mobile.feature.home.Lead
import com.missngoc.mobile.testing.FakeOpenExams
import com.missngoc.mobile.testing.FakeReview
import com.missngoc.mobile.testing.answer
import com.missngoc.mobile.testing.classDto
import com.missngoc.mobile.testing.detail
import com.missngoc.mobile.testing.exam
import com.missngoc.mobile.testing.row
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val rowsAB = listOf(
        row("a", "Nguyễn Văn An", SubmissionStatus.NEEDS_REVIEW, images = 1),
        row("b", "Trần Thị Bình", SubmissionStatus.NEEDS_REVIEW, images = 1),
    )

    private fun fake() = FakeReview(
        mutableMapOf("sub-a" to detail("sub-a", name = "Nguyễn Văn An"), "sub-b" to detail("sub-b", name = "Trần Thị Bình")),
        rowsAB,
    )

    private fun TestScope.review(source: FakeReview, canEdit: Boolean = true, handle: SavedStateHandle = SavedStateHandle()): Pair<SubmissionReviewViewModel, MutableList<ReviewEvent>> {
        val vm = SubmissionReviewViewModel("e1", "sub-a", handle, source, canEdit)
        val events = mutableListOf<ReviewEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        advanceUntilIdle()
        return vm to events
    }

    // ───── Duyệt bài ─────

    @Test
    fun loadsWithOnlyUncertainOn() = runTest(dispatcher) {
        val (vm, _) = review(fake())
        val state = vm.uiState.value
        assertEquals("sub-a", state.detail?.id)
        assertTrue(state.onlyUncertain)
        assertEquals(listOf(1, 2), state.shown.map { it.q })
    }

    @Test
    fun oneTapSavesWithIfMatchAndClosesTheSheet() = runTest(dispatcher) {
        val source = fake()
        val (vm, _) = review(source)
        vm.openCell(1)
        assertEquals(1, vm.uiState.value.openQ)
        vm.choose(1, "C")
        assertNull(vm.uiState.value.openQ) // closed at once
        advanceUntilIdle()
        assertEquals(listOf(Triple("sub-a", 1, "C")), source.answers)
        assertEquals(listOf(1), source.sentVersions)
        val state = vm.uiState.value
        assertEquals(2, state.detail?.version)
        assertFalse(state.saving)
        // The corrected cell stays in view under "Chỉ câu cần duyệt"
        assertEquals(listOf(1, 2), state.shown.map { it.q })
    }

    @Test
    fun dashClearsTheAnswer() = runTest(dispatcher) {
        val source = fake()
        val (vm, _) = review(source)
        vm.openCell(2)
        vm.choose(2, null)
        advanceUntilIdle()
        assertEquals(Triple("sub-a", 2, null), source.answers.single())
    }

    @Test
    fun conflict412WarnsAndReloadsTheLatestPaper() = runTest(dispatcher) {
        val source = fake().apply { conflictOnce = true }
        val (vm, events) = review(source)
        vm.openCell(1)
        vm.choose(1, "C")
        advanceUntilIdle()
        assertEquals(ReviewEvent.Message(UiText.Res(R.string.review_conflict), warning = true), events.single())
        assertEquals(2, source.detailCalls)
        assertEquals(2, vm.uiState.value.detail?.version) // the other person's version
        assertTrue(source.answers.isEmpty())
        // The next change sends the fresh version and succeeds
        vm.choose(1, "C")
        advanceUntilIdle()
        assertEquals(listOf(1, 2), source.sentVersions)
        assertEquals(3, vm.uiState.value.detail?.version)
    }

    @Test
    fun otherErrorsShowTheServersMessageAndKeepThePaper() = runTest(dispatcher) {
        val source = object : com.missngoc.mobile.data.repository.ReviewSource by fake() {
            override suspend fun setAnswer(submissionId: String, version: Int, q: Int, choice: String?) = throw IOException("offline")
        }
        val vm = SubmissionReviewViewModel("e1", "sub-a", SavedStateHandle(), source, true)
        val events = mutableListOf<ReviewEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        advanceUntilIdle()
        vm.choose(1, "C")
        advanceUntilIdle()
        assertTrue((events.single() as ReviewEvent.Message).text is UiText.Raw)
        assertEquals("sub-a", vm.uiState.value.detail?.id)
    }

    @Test
    fun confirmOpensTheNextPaperThenFinishes() = runTest(dispatcher) {
        val source = fake()
        val (vm, events) = review(source)
        vm.confirm()
        advanceUntilIdle()
        assertEquals(ReviewEvent.Message(UiText.Res(R.string.review_done_for, listOf("Nguyễn Văn An"))), events[0])
        assertEquals("sub-b", vm.uiState.value.submissionId)
        assertEquals("sub-b", vm.uiState.value.detail?.id)

        vm.confirm()
        advanceUntilIdle()
        assertEquals(listOf("sub-a", "sub-b"), source.confirmed)
        assertEquals(
            listOf(
                ReviewEvent.Message(UiText.Res(R.string.review_done_for, listOf("Trần Thị Bình"))),
                ReviewEvent.Message(UiText.Res(R.string.review_all_done)),
                ReviewEvent.Finished,
            ),
            events.drop(1),
        )
    }

    @Test
    fun confirmIsOffForAGradedPaperWithMatchingName() = runTest(dispatcher) {
        val source = fake().apply { papers["sub-a"] = detail("sub-a", status = SubmissionStatus.GRADED, uncertain = 0) }
        val (vm, _) = review(source)
        vm.confirm()
        advanceUntilIdle()
        assertTrue(source.confirmed.isEmpty())
    }

    @Test
    fun skipOpensTheNextWithoutSavingAndFinishesAfterTheLast() = runTest(dispatcher) {
        val source = fake()
        val (vm, events) = review(source)
        vm.setOnlyUncertain(false)
        vm.skip()
        advanceUntilIdle()
        assertEquals("sub-b", vm.uiState.value.detail?.id)
        assertTrue(vm.uiState.value.onlyUncertain) // back to the default for the new paper
        assertTrue(source.confirmed.isEmpty() && source.answers.isEmpty())
        source.rows.value = rowsAB.take(1).map { it.copy(studentId = "b", submissionId = "sub-b") }
        advanceUntilIdle()
        vm.skip()
        advanceUntilIdle()
        assertEquals(ReviewEvent.Finished, events.last())
    }

    @Test
    fun viewOnlyChangesNothing() = runTest(dispatcher) {
        val source = fake()
        val (vm, _) = review(source, canEdit = false)
        vm.openCell(1)
        assertNull(vm.uiState.value.openQ)
        vm.choose(1, "C")
        vm.setVersionCode("B")
        vm.confirm()
        advanceUntilIdle()
        assertTrue(source.answers.isEmpty())
        assertTrue(source.sentVersions.isEmpty())
        assertTrue(source.confirmed.isEmpty())
    }

    @Test
    fun aCorrectionInProgressSurvivesRotation() = runTest(dispatcher) {
        val source = fake().apply {
            papers["sub-a"] = detail("sub-a").let { d ->
                d.copy(answers = d.answers + answer(11, kind = TEXT_KIND, detected = "higter", status = MarkStatus.UNCLEAR, isCorrect = false, correct = listOf("higher"), needsReview = true))
            }
        }
        val handle = SavedStateHandle()
        val (first, _) = review(source, handle = handle)
        first.setOnlyUncertain(false)
        first.openCell(11)
        first.setDraft("  higher  ")
        // Rotation or process death: a new ViewModel from the same saved state
        val (again, _) = review(source, handle = handle)
        val state = again.uiState.value
        assertEquals(11, state.openQ)
        assertEquals("  higher  ", state.draft)
        assertFalse(state.onlyUncertain)
        again.saveText(11)
        advanceUntilIdle()
        assertEquals(Triple("sub-a", 11, "higher"), source.answers.single())
    }

    @Test
    fun afterNextPaperTheCurrentOneIsRemembered() = runTest(dispatcher) {
        val source = fake()
        val handle = SavedStateHandle()
        val (vm, _) = review(source, handle = handle)
        vm.skip()
        advanceUntilIdle()
        val (again, _) = review(source, handle = handle)
        assertEquals("sub-b", again.uiState.value.detail?.id)
    }

    @Test
    fun versionCodeIsSentWithIfMatch() = runTest(dispatcher) {
        val source = fake().apply { papers["sub-a"] = detail("sub-a", codes = listOf("A", "B")).copy(versionCode = null) }
        val (vm, _) = review(source)
        vm.setVersionCode("B")
        advanceUntilIdle()
        assertEquals("B", vm.uiState.value.detail?.versionCode)
        assertEquals(listOf(1), source.sentVersions)
    }

    // ───── Cần duyệt, Bài cần duyệt ─────

    @Test
    fun inboxShowsExamsToReviewAndKeepsThemWhenOffline() = runTest(dispatcher) {
        val source = FakeOpenExams(listOf(exam(counts = mapOf("NEEDS_REVIEW" to 2)), exam(counts = mapOf("GRADED" to 3)).copy(id = "e2")))
        val vm = ReviewInboxViewModel(source)
        vm.reload()
        advanceUntilIdle()
        assertEquals(listOf("e1"), vm.uiState.value.items?.map { it.id })
        source.fail = true
        vm.reload()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.items?.size)
        assertTrue(vm.uiState.value.error != null)
    }

    @Test
    fun queueListsPapersToReview() = runTest(dispatcher) {
        val source = fake().apply { serverRows = rowsAB + row("c", "Lê Châu", SubmissionStatus.GRADED, images = 1) }
        val vm = ReviewQueueViewModel("e1", { exam() }, source)
        vm.reload()
        advanceUntilIdle()
        assertEquals("Unit 5 Test", vm.uiState.value.examTitle)
        assertEquals(listOf("a", "b"), vm.uiState.value.queue?.map { it.studentId })
    }

    // ───── Tổng quan ─────

    @Test
    fun homeLoadsBothPartsAndMarksTheOneThatFailed() = runTest(dispatcher) {
        val exams = FakeOpenExams(listOf(exam(counts = mapOf("NEEDS_REVIEW" to 3, "UPLOADED" to 5, "total" to 20))))
        var classesFail = false
        val vm = HomeViewModel(
            canClasses = true,
            canExams = true,
            loadClasses = { if (classesFail) throw IOException("offline") else Paged(listOf(classDto("1"), classDto("2")), 2, 1, 100) },
            openExams = exams,
            examTotal = { 1 },
        )
        vm.reload()
        advanceUntilIdle()
        var state = vm.uiState.value
        assertEquals(Lead.Review(3), state.summary?.lead)
        assertEquals(2, state.classTotal)
        assertEquals(1, state.examTotal)
        assertFalse(state.anyFailed)

        classesFail = true
        vm.reload()
        advanceUntilIdle()
        state = vm.uiState.value
        assertTrue(state.classesFailed)
        assertFalse(state.examsFailed)
        assertEquals(2, state.classes?.size) // data kept
    }

    @Test
    fun homeAsksOnlyWhatThePermissionsAllow() = runTest(dispatcher) {
        var classCalls = 0
        val exams = FakeOpenExams(emptyList())
        val vm = HomeViewModel(false, true, { classCalls++; Paged(emptyList<ClassDto>(), 0, 1, 100) }, exams, { 0 })
        vm.reload()
        advanceUntilIdle()
        assertEquals(0, classCalls)
        assertNull(vm.uiState.value.classes)
        assertEquals(Lead.Nothing, vm.uiState.value.summary?.lead)
    }
}
