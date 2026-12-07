package com.missngoc.mobile.feature.gradebook

import com.missngoc.mobile.data.remote.CellStyleDto
import com.missngoc.mobile.data.remote.GbCellDto
import com.missngoc.mobile.data.repository.CodeItem
import com.missngoc.mobile.testing.gbColumn
import com.missngoc.mobile.testing.gbRow
import com.missngoc.mobile.testing.webGradebook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules of Sổ điểm, with the cases of the web's GradebookPage.test.tsx and the comments of GradebookPage.tsx. */
class GradebookRulesTest {
    private val g = webGradebook()
    private fun col(key: String) = g.columns.first { it.key == key }
    private fun row(key: String) = g.rows.first { it.key == key }

    // ───── Period ─────

    @Test
    fun monthBecomesFirstAndLastDay() {
        assertEquals("2026-11-01" to "2026-11-30", monthRange("2026-11"))
        assertEquals("2026-12-01" to "2026-12-31", monthRange("2026-12"))
        assertEquals("2027-02-01" to "2027-02-28", monthRange("2027-02"))
        assertEquals("2028-02-01" to "2028-02-29", monthRange("2028-02")) // leap year
    }

    @Test
    fun monthsMoveAcrossYears() {
        assertEquals("2026-11", monthOf("2026-11-24"))
        assertEquals("11/2026", formatMonth("2026-11"))
        assertEquals("2025-12", addMonths("2026-01", -1))
        assertEquals("2027-01", addMonths("2026-12", 1))
    }

    @Test
    fun addedExamStartsOnFirstDayOfAnotherMonth() {
        val today = "2026-11-24"
        assertEquals("2026-10-01", defaultExamDate(monthMode = true, month = "2026-10", today = today))
        assertNull(defaultExamDate(monthMode = true, month = "2026-11", today = today)) // this month: today
        assertNull(defaultExamDate(monthMode = false, month = "2026-10", today = today)) // Cả khoá: today
    }

    // ───── Cells ─────

    @Test
    fun editableCellsNeedPermissionAndStudentInClass() {
        assertTrue(isEditable(col("att:b1"), row("an"), canEdit = true))
        assertTrue(isEditable(col("hw:b1"), row("binh"), canEdit = true))
        assertTrue(isEditable(col("score:m"), row("binh"), canEdit = true)) // manual score
        assertFalse(isEditable(col("score:a"), row("an"), canEdit = true)) // AI score: Duyệt bài instead
        assertFalse(isEditable(col("average"), row("an"), canEdit = true))
        assertFalse(isEditable(col("att:b1"), row("chau"), canEdit = true)) // left the class
        assertFalse(isEditable(col("att:b1"), row("an"), canEdit = false)) // RPT.USER only
    }

    @Test
    fun aiScoreWithResultOpensReview() {
        assertTrue(opensReview(col("score:a"), row("an").cells["score:a"]))
        assertFalse(opensReview(col("score:a"), row("binh").cells["score:a"])) // no paper yet
        assertFalse(opensReview(col("score:a"), GbCellDto("V", submissionId = "s"))) // absent: no score
        assertFalse(opensReview(col("score:m"), GbCellDto(7.0, submissionId = "s"))) // manual
    }

    @Test
    fun columnNamesAsTheWebReadsThem() {
        assertEquals("01/09 · T3", columnName(col("att:b1")))
        assertEquals("TB", columnName(col("average")))
        assertEquals("Bài tập · 01/09", columnName(col("hw:b1"))) // the server's title "BT" is not used
        assertEquals("Miệng", columnName(col("score:m")))
    }

    @Test
    fun cellsReadLikeTheWebLabels() {
        // The web test's names: "An · 01/09: X", "Bình · Miệng: chưa có", "An · Unit 1: 8"
        val att = gbColumn("att:b1", "attendance", "01/09")
        assertEquals("An · 01/09: X", cellDescription("An", att, GbCellDto("X")))
        assertEquals("Bình · Miệng: chưa có", cellDescription("Bình", col("score:m"), null))
        assertEquals("An · Unit 1: 8", cellDescription("An", col("score:a"), row("an").cells["score:a"]))
        assertEquals("An · Unit 1: 7.5, chờ duyệt", cellDescription("An", col("score:a"), GbCellDto(7.5, pending = true)))
    }

    @Test
    fun valuesPrintAsOnTheWeb() {
        assertEquals("8", cellText(8.0))
        assertEquals("7.25", cellText(7.25))
        assertEquals("X", cellText("X"))
        assertEquals("", cellText(null))
        assertEquals("7.5*", cellShown(col("score:a"), GbCellDto(7.5, pending = true)))
        assertEquals("X", cellShown(col("att:b1"), GbCellDto("X", pending = true)))
        assertEquals("An", studentName(row("an")))
    }

