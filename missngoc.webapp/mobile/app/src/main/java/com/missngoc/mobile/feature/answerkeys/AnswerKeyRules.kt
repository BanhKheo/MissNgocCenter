package com.missngoc.mobile.feature.answerkeys

import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.AnswerKeyItemDto
import com.missngoc.mobile.data.remote.ExamPart

// The web's answer key rules, as pure functions: packages/core/src/answer-key.ts (splitTextAnswers, parseKeyAnswer)
// and apps/web/src/views/exams/answerKeyGrid.ts and AnswerKeyPanel.tsx. Tests use the web's examples.

const val CHOICE = "choice"
const val TEXT = "text"

/** "Mã đề chung" travels in the URL as "_" (DEFAULT_VERSION_URL_PARAM). */
const val DEFAULT_VERSION_URL = "_"

/** The version selector's "+ Thêm mã đề mới". */
const val NEW_VERSION = "__new__"

/** Longest accepted spelling of a text answer (MAX_TEXT_ANSWER). */
const val MAX_TEXT_ANSWER = 100

/** Questions per group when the exam has no parts: "Part 1 · câu 1–20". */
const val PART_SIZE = 20

/** Missing questions listed on save before "…". */
const val MISSING_SHOWN = 15

/** An answer read from text: kind and the correct letters or spellings. */
data class KeyAnswer(val kind: String, val correct: List<String>)

/** [parseKeyAnswer]: an answer, or the web's reason it cannot be read. */
sealed interface KeyParse {
    data class Ok(val answer: KeyAnswer) : KeyParse
    data class Error(val message: String) : KeyParse
}

/** One question of the grid: a choice keeps its letters, a text question the string being typed (" / " between spellings). */
data class Cell(val kind: String, val correct: List<String> = emptyList(), val text: String = "")

/** JavaScript's `\s`: ASCII spaces plus the Unicode ones (no-break, ideographic, BOM); Android has no `(?U)`. */
private val SPACES = Regex("[\\s\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]+")
private val LETTER_LIST = Regex("^[A-Za-z](\\s*[,;/]\\s*[A-Za-z])*$")
private val LETTER_SPLIT = Regex("[\\s,;/]+")

/** "eight hours / 8 hours" or "eight hours | 8 hours" → the accepted spellings, without repeats. */
fun splitTextAnswers(value: String): List<String> =
    value.split('/', '|').map { it.replace(SPACES, " ").trim() }.filter { it.isNotEmpty() }.distinct()

/**
 * One answer: a letter, or letters between commas, is a choice question; anything else is a text question, its
 * spellings between "/".
 */
fun parseKeyAnswer(raw: String, options: String): KeyParse {
    val s = raw.replace(SPACES, " ").trim()
    if (s.isEmpty()) return KeyParse.Error("Đang để trống")
    if (LETTER_LIST.matches(s)) {
        val letters = s.uppercase().split(LETTER_SPLIT).filter { it.isNotEmpty() }.distinct().sorted()
        val bad = letters.filter { !options.contains(it) }
        if (bad.isNotEmpty()) return KeyParse.Error("\"${bad.joinToString(", ")}\" không thuộc bộ lựa chọn $options")
        return KeyParse.Ok(KeyAnswer(CHOICE, letters))
    }
    val texts = splitTextAnswers(s)
    if (texts.isEmpty()) return KeyParse.Error("Đang để trống")
    if (texts.any { it.length > MAX_TEXT_ANSWER }) return KeyParse.Error("Mỗi đáp án điền từ tối đa $MAX_TEXT_ANSWER ký tự")
    return KeyParse.Ok(KeyAnswer(TEXT, texts))
}

fun emptyCell(kind: String) = Cell(kind)

fun fromAnswer(kind: String, correct: List<String>): Cell =
    if (kind == TEXT) Cell(TEXT, text = correct.joinToString(" / ")) else Cell(CHOICE, correct = correct)

fun fromAnswer(a: KeyAnswer): Cell = fromAnswer(a.kind, a.correct)

