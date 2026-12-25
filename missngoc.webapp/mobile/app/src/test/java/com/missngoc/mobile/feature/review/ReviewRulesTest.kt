package com.missngoc.mobile.feature.review

import com.missngoc.mobile.core.designsystem.components.badgeText
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.testing.answer
import com.missngoc.mobile.testing.detail
import com.missngoc.mobile.testing.exam
import com.missngoc.mobile.testing.row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The web has no unit tests for its review pages, so the examples come from the web code itself
 * (ReviewBell.tsx, ReviewQueuePage.tsx, SubmissionReviewPage.tsx) and from UI-SCREENS.md section 18.
 */
class ReviewRulesTest {
    private val label: (String) -> String = {
        when (it) {
            MarkStatus.BLANK -> "Bỏ trống"
            MarkStatus.MULTIPLE -> "Nhiều đáp án"
            MarkStatus.UNCLEAR -> "Không chắc"
            else -> "Rõ"
        }
    }

    // ───── Cần duyệt ─────

    @Test
    fun inboxKeepsExamsWithPapersToReviewAndCountsThem() {
        val exams = listOf(
            exam(counts = mapOf("NEEDS_REVIEW" to 3)).copy(id = "a"),
            exam(counts = mapOf("GRADED" to 20)).copy(id = "b"),
            exam(counts = mapOf("NEEDS_REVIEW" to 8)).copy(id = "c"),
        )
        assertEquals(listOf("a", "c"), examsToReview(exams).map { it.id })
        assertEquals(11, reviewTotal(exams))
    }

    @Test
    fun badgeOverflowsAboveNineAsAntDesign() {
        assertEquals("9", badgeText(9))
        assertEquals("9+", badgeText(10))
        assertEquals("1", badgeText(1))
    }

    // ───── Bài cần duyệt ─────

    @Test
    fun queueKeepsServerOrderAndOnlyPapersToReview() {
        val rows = listOf(
            row("b", "Bình", SubmissionStatus.NEEDS_REVIEW, images = 1),
            row("a", "An", SubmissionStatus.GRADED, images = 1),
            row("c", "Châu", SubmissionStatus.NEEDS_REVIEW, images = 1),
            row("d", "Dũng", SubmissionStatus.NEEDS_REVIEW).copy(submissionId = null), // no paper: left out, as `&& s.submissionId`
        )
        assertEquals(listOf("b", "c"), reviewQueue(rows).map { it.studentId })
    }

    @Test
    fun queueTagsInTheWebsOrder() {
        val all = row("a", status = SubmissionStatus.NEEDS_REVIEW, images = 1).copy(uncertainCount = 3, nameMismatch = true, versionCode = null)
        assertEquals(listOf(QueueTag.Uncertain, QueueTag.NameMismatch, QueueTag.NoVersionCode), queueTags(all))
        val none = all.copy(uncertainCount = 0, nameMismatch = false, versionCode = "A")
        assertEquals(emptyList<QueueTag>(), queueTags(none))
        // "" is the common version code: present, so no "Thiếu mã đề?"
        assertEquals(emptyList<QueueTag>(), queueTags(none.copy(versionCode = "")))
    }

    @Test
    fun nextPaperSkipsTheCurrentOne() {
        val rows = listOf(
            row("a", status = SubmissionStatus.NEEDS_REVIEW, images = 1),
            row("b", status = SubmissionStatus.NEEDS_REVIEW, images = 1),
        )
        assertEquals("sub-b", nextToReview(rows, "sub-a"))
        assertEquals("sub-a", nextToReview(rows, "sub-b"))
        assertNull(nextToReview(rows.take(1), "sub-a"))
    }

    // ───── Duyệt bài ─────

    @Test
    fun onlyUncertainKeepsReviewedCellsAndIsIgnoredWithoutAny() {
        val answers = listOf(
            answer(1),
            answer(2, status = MarkStatus.UNCLEAR, needsReview = true),
            answer(3, status = MarkStatus.MULTIPLE, reviewed = true),
            answer(4, status = MarkStatus.BLANK),
        )
        assertEquals(listOf(2, 3), shownAnswers(answers, onlyUncertain = true).map { it.q })
        assertEquals(listOf(1, 2, 3, 4), shownAnswers(answers, onlyUncertain = false).map { it.q })
        // Nothing left to review: the switch has no effect (`onlyUncertain && uncertainCount > 0`)
        val done = answers.map { it.copy(needsReview = false) }
        assertEquals(4, shownAnswers(done, onlyUncertain = true).size)
    }

