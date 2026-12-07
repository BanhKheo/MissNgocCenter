package com.missngoc.mobile.feature.answerkeys

import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.AnswerKeyItemDto
import com.missngoc.mobile.data.remote.ExamPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** answer-key.ts, answerKeyGrid.ts and AnswerKeyPanel.tsx rules; the first group is answerKeyGrid.test.ts. */
class AnswerKeyRulesTest {
    private fun choice(vararg correct: String) = KeyAnswer(CHOICE, correct.toList())

    // ───── answerKeyGrid.test.ts ─────

    @Test
    fun `đọc dạng có số câu, gồm câu điền từ`() {
        val r = parseKeyString("1.C 2. eight hours", 3, "ABCD")
        assertEquals(choice("C"), r[0])
        assertEquals(KeyAnswer(TEXT, listOf("eight hours")), r[1])
        assertNull(r[2])
    }

    @Test
    fun `đọc dạng 1A 2B và ABCD`() {
        assertEquals(listOf(choice("A"), choice("B")), parseKeyString("1A 2B", 2, "ABCD"))
        assertEquals(listOf(choice("A"), choice("B"), choice("D")), parseKeyString("abd", 3, "ABCD"))
    }

    @Test
    fun `bỏ câu ngoài số câu và chữ ngoài bộ lựa chọn`() {
        assertEquals(listOf(choice("A"), null), parseKeyString("1A 9B", 2, "ABCD"))
        assertEquals(listOf<KeyAnswer?>(null), parseKeyString("1E", 1, "ABCD"))
    }

    // ───── More of parseKeyString ─────

    @Test
    fun `numbered answers stop at the end of their line and drop a trailing comma`() {
        val r = parseKeyString("1. twice,\nPart 2\n2: B", 2, "ABCD")
        assertEquals(KeyAnswer(TEXT, listOf("twice")), r[0])
        assertEquals(choice("B"), r[1])
    }

    @Test
    fun `several letters and pairs with dashes`() {
        assertEquals(listOf(choice("A", "C"), choice("B")), parseKeyString("1.A,C 2)b", 2, "ABCD"))
        assertEquals(listOf(choice("A", "B"), choice("D")), parseKeyString("1-A/B 2 D", 2, "ABCD"))
    }

    @Test
    fun `nothing read gives only nulls`() {
        assertEquals(listOf<KeyAnswer?>(null, null), parseKeyString("xyz", 2, "ABCD"))
    }

    // ───── answer-key.ts ─────

    @Test
    fun `splitTextAnswers splits on slash and bar, trims and drops repeats`() {
        assertEquals(listOf("eight hours", "8 hours"), splitTextAnswers(" eight   hours / 8 hours | eight hours "))
        assertEquals(emptyList<String>(), splitTextAnswers(" / "))
        // A no-break space pasted from Word counts as a space, as in JavaScript
        assertEquals(listOf("eight hours"), splitTextAnswers("eight  hours"))
    }

    @Test
    fun `parseKeyAnswer reads letters, text and refuses the rest`() {
        assertEquals(KeyParse.Ok(choice("A", "C")), parseKeyAnswer("c, a", "ABCD"))
        assertEquals(KeyParse.Ok(KeyAnswer(TEXT, listOf("twice"))), parseKeyAnswer(" twice ", "ABCD"))
        assertEquals(KeyParse.Error("Đang để trống"), parseKeyAnswer("  ", "ABCD"))
        assertEquals(KeyParse.Error("\"E\" không thuộc bộ lựa chọn ABCD"), parseKeyAnswer("E", "ABCD"))
        assertEquals(KeyParse.Error("Mỗi đáp án điền từ tối đa 100 ký tự"), parseKeyAnswer("x".repeat(101), "ABCD"))
    }

    // ───── answerKeyGrid.ts ─────

    @Test
    fun `cells from answers, parts and filled`() {
        assertEquals(Cell(TEXT, text = "eight / 8"), fromAnswer(TEXT, listOf("eight", "8")))
        assertEquals(Cell(CHOICE, correct = listOf("B")), fromAnswer(choice("B")))
        assertEquals(listOf(""), partsOf(""))
        assertEquals(listOf("eight", "8", ""), partsOf("eight / 8 / "))
        assertEquals("a / b", joinParts(listOf("a", "b")))
        assertFalse(isFilled(Cell(TEXT, text = " / ")))
        assertTrue(isFilled(Cell(TEXT, text = "x / ")))
        assertFalse(isFilled(emptyCell(CHOICE)))
    }

    @Test
    fun `fingerprint ignores how a text answer is spaced`() {
        val a = listOf(Cell(TEXT, text = "eight /  8"), Cell(CHOICE, listOf("A")))
        val b = listOf(Cell(TEXT, text = "eight / 8 / "), Cell(CHOICE, listOf("A")))
        assertEquals(fingerprint(a), fingerprint(b))
        assertNotEquals(fingerprint(a), fingerprint(listOf(Cell(TEXT, text = "eight"), Cell(CHOICE, listOf("A")))))
        assertNotEquals(fingerprint(listOf(Cell(CHOICE))), fingerprint(listOf(Cell(TEXT))))
    }

    // ───── AnswerKeyPanel.tsx ─────

