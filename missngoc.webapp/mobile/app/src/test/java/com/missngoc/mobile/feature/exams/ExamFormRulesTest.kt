package com.missngoc.mobile.feature.exams

import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.remote.CategoryDto
import com.missngoc.mobile.testing.exam
import com.missngoc.mobile.testing.session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules of "Tạo bài kiểm tra" / "Sửa bài kiểm tra", with the examples of the web's ExamFormModal.tsx. */
class ExamFormRulesTest {
    private val sessions = listOf(
        session("a", "2026-11-17", 10),
        session("b", "2026-11-24", 11),
        session("c", "2026-11-26", 12),
        session("d", "2026-12-01", 13),
    )

    @Test
    fun aDateWithASessionLinksIt() {
        assertEquals("b", sessionOnDate(sessions, "2026-11-24"))
        assertEquals("b", sessionOnDate(sessions, "2026-11-24T00:00:00.000Z"))
        assertNull(sessionOnDate(sessions, "2026-11-25"))
    }

    @Test
    fun aSessionSetsItsDate() {
        assertEquals("2026-11-26", dateOfSession(sessions, "c"))
        assertNull(dateOfSession(sessions, null))
        assertNull(dateOfSession(sessions, "gone"))
    }

    @Test
    fun sessionOptionsAreNearestFirstLaterOnTies() {
        // 25/11: 24/11 and 26/11 are both one day away; the later one comes first
        assertEquals(listOf("c", "b", "d", "a"), sessionOptions(sessions, "2026-11-25").map { it.id })
    }

    @Test
    fun sessionLabelHasWeekdayAndFullDate() {
        assertEquals("Buổi 11 · T3 24/11/2026", sessionOptionLabel(sessions[1]))
    }

    @Test
    fun categoriesFollowSortOrder() {
        val list = listOf(CategoryDto("k2", "Giữa kỳ", 2.0, 2), CategoryDto("k1", "Thường xuyên", 1.0, 1))
        assertEquals(listOf("k1", "k2"), sortedCategories(list).map { it.id })
    }

    @Test
    fun aiFieldsLockOnceGradedOrInReview() {
        assertFalse(examGraded(exam()))
        assertFalse(examGraded(exam(mapOf(SubmissionStatus.UPLOADED to 3))))
        assertTrue(examGraded(exam(mapOf(SubmissionStatus.GRADED to 1))))
        assertTrue(examGraded(exam(mapOf(SubmissionStatus.NEEDS_REVIEW to 1))))
    }

    @Test
    fun numbersStayInRange() {
        assertEquals(1.0, clampNumber("0", 1.0, 1000.0)!!, 0.0)
        assertEquals(1000.0, clampNumber("5000", 1.0, 1000.0)!!, 0.0)
        assertEquals(9.5, clampNumber(" 9,5 ", 1.0, 1000.0)!!, 0.0)
        assertNull(clampNumber("abc", 1.0, 1000.0))
    }

    @Test
    fun attendanceTeachersEditOnlyManualExams() {
        assertTrue(canEditExam(exam(mode = "AI"), examAdmin = true, attendance = false))
        assertFalse(canEditExam(exam(mode = "AI"), examAdmin = false, attendance = true))
        assertTrue(canEditExam(exam(mode = "MANUAL"), examAdmin = false, attendance = true))
        assertFalse(canEditExam(exam(mode = "MANUAL"), examAdmin = false, attendance = false))
    }
}