    @Test
    fun cellOfAWrongChoiceShowsTheKey() {
        val look = cellLook(answer(7, final = "B", isCorrect = false, correct = listOf("C"), status = MarkStatus.UNCLEAR, needsReview = true))
        assertEquals("B", look.answer)
        assertEquals(Mark.Wrong, look.mark)
        assertEquals("C", look.correct)
        assertTrue(look.uncertain)
        assertEquals(MarkStatus.UNCLEAR, look.status)
        assertFalse(look.reviewed)
    }

    @Test
    fun cellStates() {
        val right = cellLook(answer(1, final = "A", isCorrect = true, correct = listOf("A")))
        assertEquals(Mark.Right, right.mark)
        assertNull(right.correct) // "Đúng: X" only when wrong
        assertNull(right.status) // a clear answer has no status line

        val blank = cellLook(answer(2, final = null, isCorrect = false, correct = listOf("B"), status = MarkStatus.BLANK))
        assertEquals("–", blank.answer)
        assertEquals(MarkStatus.BLANK, blank.status)
        assertFalse(blank.uncertain) // blank is not a question to review

        val reviewed = cellLook(answer(3, final = "D", isCorrect = true, status = MarkStatus.MULTIPLE, reviewed = true))
        assertTrue(reviewed.reviewed) // "Nhiều đáp án · đã duyệt"
        assertFalse(reviewed.uncertain)

        val noKey = cellLook(answer(4, final = "A", isCorrect = null, correct = null))
        assertEquals(Mark.None, noKey.mark)

        // Several accepted versions of a choice: "Đúng: A/B"
        assertEquals("A/B", cellLook(answer(5, final = "C", isCorrect = false, correct = listOf("A", "B"))).correct)
    }

    @Test
    fun textCellShowsFirstAcceptedAnswerAndEllipsis() {
        val look = cellLook(answer(16, kind = TEXT_KIND, final = "higter", isCorrect = false, correct = listOf("higher", "taller")))
        assertTrue(look.text)
        assertEquals("higher", look.correct)
        assertTrue(look.moreAccepted)
        val single = cellLook(answer(17, kind = TEXT_KIND, final = "larger", isCorrect = false, correct = listOf("bigger")))
        assertFalse(single.moreAccepted)
    }

    @Test
    fun sheetTitleAsUiScreens() {
        val a = answer(7, detected = "B", final = "B", isCorrect = false, correct = listOf("C"), status = MarkStatus.UNCLEAR, needsReview = true)
        assertEquals("Câu 7: AI đọc B (Không chắc) · Đáp án: C", sheetTitle(a, label))
        val none = answer(3, detected = null, final = null, status = MarkStatus.BLANK, correct = null)
        assertEquals("Câu 3: AI đọc không có (Bỏ trống)", sheetTitle(none, label))
        val text = answer(16, kind = TEXT_KIND, detected = "HiGHer", final = "HiGHer", status = MarkStatus.UNCLEAR, correct = listOf("higher", "taller"))
        assertEquals("Câu 16: AI đọc \"HiGHer\" (Không chắc) · Đáp án: higher / taller", sheetTitle(text, label))
    }

    @Test
    fun textAnswerIsCollapsedAndEmptyIsBlank() {
        assertEquals("more expensive", normalizeTextAnswer("  more   expensive "))
        assertNull(normalizeTextAnswer("   "))
    }

    @Test
    fun confirmOffOnlyForGradedPaperWithMatchingName() {
        assertFalse(canConfirm(detail(status = SubmissionStatus.GRADED)))
        assertTrue(canConfirm(detail(status = SubmissionStatus.GRADED).copy(nameMismatch = true)))
        assertTrue(canConfirm(detail(status = SubmissionStatus.NEEDS_REVIEW)))
    }

    @Test
    fun versionPickerAndWarningOnlyWithSeveralCodes() {
        val one = detail(codes = listOf("A"))
        assertFalse(hasVersionPicker(one))
        assertFalse(missingVersionCode(one.copy(versionCode = null)))
        val two = detail(codes = listOf("A", "B")).copy(versionCode = null)
        assertTrue(hasVersionPicker(two))
        assertTrue(missingVersionCode(two))
        assertFalse(missingVersionCode(two.copy(versionCode = "B")))
    }
}
