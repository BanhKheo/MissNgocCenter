package com.missngoc.mobile.feature.classes

import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.core.util.epochDay
import com.missngoc.mobile.core.util.matches
import com.missngoc.mobile.core.util.ymd
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.GenerateResult
import com.missngoc.mobile.data.remote.SessionDto
import com.missngoc.mobile.data.remote.StudentDto
import kotlin.math.abs

// Rules of Lớp, ported from the web: ClassDetailPage.tsx, ClassScheduleTab.tsx, ClassStudentsTab.tsx,
// StudentFormModal.tsx, ClassFormModal.tsx. Dates are "yyyy-MM-dd" calendar dates; "today" is passed in.

/** Day names of the weekly schedule card (ClassScheduleTab.tsx `DAY_NAMES`), 1 = thứ 2 … 7 = chủ nhật. */
val DAY_NAMES = listOf("Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật")

/** The schedule being edited differs from the saved one (ClassScheduleTab.tsx `dirty`). Days in any order. */
fun scheduleDirty(days: List<Int>, start: String?, end: String?, cls: ClassDto): Boolean =
    days.sorted() != cls.scheduleDays.sorted() || start != cls.scheduleStart || end != cls.scheduleEnd

enum class SessionOrder { Recent, Number }

/**
 * "Gần nhất trước": by distance from today, so the last and the next sessions come first, ties by date (earlier
 * first). "Theo số buổi": by number.
 */
fun sessionsInOrder(sessions: List<SessionDto>, order: SessionOrder, today: String): List<SessionDto> = when (order) {
    SessionOrder.Recent -> {
        val now = epochDay(today)
        sessions.sortedWith(compareBy<SessionDto> { abs(epochDay(it.date) - now) }.thenBy { ymd(it.date) })
    }
    SessionOrder.Number -> sessions.sortedBy { it.number }
}

/** The first session from today on: tagged "Hôm nay" when it is today, else "Buổi tới". */
fun nextSessionId(sessions: List<SessionDto>, today: String): String? =
    sessions.filter { ymd(it.date) >= today }.minByOrNull { ymd(it.date) }?.id

/** "Dự kiến" after today, "Đã học" up to today. */
fun isPlanned(session: SessionDto, today: String): Boolean = ymd(session.date) > today

/** "Số buổi đã học": sessions up to today. */
fun heldCount(sessions: List<SessionDto>, today: String): Int = sessions.count { ymd(it.date) <= today }

/** "Buổi đã điểm danh": sessions with any attendance saved. */
fun recordedCount(sessions: List<SessionDto>): Int = sessions.count { it.attendanceCount > 0 }

/** "Đã tạo 3 buổi, xoá 1 buổi ngoài lịch", "Đã tạo 3 buổi" or "Không có buổi nào cần tạo thêm". */
fun generateMessage(result: GenerateResult): UiText = when {
    result.created == 0 && result.removed == 0 -> UiText.Res(R.string.sessions_none_to_create)
    result.removed > 0 -> UiText.Res(R.string.sessions_created_removed, listOf(result.created, result.removed))
    else -> UiText.Res(R.string.sessions_created, listOf(result.created))
}

/** Students still in class, plus those who left when [showLeft]; then the search, which ignores accents. */
fun visibleStudents(students: List<StudentDto>, showLeft: Boolean, keyword: String): List<StudentDto> =
    students.filter { (showLeft || it.leftAt == null) && matches(keyword, it.fullName, it.studentCode) }

/** "Đã nghỉ (N)". */
fun leftCount(students: List<StudentDto>): Int = students.count { it.leftAt != null }

/** "SĐT phụ huynh": empty, or 10 digits starting with 0 (StudentFormModal.tsx pattern `^0\d{9}$`). */
fun validParentPhone(phone: String): Boolean = phone.isEmpty() || PHONE.matches(phone)

private val PHONE = Regex("^0\\d{9}$")

/** "Mã lớp" is typed in capitals (ClassFormModal.tsx `normalize`), at most 30 characters. */
fun classCodeInput(text: String): String = text.uppercase().take(30)

/** "Mã HS", at most 30 characters; left empty, the server makes one. */
fun studentCodeInput(text: String): String = text.take(30)
