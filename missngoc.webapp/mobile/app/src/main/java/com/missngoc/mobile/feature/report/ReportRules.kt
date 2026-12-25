package com.missngoc.mobile.feature.report

import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.remote.QuestionStatDto
import com.missngoc.mobile.data.remote.QuestionStatsVersionDto
import com.missngoc.mobile.data.remote.ReportRowDto
import com.missngoc.mobile.data.remote.TopWrongDto
import com.missngoc.mobile.feature.gradebook.cellText
import kotlin.math.roundToInt

// Rules of Bảng điểm (web: ReportPage.tsx) and Thống kê câu sai (web: QuestionStats.tsx).

/** A row opens Duyệt bài with GRD.USER, when its paper is graded or waiting for review. */
fun canOpenRow(row: ReportRowDto, canReview: Boolean): Boolean =
    canReview && row.submissionId != null && row.status in setOf(SubmissionStatus.GRADED, SubmissionStatus.NEEDS_REVIEW)

/** The card's second line on a phone: "Đúng 34 câu", or the note ("Vắng"). */
fun reportCardLine(row: ReportRowDto): String {
    val correct = row.cells["correctCount"]?.value
    return if (correct != null) "Đúng ${cellText(correct)} câu" else cellText(row.cells["note"]?.value)
}

/** "Đã chấm x/y". */
fun gradedText(graded: Int, total: Int): String = "$graded/$total"

/** A summary number, or "—" when there is none yet. */
fun summaryText(value: Double?): String = value?.let { cellText(it) } ?: "—"

// ───── Thống kê câu sai ─────

/** Most-missed first; questions nobody answered last. The sort is stable, so ties keep question order. */
fun questionsInOrder(questions: List<QuestionStatDto>): List<QuestionStatDto> = questions.sortedBy { it.correctRate ?: 1.0 }

/** "Đúng / đã làm": "12/28", or "—" when nobody answered. */
fun ratioText(q: QuestionStatDto): String = q.correctRate?.let { "${(it * q.answered).roundToInt()}/${q.answered}" } ?: "—"

/** Up to 3 accepted answers, then "…": "A", "twice / two times / 2 times …". */
fun answerText(correct: List<String>): String = correct.take(3).joinToString(" / ") + if (correct.size > 3) " …" else ""

fun percentOf(rate: Double): Int = (rate * 100).roundToInt()

/** The bar turns red below 50 %, as the web's `status="exception"`. */
fun isLowRate(rate: Double): Boolean = rate < 0.5

/** "B (5 bài)", or "" when nobody got it wrong. */
fun topWrongText(top: TopWrongDto?): String = top?.let { "${it.choice} (${it.count} bài)" }.orEmpty()

/** "Mã đề A · 14 bài", "Mã đề chung · 28 bài": shown when the exam has more than one version. */
fun versionTitle(v: QuestionStatsVersionDto): String =
    (if (v.versionCode.isNotEmpty()) "Mã đề ${v.versionCode}" else "Mã đề chung") + " · ${v.submissions} bài"