/** A text question: one field per accepted spelling. */
fun partsOf(text: String): List<String> = if (text.isEmpty()) listOf("") else text.split(" / ")

fun joinParts(parts: List<String>): String = parts.joinToString(" / ")

fun isFilled(c: Cell): Boolean = if (c.kind == TEXT) splitTextAnswers(c.text).isNotEmpty() else c.correct.isNotEmpty()

/** A short form of the grid, to tell "Có thay đổi chưa lưu". */
fun fingerprint(grid: List<Cell>): String = grid.joinToString("\u0001") { c ->
    if (c.kind == TEXT) "t:" + splitTextAnswers(c.text).joinToString("\u0002") else "c:" + c.correct.joinToString(",")
}

private val NUMBERED = Regex("(?:^|[\\s,;])(\\d+)\\s*[.:)]")
private val PAIRS = Regex("(\\d+)\\s*[.:)-]?\\s*([A-E](?:\\s*[,/]\\s*[A-E])*)")
private val PAIR_SPLIT = Regex("[,/\\s]+")
private val LINE_BREAK = Regex("\\r?\\n")
private val TRAILING_SEPARATOR = Regex("[,;]\\s*$")

/** Reads pasted answers: "1.C 2.D 5. twice 8. eight hours", "1A 2B 3C" or "ABCDA…". Null where nothing was read. */
fun parseKeyString(text: String, count: Int, options: String): List<KeyAnswer?> {
    val out = MutableList<KeyAnswer?>(count) { null }
    // Numbers followed by . : ) cut the text by question, so text answers can be read too. Others are skipped.
    val numbered = NUMBERED.findAll(text).toList()
    if (numbered.isNotEmpty()) {
        numbered.forEachIndexed { i, m ->
            val q = m.groupValues[1].toIntOrNull() ?: return@forEachIndexed
            val end = if (i + 1 < numbered.size) numbered[i + 1].range.first else text.length
            // An answer does not run past its line, so it does not take the words of what follows
            val raw = text.substring(m.range.last + 1, end).split(LINE_BREAK)[0].replace(TRAILING_SEPARATOR, "")
            val parsed = parseKeyAnswer(raw, options)
            if (q in 1..count && parsed is KeyParse.Ok) out[q - 1] = parsed.answer
        }
        return out
    }
    val t = text.uppercase()
    val pairs = PAIRS.findAll(t).toList()
    if (pairs.isNotEmpty()) {
        for (m in pairs) {
            val q = m.groupValues[1].toIntOrNull() ?: continue
            val letters = m.groupValues[2].split(PAIR_SPLIT).filter { it.isNotEmpty() && options.contains(it) }
            if (q in 1..count && letters.isNotEmpty()) out[q - 1] = KeyAnswer(CHOICE, letters)
        }
        return out
    }
    t.filter { it in 'A'..'E' }.take(count).forEachIndexed { i, l ->
        if (options.contains(l)) out[i] = KeyAnswer(CHOICE, listOf(l.toString()))
    }
    return out
}

/** A tap on a letter: it goes if chosen; otherwise it replaces the others, or joins them with [multi] on. */
fun toggle(cell: Cell, letter: String, multi: Boolean): Cell = when {
    letter in cell.correct -> cell.copy(correct = cell.correct - letter)
    multi -> cell.copy(correct = (cell.correct + letter).sorted())
    else -> cell.copy(correct = listOf(letter))
}

/** "Điền từ" / "đổi sang A–D": the question starts empty in the other kind. */
fun switchKind(cell: Cell): Cell = emptyCell(if (cell.kind == CHOICE) TEXT else CHOICE)

/** Question numbers (from 1) still empty. */
fun missingQuestions(grid: List<Cell>): List<Int> = grid.mapIndexedNotNull { i, c -> if (isFilled(c)) null else i + 1 }

/** "1, 2, 3", the first 15 then "…". */
fun missingList(missing: List<Int>): String =
    missing.take(MISSING_SHOWN).joinToString(", ") + if (missing.size > MISSING_SHOWN) "…" else ""

/** A new version code: letters, digits and "-", at most 10. [code] is already trimmed and upper case. */
fun isValidVersionCode(code: String): Boolean = Regex("^[A-Z0-9-]{1,10}$").matches(code)

