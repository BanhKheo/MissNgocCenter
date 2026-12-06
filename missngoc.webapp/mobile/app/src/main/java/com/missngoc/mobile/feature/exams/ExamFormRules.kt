package com.missngoc.mobile.feature.exams

import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.epochDay
import com.missngoc.mobile.core.util.weekdayLabel
import com.missngoc.mobile.core.util.ymd
import com.missngoc.mobile.data.remote.CategoryDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.SessionDto
import com.missngoc.mobile.util.formatDate
import kotlin.math.abs

// Rules of "Tạo bài kiểm tra" / "Sửa bài kiểm tra", ported from the web's ExamFormModal.tsx.

/** The session on [date], if the class has one: a date with a session links it, a date without one unlinks. */
fun sessionOnDate(sessions: List<SessionDto>, date: String): String? = sessions.firstOrNull { ymd(it.date) == ymd(date) }?.id

/** The date a chosen session sets; null for "Không gắn buổi học" or an unknown session. */
fun dateOfSession(sessions: List<SessionDto>, sessionId: String?): String? =
    sessionId?.let { id -> sessions.firstOrNull { it.id == id }?.let { ymd(it.date) } }

/** Session options after "Không gắn buổi học": nearest to today first; at the same distance the later one first. */
fun sessionOptions(sessions: List<SessionDto>, today: String): List<SessionDto> {
    val now = epochDay(today)
    return sessions.sortedWith(compareBy<SessionDto> { abs(epochDay(it.date) - now) }.thenByDescending { ymd(it.date) })
}

/** "Buổi 12 · T3 24/11/2026". */
fun sessionOptionLabel(session: SessionDto): String =
    "Buổi ${session.number} · ${weekdayLabel(session.date)} ${formatDate(session.date)}"

/** Loại bài by sort order; a new exam starts with the first one. */
fun sortedCategories(categories: List<CategoryDto>): List<CategoryDto> = categories.sortedBy { it.sortOrder }

/** Số câu and Bộ lựa chọn are locked once papers have results. */
fun examGraded(exam: ExamDto): Boolean = exam.count(SubmissionStatus.GRADED) + exam.count(SubmissionStatus.NEEDS_REVIEW) > 0

/** A number field kept in range like antd's InputNumber: below the minimum goes up, above the maximum down. */
fun clampNumber(text: String, min: Double, max: Double): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.coerceIn(min, max)

/** Sửa thông tin bài, Lưu trữ / Mở lại: EXAM.AD, or ATT.USER for a manual exam (ExamDetailPage.tsx). */
fun canEditExam(exam: ExamDto, examAdmin: Boolean, attendance: Boolean): Boolean = examAdmin || (exam.isManual && attendance)
