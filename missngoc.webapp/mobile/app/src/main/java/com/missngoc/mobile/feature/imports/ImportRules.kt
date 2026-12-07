package com.missngoc.mobile.feature.imports

import com.missngoc.mobile.data.remote.ImportPreviewDto
import com.missngoc.mobile.data.remote.ImportRowDto

// What the web's ImportModal.tsx decides while showing a preview, as pure functions.

/** The two imports: students of a class (CLS.AD) and answer keys of an exam (EXAM.AD). */
object ImportType {
    const val STUDENTS = "students"
    const val ANSWER_KEYS = "answer-keys"
}

/** Rows with errors first, then by row number (the web's `invalidFirst`). */
fun invalidFirst(rows: List<ImportRowDto>): List<ImportRowDto> =
    rows.sortedWith(compareByDescending<ImportRowDto> { it.errors.isNotEmpty() }.thenBy { it.rowNumber })

enum class ChipKind { Total, Valid, Invalid, Create, Update }

/** A summary chip: "Tổng N dòng", "Hợp lệ N", "Lỗi N", "Tạo mới N", "Cập nhật N". */
data class SummaryChip(val kind: ChipKind, val count: Int)

/** Tổng and Hợp lệ always; Lỗi and Cập nhật when there are any; Tạo mới only for students. */
fun summaryChips(preview: ImportPreviewDto, type: String): List<SummaryChip> {
    val s = preview.summary
    return buildList {
        add(SummaryChip(ChipKind.Total, s.total))
        add(SummaryChip(ChipKind.Valid, s.valid))
        if (s.invalid > 0) add(SummaryChip(ChipKind.Invalid, s.invalid))
        if (s.create > 0 && type == ImportType.STUDENTS) add(SummaryChip(ChipKind.Create, s.create))
        if (s.update > 0) add(SummaryChip(ChipKind.Update, s.update))
    }
}

/** A row's errors as the web joins them: "Cột: lỗi; Cột: lỗi". */
fun rowErrorText(row: ImportRowDto): String = row.errors.joinToString("; ") { "${it.column}: ${it.message}" }

/** The "Cập nhật" tag shows on a row without errors that updates an existing record. */
fun showsUpdateTag(row: ImportRowDto): Boolean = row.errors.isEmpty() && row.action == "update"

/** "Tiếng Anh · English" from the column's two examples, skipping empty ones. */
fun examplesText(examples: List<String?>): String = examples.filter { !it.isNullOrEmpty() }.joinToString(" · ")

/** Rows shown at a time, as the web's table pages of 50. */
const val ROWS_STEP = 50