/** The code a typed new version is saved under. */
fun normalizeCode(typed: String): String = typed.trim().uppercase()

/** The URL part of a version: "_" for "Mã đề chung". */
fun versionUrl(code: String): String = code.ifEmpty { DEFAULT_VERSION_URL }

/**
 * The selector's values in order: "" ("Mã đề chung") when it exists or nothing does, each code, then
 * [NEW_VERSION] for an editor.
 */
fun versionOptions(existing: List<String>, canEdit: Boolean): List<String> = buildList {
    if ("" in existing || existing.isEmpty()) add("")
    addAll(existing.filter { it.isNotEmpty() })
    if (canEdit) add(NEW_VERSION)
}

/** The selector shows for an editor, or when there is more than one version to choose from. */
fun showVersionSelector(existing: List<String>, canEdit: Boolean): Boolean = canEdit || existing.size > 1

/**
 * A group of the grid: questions [start] until [end] (0-based, end excluded), numbered from [paperFrom] on paper.
 * [part] is the exam's own part, or null for "Part [index] · câu a–b".
 */
data class KeyGroup(val index: Int, val start: Int, val end: Int, val paperFrom: Int, val part: ExamPart? = null)

/** The exam's parts when they cover exactly [count] questions; otherwise blocks of 20. */
fun keyGroups(count: Int, structure: List<ExamPart>?): List<KeyGroup> {
    val parts = structure?.takeIf { it.isNotEmpty() && it.last().lastQ == count }
    if (parts != null) return parts.mapIndexed { i, p -> KeyGroup(i + 1, p.firstQ - 1, p.lastQ, p.from, p) }
    return (0 until (count + PART_SIZE - 1) / PART_SIZE).map { p ->
        val start = p * PART_SIZE
        KeyGroup(p + 1, start, minOf(count, start + PART_SIZE), start + 1)
    }
}

/** The grid of a version: its saved answers; new versions take each question's kind from the first version. */
fun gridOf(count: Int, key: AnswerKeyGridDto?, keys: List<AnswerKeyGridDto>): List<Cell> = List(count) { i ->
    val item = key?.items?.firstOrNull { it.q == i + 1 }
    item?.let { fromAnswer(it.kind, it.correct) } ?: emptyCell(keys.firstOrNull()?.items?.firstOrNull { it.q == i + 1 }?.kind ?: CHOICE)
}

/** What is sent on save; each question keeps its saved points, so the AI's points per part are not spread evenly. */
fun itemsOf(grid: List<Cell>, points: Map<Int, Double>): List<AnswerKeyItemDto> = grid.mapIndexed { i, c ->
    AnswerKeyItemDto(i + 1, c.kind, if (c.kind == TEXT) splitTextAnswers(c.text) else c.correct, points[i + 1])
}

/**
 * The short form of an answer to check against the paper key: "7-A/B"; with [bracketText] a text question shows
 * at most three spellings, "8-[eight/8/eight hours…]" (AiAnswerModal); without, all of them (KeyPreview).
 */
fun keyPreviewText(item: AnswerKeyItemDto, bracketText: Boolean): String {
    if (bracketText && item.kind == TEXT) {
        val more = if (item.correct.size > 3) "…" else ""
        return "${item.q}-[${item.correct.take(3).joinToString("/")}$more]"
    }
    return "${item.q}-${item.correct.joinToString("/")}"
}

// ───── Draft kept in SavedStateHandle ─────

/** The grid as strings for SavedStateHandle: "c" + letters, or "t" + text. */
fun encodeGrid(grid: List<Cell>): ArrayList<String> =
    ArrayList(grid.map { if (it.kind == TEXT) "t" + it.text else "c" + it.correct.joinToString(",") })

fun decodeGrid(saved: List<String>): List<Cell> = saved.map { s ->
    if (s.startsWith("t")) Cell(TEXT, text = s.substring(1))
    else Cell(CHOICE, correct = s.substring(1).split(',').filter { it.isNotEmpty() })
}
