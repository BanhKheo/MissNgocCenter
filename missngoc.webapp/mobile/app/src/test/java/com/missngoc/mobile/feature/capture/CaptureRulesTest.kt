package com.missngoc.mobile.feature.capture

import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.local.entity.StudentEntity
import com.missngoc.mobile.testing.examEntity
import com.missngoc.mobile.testing.pending
import com.missngoc.mobile.testing.row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chụp bài rules, as CapturePage.tsx and StudentCapture.tsx. */
class CaptureRulesTest {
    private val rows = listOf(
        row("a", images = 1),
        row("b"),
        row("c", status = SubmissionStatus.ABSENT),
        row("d"),
    )

    @Test
    fun refusedPhotoWinsOverWaiting() {
        val list = listOf(pending("b"), pending("b", failed = true), pending("d"))
        assertEquals(PhoneState.Refused, phoneState(list, "e1", "b"))
        assertEquals(PhoneState.Waiting, phoneState(list, "e1", "d"))
        assertEquals(PhoneState.None, phoneState(list, "e1", "a"))
        assertEquals(PhoneState.None, phoneState(list, "other", "b"))
    }

    @Test
    fun photoOnThePhoneCountsAsHavingOne() {
        assertTrue(hasImage(rows[0], emptyList(), "e1"))
        assertTrue(hasImage(rows[1], listOf(pending("b")), "e1"))
        assertFalse(hasImage(rows[1], listOf(pending("b", exam = "e2")), "e1"))
    }

    @Test
    fun nextSkipsAbsentAndPhotographedAndWrapsRound() {
        val has = { r: com.missngoc.mobile.data.remote.SubmissionRowDto -> r.imageCount > 0 }
        assertEquals("d", nextAfter(rows, "b", has)?.studentId)
        assertEquals("b", nextAfter(rows, "d", has)?.studentId)
        assertEquals("b", nextAfter(rows, "a", has)?.studentId)
    }

    @Test
    fun nextIsNullWhenEveryoneElseHasAPhoto() {
        val all = listOf(row("a", images = 1), row("b"), row("c", status = SubmissionStatus.ABSENT))
        assertNull(nextAfter(all, "b") { it.imageCount > 0 })
        assertNull(nextAfter(emptyList(), "b") { false })
    }

    @Test
    fun onlyAiExamsTakePhotos() {
        val list = listOf(examEntity("1"), examEntity("2", mode = "MANUAL"))
        assertEquals(listOf("1"), capturable(list).map { it.id })
    }

    @Test
    fun defaultExamIsSavedThenMissingThenFirst() {
        val list = listOf(examEntity("1"), examEntity("2", missing = 3), examEntity("3", waiting = 1))
        assertEquals("3", defaultExam(list, "3")?.id)
        assertEquals("2", defaultExam(list, "gone")?.id)
        assertEquals("1", defaultExam(listOf(examEntity("1"), examEntity("4")), null)?.id)
        assertNull(defaultExam(emptyList(), null))
    }

    @Test
    fun progressCountsPresentStudentsAndPhonePhotos() {
        val progress = captureProgress(rows) { hasImage(it, listOf(pending("d")), "e1") }
        assertEquals(CaptureProgress(done = 2, present = 3), progress)
        assertFalse(progress.complete)
        assertTrue(CaptureProgress(3, 3).complete)
        assertFalse(CaptureProgress(0, 0).complete)
    }

    @Test
    fun offlineRowsAreUnknown() {
        val saved = listOf(StudentEntity("s1", "c1", "HS01", "An", 0))
        val r = offlineRows(saved).single()
        assertEquals(SubmissionStatus.UNKNOWN, r.status)
        assertEquals("An", r.fullName)
    }

    @Test
    fun queueSummarySplitsWaitingAndRefused() {
        val q = queueSummary(listOf(pending("a"), pending("b", failed = true), pending("c")))
        assertEquals(2, q.waiting)
        assertEquals(listOf("b"), q.refused.map { it.studentId })
        assertTrue(q.any)
        assertFalse(queueSummary(emptyList()).any)
    }

    @Test
    fun photosAreOffWhileGrading() {
        assertTrue(photoBusy(SubmissionStatus.QUEUED))
        assertTrue(photoBusy(SubmissionStatus.PROCESSING))
        assertFalse(photoBusy(SubmissionStatus.GRADED))
    }
}
