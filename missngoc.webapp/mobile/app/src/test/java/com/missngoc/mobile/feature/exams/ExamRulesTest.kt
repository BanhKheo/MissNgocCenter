package com.missngoc.mobile.feature.exams

import com.missngoc.mobile.core.util.SubmissionStatus.ABSENT
import com.missngoc.mobile.core.util.SubmissionStatus.FAILED
import com.missngoc.mobile.core.util.SubmissionStatus.GRADED
import com.missngoc.mobile.core.util.SubmissionStatus.NEEDS_REVIEW
import com.missngoc.mobile.core.util.SubmissionStatus.NO_IMAGE
import com.missngoc.mobile.core.util.SubmissionStatus.PROCESSING
import com.missngoc.mobile.core.util.SubmissionStatus.QUEUED
import com.missngoc.mobile.core.util.SubmissionStatus.UPLOADED
import com.missngoc.mobile.data.remote.AnswerKeySummary
import com.missngoc.mobile.testing.exam
import com.missngoc.mobile.testing.row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bài làm rules, as GeneratePanel.tsx, SubmissionStats.tsx, SubmissionsTab.tsx and keyStatus.tsx. */
class ExamRulesTest {
    private val counts = mapOf(
        "total" to 10, NO_IMAGE to 2, UPLOADED to 1, QUEUED to 1, PROCESSING to 1,
        NEEDS_REVIEW to 2, GRADED to 1, FAILED to 1, ABSENT to 1,
    )

    @Test
    fun gradingCountsMatchTheApi() {
        val e = exam(counts)
        assertEquals(2, newCount(e)) // UPLOADED + FAILED
        assertEquals(3, gradedCount(e)) // GRADED + NEEDS_REVIEW
        assertEquals(5, regradeCount(e))
    }

    @Test
    fun tilesInTheWebsOrder() {
        val rows = listOf(row("a", score = 8.5), row("b", score = 6.0), row("c"))
        val tiles = statTiles(exam(counts), rows)
        assertEquals(
            listOf(TileKind.WithImage, TileKind.Waiting, TileKind.Running, TileKind.NeedsReview, TileKind.Graded, TileKind.Failed, TileKind.Absent, TileKind.Average, TileKind.Range),
            tiles.map { it.kind },
        )
        assertEquals("7/10", tiles[0].value)
        assertEquals("2", tiles[1].value)
        assertEquals(TileTone.Warn, tiles[3].tone)
        assertEquals("7.25", tiles[7].value)
        assertEquals("8.5 / 6", tiles[8].value)
    }

    @Test
    fun failedTileOnlyWhenAnyAndDashWithoutScores() {
        val tiles = statTiles(exam(counts - FAILED), emptyList())
        assertFalse(tiles.any { it.kind == TileKind.Failed })
        assertEquals("—", tiles.first { it.kind == TileKind.Average }.value)
    }

    @Test
    fun manualExamHasThreeTiles() {
        val tiles = statTiles(exam(counts, mode = "MANUAL"), emptyList())
        assertEquals(listOf(TileKind.NoScore, TileKind.Graded, TileKind.Absent), tiles.map { it.kind })
    }

    @Test
    fun searchFilterAndSort() {
        val rows = listOf(
            row("1", name = "Trần Bình", status = GRADED, score = 6.0),
            row("2", name = "Nguyễn Ân", status = GRADED, score = 9.0),
            row("3", name = "Lê Đức", status = NO_IMAGE),
        )
        // Vietnamese order: Ân (Nguyễn Ân) by full name: "Lê", "Nguyễn", "Trần"
        assertEquals(listOf("3", "2", "1"), shownRows(rows, "", ALL_STATUSES, PaperSort.Name).map { it.studentId })
        assertEquals(listOf("2", "1", "3"), shownRows(rows, "", ALL_STATUSES, PaperSort.ScoreDesc).map { it.studentId })
        assertEquals(listOf("1", "2", "3"), shownRows(rows, "", ALL_STATUSES, PaperSort.ScoreAsc).map { it.studentId })
        assertEquals(listOf("3"), shownRows(rows, "duc", ALL_STATUSES, PaperSort.Name).map { it.studentId })
        assertEquals(listOf("3"), shownRows(rows, "", NO_IMAGE, PaperSort.Name).map { it.studentId })
    }

    @Test
    fun statusOptionsOnlyThosePresent() {
        val rows = listOf(row("1", status = GRADED), row("2", status = GRADED), row("3", status = NO_IMAGE))
        assertEquals(listOf(ALL_STATUSES to 3, NO_IMAGE to 1, GRADED to 2), statusOptions(rows))
    }

    @Test
    fun resultOpensOnlyWhenGraded() {
        assertTrue(hasResult(row("1", status = NEEDS_REVIEW, score = 5.0)))
        assertFalse(hasResult(row("2", status = UPLOADED, images = 1)))
    }

    @Test
    fun keyStateAsTheWeb() {
        assertEquals(KeyState.Manual, keyState(exam(mode = "MANUAL")))
        assertEquals(KeyState.Missing, keyState(exam(keys = emptyList())))
        assertEquals(KeyState.Incomplete, keyState(exam(keys = listOf(AnswerKeySummary("A", 40, false)))))
        assertEquals(KeyState.Versions, keyState(exam(keys = listOf(AnswerKeySummary("A", 40, true), AnswerKeySummary("B", 40, true)))))
        assertEquals(KeyState.Ready, keyState(exam()))
    }

    @Test
    fun listGradedLeavesAbsentOut() {
        assertEquals(1 to 9, listGraded(exam(counts)))
    }
}
