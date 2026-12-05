package com.missngoc.mobile.feature.review

import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.remote.AnswerDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.SubmissionDetailDto
import com.missngoc.mobile.data.remote.SubmissionRowDto

// Rules of the web's review pages (ReviewBell.tsx, ReviewQueuePage.tsx, SubmissionReviewPage.tsx), as pure functions.

/** Mark statuses (packages/core domain.ts). `blank` is a skipped question, not one to review. */
object MarkStatus {
    const val CLEAR = "clear"
    const val BLANK = "blank"
    const val MULTIPLE = "multiple"
    const val UNCLEAR = "unclear"
}

const val TEXT_KIND = "text"

/** MAX_TEXT_ANSWER of packages/core. */
const val MAX_TEXT_ANSWER = 100

// ───── Cần duyệt (the web's bell) ─────

/** Open exams with papers to review, in the server's order (newest exam date first). */
fun examsToReview(exams: List<ExamDto>): List<ExamDto> = exams.filter { it.needsReview > 0 }

val ExamDto.needsReview: Int get() = counts[SubmissionStatus.NEEDS_REVIEW] ?: 0

/** Badge of the Cần duyệt tab: total papers; the web's `overflowCount={9}`. */
fun reviewTotal(exams: List<ExamDto>): Int = examsToReview(exams).sumOf { it.needsReview }

// ───── Bài cần duyệt ─────

/** Papers waiting for review, in the server's order (by name), as ReviewQueuePage. */
fun reviewQueue(rows: List<SubmissionRowDto>): List<SubmissionRowDto> =
    rows.filter { it.status == SubmissionStatus.NEEDS_REVIEW && it.submissionId != null }

enum class QueueTag { Uncertain, NameMismatch, NoVersionCode }

/** Warning tags of a queue card, in the web's order: "N câu không chắc", "Tên trên bài khác", "Thiếu mã đề?". */
fun queueTags(row: SubmissionRowDto): List<QueueTag> = buildList {
    if (row.uncertainCount > 0) add(QueueTag.Uncertain)
    if (row.nameMismatch) add(QueueTag.NameMismatch)
    if (row.versionCode == null) add(QueueTag.NoVersionCode)
}

/** The paper after "Duyệt xong" or "Bỏ qua": the first one still waiting, other than [current]; null when none. */
fun nextToReview(rows: List<SubmissionRowDto>, current: String): String? =
    reviewQueue(rows).firstOrNull { it.submissionId != current }?.submissionId

// ───── Duyệt bài ─────

fun SubmissionDetailDto.uncertainCount(): Int = answers.count { it.needsReview }

/**
 * Cells shown. "Chỉ câu cần duyệt" keeps the questions to review and those already reviewed (so a corrected cell
 * stays in view); it does nothing when the paper has none to review.
 */
fun shownAnswers(answers: List<AnswerDto>, onlyUncertain: Boolean): List<AnswerDto> {
    val any = answers.any { it.needsReview }
    return if (onlyUncertain && any) answers.filter { it.needsReview || it.reviewed } else answers
}

/** The switch exists only when there is something to review. */
fun hasOnlyUncertainSwitch(detail: SubmissionDetailDto): Boolean = detail.uncertainCount() > 0

enum class Mark { Right, Wrong, None }

/** Everything an answer cell shows (the web's `.answer-cell`). */
data class CellLook(
    val q: Int,
    val text: Boolean,
    /** The answer, or "–" when none. */
    val answer: String,
    val mark: Mark,
    /** "Đúng: X" line, only when wrong and an answer key is known. */
    val correct: String?,
    /** More accepted spellings of a text answer than shown ("…"). */
    val moreAccepted: Boolean,
    val uncertain: Boolean,
    /** Status label line ("Không chắc", "Nhiều đáp án", "Bỏ trống"); null for a clear answer with nothing to review. */
    val status: String?,
    val reviewed: Boolean,
)

fun cellLook(a: AnswerDto): CellLook {
    val text = a.kind == TEXT_KIND
    val correct = a.correct?.takeIf { a.isCorrect == false && it.isNotEmpty() }
    return CellLook(
        q = a.q,
        text = text,
        answer = a.finalChoice ?: "–",
        mark = when (a.isCorrect) {
            true -> Mark.Right
            false -> Mark.Wrong
            null -> Mark.None
        },
        correct = correct?.let { if (text) it.first() else it.joinToString("/") },
        moreAccepted = text && (correct?.size ?: 0) > 1,
        uncertain = a.needsReview,
        status = if (a.needsReview || a.status != MarkStatus.CLEAR) a.status else null,
        reviewed = (a.needsReview || a.status != MarkStatus.CLEAR) && a.reviewed,
    )
}

/** Title of the correction sheet: "Câu 7: AI đọc B (Không chắc) · Đáp án: C". [label] gives a status's words. */
fun sheetTitle(a: AnswerDto, label: (String) -> String): String {
    val read = when {
        a.detectedChoice == null -> "không có"
        a.kind == TEXT_KIND -> "\"${a.detectedChoice}\""
        else -> a.detectedChoice
    }
    val key = a.correct?.takeIf { it.isNotEmpty() }?.joinToString(if (a.kind == TEXT_KIND) " / " else "/")
    return "Câu ${a.q}: AI đọc $read (${label(a.status)})" + (key?.let { " · Đáp án: $it" } ?: "")
}

/** A text answer as the server keeps it: spaces collapsed, trimmed; empty means blank. */
fun normalizeTextAnswer(text: String): String? = text.replace(Regex("\\s+"), " ").trim().ifEmpty { null }

/** "Duyệt xong" is off for a graded paper whose name already matched, as on the web. */
fun canConfirm(detail: SubmissionDetailDto): Boolean = !(detail.status == SubmissionStatus.GRADED && !detail.nameMismatch)

/** The Mã đề picker appears only for exams with several version codes. */
fun hasVersionPicker(detail: SubmissionDetailDto): Boolean = (detail.exam?.versionCodes?.size ?: 0) > 1

/** "AI không đọc được mã đề": several codes and none chosen. */
fun missingVersionCode(detail: SubmissionDetailDto): Boolean = hasVersionPicker(detail) && detail.versionCode == null