    // ───── "Học sinh chưa điểm danh" and the on-screen change ─────

    @Test
    fun fillTakesEmptyCellsOfStudentsInClass() {
        assertEquals("X", presentCode(g))
        // An has X, Châu left: only Bình
        assertEquals(listOf("binh"), unrecorded(g, col("att:b1")))
        assertEquals(listOf("an", "binh"), unrecorded(g, col("hw:b1")))
        assertNull(presentCode(g.copy(attendanceCodes = g.attendanceCodes.map { it.copy(present = false) })))
    }

    @Test
    fun patchShowsTheCodeWithItsColorsAtOnce() {
        val patched = patchCodes(g, col("att:b1"), listOf(CodeItem("binh", "P"), CodeItem("an", null)))
        val binh = patched.rows.first { it.key == "binh" }.cells["att:b1"]!!
        assertEquals("P", binh.value)
        assertEquals(CellStyleDto("#FFF1B8", "#874D00"), binh.style)
        val an = patched.rows.first { it.key == "an" }.cells["att:b1"]!!
        assertNull(an.value)
        assertNull(an.style)
        // Other cells and rows are untouched
        assertEquals(g.rows.first { it.key == "an" }.cells["score:a"], patched.rows.first { it.key == "an" }.cells["score:a"])
        assertEquals(g.rows.first { it.key == "chau" }, patched.rows.first { it.key == "chau" })
        // A homework code takes the homework colors; a code without colors has no style
        val hw = patchCodes(g, col("hw:b1"), listOf(CodeItem("an", "N"), CodeItem("binh", "D")))
        assertEquals(CellStyleDto("#FFCCC7", null), hw.rows.first { it.key == "an" }.cells["hw:b1"]!!.style)
        assertNull(hw.rows.first { it.key == "binh" }.cells["hw:b1"]!!.style)
    }

    // ───── Score sheet ─────

    @Test
    fun scoreIsKeptInRangeWithTwoDecimals() {
        assertEquals(7.0, parseScore("7", 10.0)!!, 0.0)
        assertEquals(7.5, parseScore("7,5", 10.0)!!, 0.0)
        assertEquals(7.33, parseScore("7.333", 10.0)!!, 0.0)
        assertEquals(10.0, parseScore("12", 10.0)!!, 0.0) // antd brings it into range
        assertEquals(0.0, parseScore("0", 10.0)!!, 0.0)
        assertEquals(20.0, parseScore("25", 20.0)!!, 0.0)
        assertNull(parseScore("", 10.0)) // empty "Lưu" clears, as the web
        assertNull(parseScore(".", 10.0))
    }

    @Test
    fun stepsOfAQuarterStayInRange() {
        assertEquals("7.25", stepScore("7", SCORE_STEP, 10.0))
        assertEquals("6.75", stepScore("7", -SCORE_STEP, 10.0))
        assertEquals("0.25", stepScore("", SCORE_STEP, 10.0))
        assertEquals("0", stepScore("", -SCORE_STEP, 10.0))
        assertEquals("10", stepScore("9.9", SCORE_STEP, 10.0))
    }

    @Test
    fun scoreFieldTakesOnlyANumber() {
        assertEquals("7.5", scoreInput("7.5"))
        assertEquals("7,5", scoreInput("7,5a"))
        assertEquals("7.55", scoreInput("7.5.5"))
        assertEquals("8", scoreTextOf(GbCellDto(8.0)))
        assertEquals("", scoreTextOf(GbCellDto("V")))
        assertEquals("", scoreTextOf(null))
    }

    @Test
    fun arrowsSkipStudentsWhoLeft() {
        val withChauFirst = g.copy(rows = listOf(g.rows[2]) + g.rows.take(2) + g.rows[2].copy(key = "chau2", studentId = "chau2"))
        val att = col("att:b1")
        assertEquals("binh", neighborRow(withChauFirst, att, "an", 1, canEdit = true))
        assertNull(neighborRow(withChauFirst, att, "binh", 1, canEdit = true)) // only a student who left after Bình
        assertNull(neighborRow(withChauFirst, att, "an", -1, canEdit = true)) // only a student who left before An
        assertEquals("an", neighborRow(withChauFirst, att, "binh", -1, canEdit = true))
        assertNull(neighborRow(g, att, "an", 1, canEdit = false))
    }

    @Test
    fun dayAndMonthOfANewSession() {
        assertEquals("24/11", dayMonth("2026-11-24"))
    }

    @Test
    fun studentWithoutNameCellReadsEmpty() {
        assertEquals("", studentName(gbRow("x", "").copy(cells = emptyMap())))
    }
}
