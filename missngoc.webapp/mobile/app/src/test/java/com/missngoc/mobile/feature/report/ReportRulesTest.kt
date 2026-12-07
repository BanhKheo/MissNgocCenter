package com.missngoc.mobile.feature.report

import com.missngoc.mobile.data.remote.QuestionStatDto
import com.missngoc.mobile.data.remote.QuestionStatsVersionDto
import com.missngoc.mobile.data.remote.TopWrongDto
import com.missngoc.mobile.testing.reportRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules of Bảng điểm (ReportPage.tsx) and Thống kê câu sai (QuestionStats.tsx). */
class ReportRulesTest {
    @Test
    fun rowOpensReviewWhenGradedOrWaitingWithPermission() {
        assertTrue(canOpenRow(reportRow("an", "An", "GRADED", 8.0), canReview = true))
        assertTrue(canOpenRow(reportRow("an", "An", "NEEDS_REVIEW", 8.0), canReview = true))
        assertFalse(canOpenRow(reportRow("an", "An", "GRADED", 8.0), canReview = false)) // no GRD.USER
        assertFalse(canOpenRow(reportRow("an", "An", "ABSENT", null), canReview = true))
        assertFalse(canOpenRow(reportRow("an", "An", "GRADED", 8.0, submissionId = null), canReview = true))
    }

    @Test
    fun cardLineAndSummaryTexts() {
        assertEquals("Đúng 34 câu", reportCardLine(reportRow("an", "An", "GRADED", 8.0)))
        assertEquals("Vắng", reportCardLine(reportRow("an", "An", "ABSENT", null)))
        assertEquals("18/28", gradedText(18, 28))
        assertEquals("7.25", summaryText(7.25))
        assertEquals("—", summaryText(null))
    }

    @Test
    fun mostMissedFirstAndUnansweredLast() {
        val qs = listOf(
            QuestionStatDto(1, correctRate = 0.9),
            QuestionStatDto(2, correctRate = null),
            QuestionStatDto(3, correctRate = 0.2),
            QuestionStatDto(4, correctRate = 0.9),
            QuestionStatDto(5, correctRate = 1.0),
        )
        // Ties keep question order; null counts as 1, as the web's `?? 1`
        assertEquals(listOf(3, 1, 4, 2, 5), questionsInOrder(qs).map { it.q })
    }

    @Test
    fun ratioPercentAndTopWrongAsOnTheWeb() {
        assertEquals("12/28", ratioText(QuestionStatDto(1, answered = 28, correctRate = 0.429)))
        assertEquals("—", ratioText(QuestionStatDto(1, answered = 0, correctRate = null)))
        assertEquals(43, percentOf(0.429))
        assertEquals(50, percentOf(0.5))
        assertTrue(isLowRate(0.49))
        assertFalse(isLowRate(0.5))
        assertEquals("B (5 bài)", topWrongText(TopWrongDto("B", 5)))
        assertEquals("", topWrongText(null))
    }

    @Test
    fun answersShowThreeThenEllipsis() {
        assertEquals("A", answerText(listOf("A")))
        assertEquals("twice / two times / 2 times", answerText(listOf("twice", "two times", "2 times")))
        assertEquals("a / b / c …", answerText(listOf("a", "b", "c", "d")))
    }

    @Test
    fun versionTitles() {
        assertEquals("Mã đề A · 14 bài", versionTitle(QuestionStatsVersionDto("A", 14)))
        assertEquals("Mã đề chung · 28 bài", versionTitle(QuestionStatsVersionDto("", 28)))
    }
}
