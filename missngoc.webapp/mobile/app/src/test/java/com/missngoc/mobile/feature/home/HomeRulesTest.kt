package com.missngoc.mobile.feature.home

import com.missngoc.mobile.testing.classDto
import com.missngoc.mobile.testing.exam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** DashboardPage.tsx has no unit tests; the examples follow its code and the wireframe in UI-SCREENS.md section 6. */
class HomeRulesTest {
    private fun e(id: String, date: String = "2026-10-16", vararg counts: Pair<String, Int>) =
        exam(counts = counts.toMap()).copy(id = id, title = "Bài $id", examDate = date)

    @Test
    fun reviewComesFirstThenGrading() {
        // Wireframe: "3 bài cần duyệt" / "và 5 bài chờ chấm"
        val exams = listOf(
            e("a", "2026-10-01", "UPLOADED" to 4, "FAILED" to 1, "total" to 20),
            e("b", "2026-10-02", "NEEDS_REVIEW" to 3, "GRADED" to 10, "total" to 12),
        )
        val s = homeSummary(exams)
        assertEquals(Lead.Review(3), s.lead)
        assertEquals(5, s.alsoAwaiting)
        assertEquals("b", s.nextExam?.id) // the first exam to review, even after one to grade
    }

    @Test
    fun gradingWhenNothingToReview() {
        val s = homeSummary(listOf(e("a", counts = *arrayOf("GRADED" to 5, "total" to 5)), e("b", counts = *arrayOf("UPLOADED" to 2, "total" to 6))))
        assertEquals(Lead.Grade(2), s.lead)
        assertNull(s.alsoAwaiting)
        assertEquals("b", s.nextExam?.id)
    }

    @Test
    fun nothingWaiting() {
        val s = homeSummary(listOf(e("a", counts = *arrayOf("GRADED" to 5, "total" to 5))))
        assertEquals(Lead.Nothing, s.lead)
        assertNull(s.nextExam)
        assertEquals(Lead.Nothing, homeSummary(emptyList()).lead)
    }

    @Test
    fun meterLeavesAbsentStudentsOut() {
        val s = homeSummary(listOf(e("a", counts = *arrayOf("GRADED" to 20, "ABSENT" to 2, "total" to 30)), e("b", counts = *arrayOf("total" to 32))))
        assertEquals(20, s.graded)
        assertEquals(60, s.expected)
        assertEquals("20 / 28", gradedText(e("a", counts = *arrayOf("GRADED" to 20, "ABSENT" to 2, "total" to 30))))
    }

    @Test
    fun sixRecentExamsLatestFirstAndSixClasses() {
        val exams = (1..8).map { e("$it", "2026-10-%02d".format(it)) }
        assertEquals(listOf("8", "7", "6", "5", "4", "3"), recentExams(exams.shuffled()).map { it.id })
        val classes = (1..9).map { classDto("$it") }
        assertEquals(6, topClasses(classes).size)
        assertEquals(180, studentTotal(classes)) // 9 classes of 20
    }
}