    @Test
    fun `a tap replaces the letter, or adds it with multi on`() {
        val cell = Cell(CHOICE, listOf("C"))
        assertEquals(listOf("A"), toggle(cell, "A", multi = false).correct)
        assertEquals(listOf("A", "C"), toggle(cell, "A", multi = true).correct)
        assertEquals(emptyList<String>(), toggle(cell, "C", multi = false).correct)
        assertEquals(listOf("A"), toggle(Cell(CHOICE, listOf("A", "C")), "C", multi = true).correct)
        assertEquals(Cell(TEXT), switchKind(cell))
        assertEquals(Cell(CHOICE), switchKind(Cell(TEXT, text = "x")))
    }

    @Test
    fun `missing questions show the first 15 then an ellipsis`() {
        val grid = List(17) { emptyCell(CHOICE) }.toMutableList().apply { this[0] = Cell(CHOICE, listOf("A")) }
        val missing = missingQuestions(grid)
        assertEquals((2..17).toList(), missing)
        assertEquals("2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16…", missingList(missing))
        assertEquals("1, 2", missingList(listOf(1, 2)))
    }

    @Test
    fun `version codes are letters, digits and dashes up to 10`() {
        assertTrue(isValidVersionCode("101"))
        assertTrue(isValidVersionCode("DE-A2"))
        assertFalse(isValidVersionCode(""))
        assertFalse(isValidVersionCode("A B"))
        assertFalse(isValidVersionCode("12345678901"))
        assertEquals("ABC", normalizeCode(" abc "))
        assertEquals("_", versionUrl(""))
        assertEquals("101", versionUrl("101"))
    }

    @Test
    fun `version options as the web's selector`() {
        assertEquals(listOf("", NEW_VERSION), versionOptions(emptyList(), canEdit = true))
        assertEquals(listOf("101", "102", NEW_VERSION), versionOptions(listOf("101", "102"), canEdit = true))
        assertEquals(listOf("", "101"), versionOptions(listOf("", "101"), canEdit = false))
        assertTrue(showVersionSelector(listOf("101"), canEdit = true))
        assertFalse(showVersionSelector(listOf("101"), canEdit = false))
        assertTrue(showVersionSelector(listOf("101", "102"), canEdit = false))
    }

    private fun part(name: String, from: Int, to: Int, firstQ: Int, lastQ: Int) =
        ExamPart(name = name, kind = CHOICE, from = from, to = to, points = 2.0, firstQ = firstQ, lastQ = lastQ)

    @Test
    fun `groups follow the exam's parts when they match, else blocks of 20`() {
        val parts = listOf(part("Part 1", 1, 5, 1, 5), part("Part 2", 1, 3, 6, 8))
        val byParts = keyGroups(8, parts)
        assertEquals(listOf(0 to 5, 5 to 8), byParts.map { it.start to it.end })
        assertEquals(listOf(1, 1), byParts.map { it.paperFrom })
        assertEquals("Part 2", byParts[1].part?.name)

        val blocks = keyGroups(45, parts) // parts end at 8, not 45
        assertEquals(listOf(Triple(0, 20, 1), Triple(20, 40, 21), Triple(40, 45, 41)), blocks.map { Triple(it.start, it.end, it.paperFrom) })
        assertNull(blocks[0].part)
        assertEquals(emptyList<KeyGroup>(), keyGroups(0, null))
    }

    @Test
    fun `a new version takes each question's kind from the first version`() {
        val first = AnswerKeyGridDto("101", listOf(AnswerKeyItemDto(1, CHOICE, listOf("C")), AnswerKeyItemDto(2, TEXT, listOf("twice"))))
        assertEquals(listOf(Cell(CHOICE, listOf("C")), Cell(TEXT, text = "twice")), gridOf(2, first, listOf(first)))
        assertEquals(listOf(Cell(CHOICE), Cell(TEXT), Cell(CHOICE)), gridOf(3, null, listOf(first)))
    }

    @Test
    fun `saved points go back with each question`() {
        val items = itemsOf(listOf(Cell(CHOICE, listOf("A")), Cell(TEXT, text = "eight / 8")), mapOf(1 to 0.5))
        assertEquals(AnswerKeyItemDto(1, CHOICE, listOf("A"), 0.5), items[0])
        assertEquals(AnswerKeyItemDto(2, TEXT, listOf("eight", "8"), null), items[1])
    }

    @Test
    fun `preview text of an answer`() {
        assertEquals("7-A/B", keyPreviewText(AnswerKeyItemDto(7, CHOICE, listOf("A", "B")), bracketText = true))
        assertEquals("8-[a/b/c…]", keyPreviewText(AnswerKeyItemDto(8, TEXT, listOf("a", "b", "c", "d")), bracketText = true))
        assertEquals("8-[a]", keyPreviewText(AnswerKeyItemDto(8, TEXT, listOf("a")), bracketText = true))
        assertEquals("8-a/b/c/d", keyPreviewText(AnswerKeyItemDto(8, TEXT, listOf("a", "b", "c", "d")), bracketText = false))
    }

    @Test
    fun `the draft survives as strings`() {
        val grid = listOf(Cell(CHOICE, listOf("A", "C")), Cell(TEXT, text = "eight / "), Cell(CHOICE), Cell(TEXT))
        assertEquals(grid, decodeGrid(encodeGrid(grid)))
    }
}
