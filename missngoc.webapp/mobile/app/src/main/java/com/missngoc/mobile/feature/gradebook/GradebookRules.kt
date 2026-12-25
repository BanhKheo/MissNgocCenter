package com.missngoc.mobile.feature.gradebook

import com.missngoc.mobile.core.util.dateOfEpochDay
import com.missngoc.mobile.core.util.epochDay
import com.missngoc.mobile.data.remote.CellStyleDto
import com.missngoc.mobile.data.remote.GbCellDto
import com.missngoc.mobile.data.remote.GbColumnDto
import com.missngoc.mobile.data.remote.GbRowDto
import com.missngoc.mobile.data.remote.GradebookDto
import com.missngoc.mobile.data.repository.CodeItem
import java.math.BigDecimal
import java.util.Locale
import kotlin.math.roundToLong

// Rules of Sổ điểm, ported from the web's GradebookPage.tsx, gradebookColumns.tsx and CellEditor.tsx. The server
// decides every value, color, average and rank; these only choose what a tap does and how a cell reads.

object GbKind {
    const val FULL_NAME = "fullName"
    const val ATTENDANCE = "attendance"
    const val HOMEWORK = "homework"
    const val SCORE = "score"
}

const val MANUAL = "MANUAL"
const val AI = "AI"

// ───── Period ─────

/** "2026-11-24" → "2026-11": the month Theo tháng starts on (web: `dayjs()`). */
fun monthOf(date: String): String = date.take(7)

/** The month's first and last day, the web's `startOf('month')` and `endOf('month')`: "2026-02" → 01 to 28. */
fun monthRange(month: String): Pair<String, String> {
    val first = "$month-01"
    val (y, m) = month.split("-").map { it.toInt() }
    val next = if (m == 12) String.format(Locale.US, "%04d-01-01", y + 1) else String.format(Locale.US, "%04d-%02d-01", y, m + 1)
    return first to dateOfEpochDay(epochDay(next) - 1)
}

/** "2026-11" → "11/2026", the web's `MM/YYYY`. */
fun formatMonth(month: String): String = month.split("-").let { (y, m) -> "$m/$y" }

/** The month before or after: "2026-01", -1 → "2025-12". */
fun addMonths(month: String, delta: Int): String {
    val (y, m) = month.split("-").map { it.toInt() }
    val index = y * 12 + (m - 1) + delta
    return String.format(Locale.US, "%04d-%02d", Math.floorDiv(index, 12), Math.floorMod(index, 12) + 1)
}

/**
 * "Thêm cột điểm": a month other than this one starts the exam on that month's first day; otherwise the form's own
 * default (today). Web: `defaultDate` of ExamFormModal in GradebookPage.tsx.
 */
fun defaultExamDate(monthMode: Boolean, month: String, today: String): String? =
    if (monthMode && month != monthOf(today)) "$month-01" else null

// ───── Cells ─────

val GbColumnDto.isCodes: Boolean get() = kind == GbKind.ATTENDANCE || kind == GbKind.HOMEWORK

/** Attendance, homework and manual scores, with EDIT_SESSIONS, for students still in the class. */
fun isEditable(col: GbColumnDto, row: GbRowDto, canEdit: Boolean): Boolean =
    canEdit && row.inClass && (col.isCodes || (col.kind == GbKind.SCORE && col.gradingMode == MANUAL))

/** An AI score with a result opens Duyệt bài instead of a sheet. */
fun opensReview(col: GbColumnDto, cell: GbCellDto?): Boolean =
    col.kind == GbKind.SCORE && col.gradingMode == AI && cell?.submissionId != null && cell.value is Number

/** "Bài tập · 24/11", "Miệng", "01/09 · T3": the sheet's title and what TalkBack reads. */
fun columnName(col: GbColumnDto): String =
    (if (col.kind == GbKind.HOMEWORK) "Bài tập" else col.title) + (col.subtitle?.takeIf { it.isNotEmpty() }?.let { " · $it" } ?: "")

/** A value as the web prints it: 8.0 → "8", 7.25 → "7.25", null → "". */
fun cellText(value: Any?): String = when (value) {
    null -> ""
    is Double -> if (value.isNaN() || value.isInfinite()) "" else BigDecimal(value.toString()).stripTrailingZeros().toPlainString()
    is Float -> cellText(value.toDouble())
    is Number -> value.toString()
    else -> value.toString()
}

