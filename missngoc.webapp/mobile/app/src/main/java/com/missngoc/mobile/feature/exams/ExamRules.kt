package com.missngoc.mobile.feature.exams

import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.matches
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.util.formatScore
import java.text.Collator
import java.util.Locale

// Rules of Bài kiểm tra → Bài làm, ported from the web: SubmissionStats.tsx, GeneratePanel.tsx, SubmissionsTab.tsx.

fun ExamDto.count(status: String): Int = counts[status] ?: 0

val ExamDto.total: Int get() = counts["total"] ?: 0

val ExamDto.isManual: Boolean get() = gradingMode == "MANUAL"

val ExamDto.isOpen: Boolean get() = status == "OPEN"

/** "Chấm N bài mới": photos not graded yet, or that failed last time. Same choice as the API makes. */
fun newCount(exam: ExamDto): Int = exam.count(SubmissionStatus.UPLOADED) + exam.count(SubmissionStatus.FAILED)

/** Papers with a result: "Chấm lại tất cả" shows only when there are any. */
fun gradedCount(exam: ExamDto): Int = exam.count(SubmissionStatus.GRADED) + exam.count(SubmissionStatus.NEEDS_REVIEW)

/** "Chấm lại N bài?": every paper with a photo the AI reads again. */
fun regradeCount(exam: ExamDto): Int = newCount(exam) + gradedCount(exam)

enum class TileKind { WithImage, Waiting, Running, NeedsReview, Graded, Failed, Absent, Average, Range, NoScore }

enum class TileTone { Plain, Good, Warn }

data class StatTileData(val kind: TileKind, val value: String, val tone: TileTone = TileTone.Plain)

/** The tiles above the papers, in the web's order. Average with two decimals; "—" without scores. */
fun statTiles(exam: ExamDto, rows: List<SubmissionRowDto>): List<StatTileData> {
    if (exam.isManual) {
        return listOf(
            StatTileData(TileKind.NoScore, exam.count(SubmissionStatus.NO_IMAGE).toString()),
            StatTileData(TileKind.Graded, exam.count(SubmissionStatus.GRADED).toString(), TileTone.Good),
            StatTileData(TileKind.Absent, exam.count(SubmissionStatus.ABSENT).toString()),
        )
    }
    val scores = rows.mapNotNull { it.score }
    val average = if (scores.isEmpty()) "—" else String.format(Locale.US, "%.2f", scores.average())
    val range = if (scores.isEmpty()) "—" else "${formatScore(scores.max())} / ${formatScore(scores.min())}"
    val withImage = exam.total - exam.count(SubmissionStatus.NO_IMAGE) - exam.count(SubmissionStatus.ABSENT)
    val review = exam.count(SubmissionStatus.NEEDS_REVIEW)
    val failed = exam.count(SubmissionStatus.FAILED)
    return buildList {
        add(StatTileData(TileKind.WithImage, "$withImage/${exam.total}"))
        add(StatTileData(TileKind.Waiting, (exam.count(SubmissionStatus.UPLOADED) + exam.count(SubmissionStatus.QUEUED)).toString()))
        add(StatTileData(TileKind.Running, exam.count(SubmissionStatus.PROCESSING).toString()))
        add(StatTileData(TileKind.NeedsReview, review.toString(), if (review > 0) TileTone.Warn else TileTone.Plain))
        add(StatTileData(TileKind.Graded, exam.count(SubmissionStatus.GRADED).toString(), TileTone.Good))
        if (failed > 0) add(StatTileData(TileKind.Failed, failed.toString(), TileTone.Warn))
        add(StatTileData(TileKind.Absent, exam.count(SubmissionStatus.ABSENT).toString()))
        add(StatTileData(TileKind.Average, average))
        add(StatTileData(TileKind.Range, range))
    }
}

enum class PaperSort { Name, ScoreDesc, ScoreAsc }

/** "ALL" or a status. */
const val ALL_STATUSES = "ALL"

private val vietnamese: Collator = Collator.getInstance(Locale.forLanguageTag("vi"))

/** Search (no accents needed), status filter and sort, as the web's table. Papers without a score go last. */
fun shownRows(rows: List<SubmissionRowDto>, search: String, status: String, sort: PaperSort): List<SubmissionRowDto> {
    val filtered = rows.filter { (status == ALL_STATUSES || it.status == status) && matches(search, it.fullName, it.studentCode) }
    return when (sort) {
        PaperSort.Name -> filtered.sortedWith { a, b -> vietnamese.compare(a.fullName, b.fullName) }
        PaperSort.ScoreDesc -> filtered.sortedByDescending { it.score ?: -1.0 }
        PaperSort.ScoreAsc -> filtered.sortedBy { it.score ?: Double.MAX_VALUE }
    }
}

/** Status filter options: "Tất cả (N)", then only the statuses present, in the web's order, with counts. */
fun statusOptions(rows: List<SubmissionRowDto>): List<Pair<String, Int>> =
    listOf(ALL_STATUSES to rows.size) +
        SubmissionStatus.ALL.map { s -> s to rows.count { it.status == s } }.filter { it.second > 0 }

/** A paper with a result opens in Duyệt bài. */
fun hasResult(row: SubmissionRowDto): Boolean =
    row.submissionId != null && (row.status == SubmissionStatus.GRADED || row.status == SubmissionStatus.NEEDS_REVIEW)