/** What the cell shows: a score still to review gets "*". */
fun cellShown(col: GbColumnDto, cell: GbCellDto?): String {
    val text = cellText(cell?.value)
    return if (col.kind == GbKind.SCORE && cell?.pending == true && text.isNotEmpty()) "$text*" else text
}

/** "An · 01/09: X", "Bình · Miệng: chưa có", "An · Unit 1: 8, chờ duyệt" (web: the cell's aria-label). */
fun cellDescription(student: String, col: GbColumnDto, cell: GbCellDto?): String {
    val text = cellText(cell?.value).ifEmpty { "chưa có" }
    return "$student · ${columnName(col)}: $text${if (cell?.pending == true) ", chờ duyệt" else ""}"
}

fun studentName(row: GbRowDto): String = cellText(row.cells[GbKind.FULL_NAME]?.value)

// ───── "Học sinh chưa điểm danh: {code}" ─────

/** The first code that counts as present; the menu item is disabled without one. */
fun presentCode(gb: GradebookDto): String? = gb.attendanceCodes.firstOrNull { it.present }?.code

/** Students still in the class with no code in this session: the ones the menu item fills. */
fun unrecorded(gb: GradebookDto, col: GbColumnDto): List<String> =
    gb.rows.filter { it.inClass && cellText(it.cells[col.key]?.value).isEmpty() }.map { it.studentId }

/**
 * The cells changed on screen at once, before the gradebook reloads to count again (web: `patchCell`): the new code
 * with that code's colors, or an empty cell.
 */
fun patchCodes(gb: GradebookDto, col: GbColumnDto, items: List<CodeItem>): GradebookDto {
    val byStudent = items.associate { it.studentId to it.value }
    val styles = if (col.kind == GbKind.ATTENDANCE) {
        gb.attendanceCodes.associate { it.code to (it.fill to it.font) }
    } else {
        gb.homeworkCodes.associate { it.code to (it.fill to it.font) }
    }
    return gb.copy(
        rows = gb.rows.map { row ->
            if (row.studentId !in byStudent) return@map row
            val value = byStudent[row.studentId]
            val (fill, font) = styles[value] ?: (null to null)
            val style = if (fill != null || font != null) CellStyleDto(fill, font) else null
            row.copy(cells = row.cells + (col.key to GbCellDto(value, style)))
        },
    )
}

// ───── Score sheet ─────

/** The step of the − and + buttons, as the web's `step={0.25}`. */
const val SCORE_STEP = 0.25

/**
 * The score "Lưu" sends: empty is null (clears, as the web's empty InputNumber), a number is brought into 0–max like
 * antd's InputNumber and rounded to 2 decimals, the most the server accepts. "7,5" reads as 7.5.
 */
fun parseScore(text: String, max: Double): Double? {
    val number = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    return round2(number.coerceIn(0.0, max))
}

fun round2(value: Double): Double = (value * 100).roundToLong() / 100.0

/** − / +: one step from the current value (empty counts as 0), kept in 0–max. */
fun stepScore(text: String, delta: Double, max: Double): String {
    val current = text.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    return cellText(round2((current + delta).coerceIn(0.0, max)))
}

/** Only what a score can contain: digits and one separator. */
fun scoreInput(text: String): String {
    val kept = text.filter { it.isDigit() || it == '.' || it == ',' }
    val sep = kept.indexOfFirst { it == '.' || it == ',' }
    return if (sep < 0) kept.take(6) else (kept.substring(0, sep + 1) + kept.substring(sep + 1).filter(Char::isDigit)).take(8)
}

/** The sheet's text for a cell: its number, or empty. */
fun scoreTextOf(cell: GbCellDto?): String = (cell?.value as? Number)?.let { cellText(it) }.orEmpty()

/**
 * The previous or next student whose cell in [col] can be edited, for the sheet's arrows (the touch version of the
 * web's arrow keys); null at either end.
 */
fun neighborRow(gb: GradebookDto, col: GbColumnDto, rowKey: String, step: Int, canEdit: Boolean): String? {
    var i = gb.rows.indexOfFirst { it.key == rowKey }
    if (i < 0) return null
    while (true) {
        i += step
        val row = gb.rows.getOrNull(i) ?: return null
        if (isEditable(col, row, canEdit)) return row.key
    }
}
