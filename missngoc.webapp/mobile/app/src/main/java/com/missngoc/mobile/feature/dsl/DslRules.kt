package com.missngoc.mobile.feature.dsl

import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.AnswerKeyItemDto
import com.missngoc.mobile.data.remote.DslDiagnostic
import com.missngoc.mobile.data.remote.DslFlag
import com.missngoc.mobile.data.remote.ExamDto
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

// Rules of Soạn đề bằng ExamDSL, ported from the web: dslSource.ts (source and prompt from an exam), DslEditor.tsx
// (syntax colors, error marks, jumping to a problem), DslPanels.tsx and ExamDslPage.tsx (tags, save plan).

// ───── dslSource.ts ─────

/** The web's `quote`: a DSL string with \ and " escaped. */
fun dslQuote(s: String): String = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

/** A number as JavaScript prints it: 10 → "10", 0.375 → "0.375". */
fun jsNumber(x: Double): String {
    if (x.isNaN()) return "NaN"
    if (x.isInfinite()) return if (x > 0) "Infinity" else "-Infinity"
    if (x == Math.rint(x) && abs(x) < 1e15) return x.toLong().toString()
    return BigDecimal(x.toString()).stripTrailingZeros().toPlainString()
}

/** The web's `num`: rounded to 3 decimals, printed without trailing zeros. */
private fun num(x: Double): String = jsNumber(BigDecimal(x).setScale(3, RoundingMode.HALF_UP).toDouble())

/** [5, 6, 7, 8, 18] → "5-8, 18" */
fun dslRanges(qs: List<Int>): String {
    val sorted = qs.distinct().sorted()
    val parts = mutableListOf<String>()
    var i = 0
    while (i < sorted.size) {
        val start = sorted[i]
        while (i + 1 < sorted.size && sorted[i + 1] == sorted[i] + 1) i++
        parts += if (start == sorted[i]) "$start" else "$start-${sorted[i]}"
        i++
    }
    return parts.joinToString(", ")
}

/** Key lines: neighbouring choice questions share a line of at most 10; each text question has its own line. */
private fun keyLines(items: List<AnswerKeyItemDto>): List<String> {
    val lines = mutableListOf<String>()
    val sorted = items.sortedBy { it.q }
    var run = mutableListOf<AnswerKeyItemDto>()
    fun flush() {
        if (run.isEmpty()) return
        val head = if (run.size == 1) "${run[0].q}" else "${run.first().q}-${run.last().q}"
        lines += "    ${head.padEnd(6)} ${run.joinToString(" ") { it.correct.joinToString("/") }}"
        run = mutableListOf()
    }
    for (it in sorted) {
        if (it.kind == "text") {
            flush()
            lines += "    ${it.q.toString().padEnd(6)} ${it.correct.joinToString(" / ") { c -> dslQuote(c) }}"
        } else {
            if (run.isNotEmpty() && (run.last().q != it.q - 1 || run.size == 10)) flush()
            run += it
        }
    }
    flush()
    return lines
}

/** Prompt for Gemini / ChatGPT, sent with the Word file of the paper, so the AI writes the .exam file. */
fun buildDslPrompt(title: String, maxScore: Double): String {
    val max = jsNumber(maxScore)
    return """Bạn là trợ lý soạn đáp án cho phần mềm chấm bài kiểm tra bằng ảnh của trung tâm tiếng Anh.
Tôi gửi kèm đề kiểm tra "$title" (file Word, phần ĐÁP ÁN ở cuối đề).

Hãy viết MỘT file ExamDSL (.exam) mô tả đề này. Chỉ trả về mã nguồn trong một khối ```, không giải thích.

CÚ PHÁP (đúng thứ tự, đúng từ khoá, chữ thường):
exam "$title" {
  questions <tổng số câu, đánh số liền 1..N>
  options   A B C D              // chữ cái của câu trắc nghiệm (A B C D hoặc A B C D E)
  max       $max
  layout    "<mô tả ngắn bằng tiếng Anh: số trang ảnh, phần nào ứng với câu nào, chỗ học sinh ghi đáp án>"
  section "<tên phần>" <câu từ>-<câu đến> <choice|text> score <điểm phần>
  ...
  key {
    <câu từ>-<câu đến>  <đáp án trắc nghiệm cách nhau bằng dấu cách>     // VD 1-8  B A C D A B D C
    <câu>  "<đáp án>" / "<cách viết đúng khác>" / ...                    // câu viết, mỗi câu một dòng
  }
}
review {
  flag "AI không chắc"  when answer.status in [unclear, multiple]
  flag "Tên không khớp" when submission.nameMismatch
  flag "Không rõ mã đề" when not submission.versionKnown
}

QUY TẮC:
- Đánh số câu LIỀN từ 1 đến N cho cả đề, kể cả khi trên giấy mỗi phần đánh lại từ 1. Ghi chú thích // ở đầu file:
  "Part 2 câu 1-10 trên giấy = câu 21-30 trong app".
- section: "choice" là trắc nghiệm chọn A/B/C/D; "text" là câu viết (điền từ, chính tả, dịch, chia dạng từ...).
  Một phần trên đề có cả câu trắc nghiệm và câu viết thì tách 2 section. Tên phần luôn đặt trong dấu ngoặc kép.
- score: điểm của cả phần theo đề. Phần bị tách thì chia điểm theo số câu. Tổng score các section phải bằng $max.
  Đề không ghi điểm từng phần thì bỏ "score", máy chia đều.
- key trắc nghiệm: mỗi câu MỘT chữ cái; câu có nhiều đáp án đúng ghi B/D. Mỗi dòng tối đa 10 câu.
- key câu viết: mỗi câu một dòng, mọi cách viết đúng đặt trong "..." và ngăn cách bằng " / ". Hãy TỰ TẠO đủ cách viết đúng:
  + hoa / thường, gạch nối, khoảng trắng (VD "T-shirt" / "t-shirt" / "tshirt" / "T shirt");
  + viết tắt và viết đầy đủ (VD "mustn't litter" / "must not litter");
  + tiếng Việt có dấu và không dấu, cách nói tương đương (VD "phong cảnh" / "cảnh quan" / "phong canh");
  + từ đồng nghĩa đúng nghĩa trong ngữ cảnh (VD "fridge" / "refrigerator"). Không thêm từ khác nghĩa hay sai từ loại.
- Phần nghe / chính tả: đáp án theo đúng thứ tự danh sách đọc cho học sinh nghe. Phần dịch: đáp án theo chiều đề yêu cầu.
- Đề có nhiều mã đề: thêm dòng "versions 101 102" sau options và viết mỗi mã một khối "key 101 { ... }".
- Trong chuỗi không dùng dấu " (thay bằng ') và không xuống dòng.
Kiểm tra lại trước khi trả: số câu trong key = questions; không câu nào thiếu hoặc lặp; tổng score = $max."""
}

/** Starting file for an exam without keys: the AI writes it from the prompt, or the user types it. */
fun emptyExamSource(title: String, maxScore: Double): String = listOf(
    "// Chưa có đáp án. Bấm \"Sao chép prompt\" gửi AI kèm file Word đề, rồi dán mã AI trả về vào đây; hoặc tự gõ.",
    "exam ${dslQuote(title.ifEmpty { "Bài kiểm tra" })} {",
    "  questions 20",
    "  options   A B C D",
    "  max       ${jsNumber(maxScore)}",
    "",
    "  key {",
    "    // Ví dụ:  1-10  B A C D A B D C A B",
    "  }",
    "}",
    "",
).joinToString("\n")

private data class Group(val kind: String, val points: Double, val qs: MutableList<Int>)

/**
 * Sections that keep each question's kind and points as the app has them: questions of the same kind and points
 * together. When the points add up to the maximum, `score` (exact); otherwise `weight` in proportion.
 */
private fun sectionLines(items: List<AnswerKeyItemDto>, maxScore: Double): List<String> {
    val groups = LinkedHashMap<String, Group>()
    for (it in items) {
        val points = it.points ?: 0.0
        groups.getOrPut("${it.kind}|$points") { Group(it.kind, points, mutableListOf()) }.qs += it.q
    }
    val list = groups.values.sortedBy { g -> g.qs.min() }
    val samePoints = list.map { it.points }.toSet().size == 1
    if (samePoints && list.all { it.kind == "choice" }) return emptyList() // all choice, equal shares: no sections
    val total = list.sumOf { it.points * it.qs.size }
    val useScore = !samePoints && abs(total - maxScore) < 1e-6
    // JavaScript's Math.min() of nothing is Infinity, and `Infinity || 1` stays Infinity
    val minPoints = list.minOfOrNull { it.points }?.takeIf { it != 0.0 } ?: if (list.isEmpty()) Double.POSITIVE_INFINITY else 1.0
    val perKind = mutableMapOf("choice" to 0, "text" to 0)
    val lines = list.map { g ->
        val base = if (g.kind == "text") "Điền từ" else "Trắc nghiệm"
        val count = list.count { it.kind == g.kind }
        val name = if (count > 1) {
            perKind[g.kind] = (perKind[g.kind] ?: 0) + 1
            "$base ${perKind[g.kind]}"
        } else base
        val mod = when {
            samePoints -> ""
            useScore -> "  score ${num(g.points * g.qs.size)}"
            else -> "  weight ${num(g.points / minPoints)}"
        }
        "  section ${dslQuote(name).padEnd(16)} ${dslRanges(g.qs).padEnd(14)} ${g.kind.padEnd(6)}$mod"
    }
    return listOf("") + lines
}

/**
 * The .exam file built from the exam and its keys in the app, for an exam never edited in ExamDSL. Saving it again
 * keeps every question's kind and points.
 */
fun sourceFromApp(exam: ExamDto, keys: List<AnswerKeyGridDto>): String {
    val out = mutableListOf("// Tạo từ thông tin và đáp án đang có trong app. Sửa xong bấm \"Lưu vào bài kiểm tra\".")
    val versions = keys.map { it.versionCode }.filter { it.isNotEmpty() }
    val first = keys.firstOrNull()?.items.orEmpty()

    out += "exam ${dslQuote(exam.title)} {"
    out += "  questions ${exam.questionCount}"
    out += "  options   ${(exam.options ?: "ABCD").toList().joinToString(" ")}"
    out += "  max       ${jsNumber(exam.maxScore)}"
    if (versions.isNotEmpty()) out += "  versions  ${versions.joinToString(" ")}"
    exam.layoutHint?.takeIf { it.isNotEmpty() }?.let { out += "  layout    ${dslQuote(it)}" }
    out += sectionLines(first, exam.maxScore)
    if (keys.isEmpty()) {
        out += listOf("", "  key {", "    // Ghi đáp án câu 1 đến ${exam.questionCount}, ví dụ: 1-10  B A C D A B D C A B", "  }")
    }
    for (k in keys) {
        out += ""
        out += "  key${if (k.versionCode.isNotEmpty()) " " + k.versionCode else ""} {"
        out += keyLines(k.items)
        out += "  }"
    }
    out += listOf("}", "")
    out += listOf(
        "review {",
        "  flag \"AI không chắc\"  when answer.status in [unclear, multiple]",
        "  flag \"Tên không khớp\" when submission.nameMismatch",
        "  flag \"Không rõ mã đề\" when not submission.versionKnown",
        "}",
        "",
    )
    return out.joinToString("\n")
}

/** What the editor opens with: the saved source, else one built from the keys, else the starting file. */
fun initialSource(saved: String?, exam: ExamDto, keys: List<AnswerKeyGridDto>): String =
    saved ?: if (keys.isNotEmpty()) sourceFromApp(exam, keys) else emptyExamSource(exam.title, exam.maxScore)

// ───── DslEditor.tsx: syntax colors ─────

/** Token kinds and the web's classes: c comment, s string, h color, n number, k keyword, l letter, o operator. */
enum class TokenKind { Comment, Str, Color, Number, Keyword, Letter, Operator }

data class Token(val start: Int, val end: Int, val kind: TokenKind)

val DSL_KEYWORDS: Set<String> = (
    "exam questions options max versions layout section key choice text weight score report title " +
        "columns style band else fill font review flag when count and or not in true false none"
    ).split(" ").toSet()

private val TOKEN = Regex(
    """(//.*$)|("(?:[^"\\]|\\.)*"?)|(#[0-9A-Fa-f]*)|(\d+(?:\.\d+)?)|([A-Za-z_][A-Za-z0-9_]*)|(>=|<=|==|!=|[{}()\[\],\-/<>.])""",
)
private val LETTER = Regex("^[A-E]$")

/** The colored parts of one line; plain words (not keywords or A–E) and spaces get no token. */
fun tokenize(line: String): List<Token> = TOKEN.findAll(line).mapNotNull { m ->
    val g = m.groups
    val kind = when {
        g[1] != null -> TokenKind.Comment
        g[2] != null -> TokenKind.Str
        g[3] != null -> TokenKind.Color
        g[4] != null -> TokenKind.Number
        g[5] != null -> {
            val word = m.value
            when {
                word in DSL_KEYWORDS -> TokenKind.Keyword
                LETTER.matches(word) -> TokenKind.Letter
                else -> null
            }
        }
        else -> TokenKind.Operator
    }
    kind?.let { Token(m.range.first, m.range.last + 1, it) }
}.toList()

/** A wavy underline on one line: columns [from, to), zero-based. */
data class Mark(val from: Int, val to: Int, val error: Boolean)

/** Each diagnostic's underline on its first line, as the web draws it. Keys are 1-based line numbers. */
fun diagnosticMarks(diagnostics: List<DslDiagnostic>, lines: List<String>): Map<Int, List<Mark>> {
    val byLine = mutableMapOf<Int, MutableList<Mark>>()
    for (d in diagnostics) {
        val to = if (d.endLine == d.line) d.endColumn else (lines.getOrNull(d.line - 1)?.length ?: 0) + 1
        byLine.getOrPut(d.line) { mutableListOf() } += Mark(d.column - 1, maxOf(to - 1, d.column), d.isError)
    }
    return byLine
}

/** The selection "goTo" puts on a problem: its start, and its end on the same line or one character. */
fun problemSelection(source: String, d: DslDiagnostic): IntRange {
    val lines = source.split("\n")
    var pos = 0
    for (i in 0 until (d.line - 1).coerceAtMost(lines.size)) pos += lines[i].length + 1
    val start = (pos + d.column - 1).coerceIn(0, source.length)
    val end = (pos + if (d.endLine == d.line) d.endColumn - 1 else d.column).coerceIn(start, source.length)
    return start..end
}

// ───── ExamDslPage.tsx and DslPanels.tsx ─────

/** The tag beside the title. */
sealed interface DslStatus {
    data object Checking : DslStatus // "Đang kiểm tra…"
    data class Errors(val count: Int) : DslStatus // "N lỗi"
    data class Warnings(val count: Int) : DslStatus // "Hợp lệ · N cảnh báo"
    data object Valid : DslStatus // "Hợp lệ"
}

fun dslStatus(diagnostics: List<DslDiagnostic>?): DslStatus {
    if (diagnostics == null) return DslStatus.Checking
    val errors = diagnostics.count { it.isError }
    return when {
        errors > 0 -> DslStatus.Errors(errors)
        diagnostics.isNotEmpty() -> DslStatus.Warnings(diagnostics.size)
        else -> DslStatus.Valid
    }
}

/** "pha từ vựng" … */
val DSL_PHASE: Map<String, String> = mapOf("lexical" to "từ vựng", "syntax" to "cú pháp", "semantic" to "ngữ nghĩa", "optimize" to "tối ưu")

/** Numbers in the panels: 0,375; whole numbers as they are. */
fun dslFmt(x: Double): String = if (x == Math.rint(x)) jsNumber(x) else num(x).replace('.', ',')

/** "Mã đề chung" is "_" on the compiler's keys and in URLs, "" in the app. */
const val SHARED_VERSION = "_"

/** A note of the confirmation before saving, and the parts the web numbers. */
sealed interface SaveNote {
    /** "N bài đã chấm sẽ được tính lại điểm theo đáp án mới (không gọi lại AI)." */
    data class Regrade(val count: Int) : SaveNote
    /** "Xoá đáp án các mã đề không còn trong file: 101, mã chung." */
    data class Removed(val codes: List<String>) : SaveNote
    /** "Mẫu bảng điểm dùng chung của cả trung tâm sẽ đổi theo khối report." */
    data object Report : SaveNote
}

/**
 * What "Lưu vào bài kiểm tra" writes, in the web's order: PATCH the exam, PUT each key, DELETE the versions no longer
 * in the file, the report template when asked, then the source.
 */
data class DslSavePlan(
    val exam: JsonObject,
    /** Version as the URL wants it ("_" for the shared one), and its { items } body. */
    val keys: List<Pair<String, JsonElement>>,
    /** Versions to delete, "" for the shared one. */
    val removed: List<String>,
    val report: JsonElement?,
    val notes: List<SaveNote>,
    val questionCount: Int,
)

/** Null when the compiler's outputs are missing. [graded] is GRADED + NEEDS_REVIEW of the exam. */
fun planDslSave(outputs: JsonObject?, existing: List<String>, graded: Int, withReport: Boolean): DslSavePlan? {
    outputs ?: return null
    val exam = outputs["exam"] as? JsonObject ?: return null
    val keys = outputs["keys"] as? JsonObject ?: return null
    val newCodes = keys.keys.map { if (it == SHARED_VERSION) "" else it }
    val removed = existing.filter { it !in newCodes }
    val notes = buildList {
        if (graded > 0) add(SaveNote.Regrade(graded))
        if (removed.isNotEmpty()) add(SaveNote.Removed(removed))
        if (withReport) add(SaveNote.Report)
    }
    val patch = buildJsonObject {
        for (field in listOf("title", "questionCount", "options", "maxScore")) exam[field]?.let { put(field, it) }
        put("layoutHint", exam["layoutHint"] ?: kotlinx.serialization.json.JsonNull)
    }
    return DslSavePlan(
        exam = patch,
        keys = keys.entries.map { it.key to it.value },
        removed = removed,
        report = if (withReport) outputs["report"] else null,
        notes = notes,
        questionCount = exam["questionCount"]?.jsonPrimitive?.intOrNull ?: 0,
    )
}

/** "101, mã chung" */
fun removedLabel(codes: List<String>, shared: String): String = codes.joinToString(", ") { it.ifEmpty { shared } }

/** "Tải file .exam": the exam's title without characters files cannot hold. */
fun examFileName(title: String): String = title.replace(Regex("""[\\/:*?"<>|]+"""), "-") + ".exam"

/** "Unclear (câu 3, 5); Tên không khớp": why a simulated paper needs review. */
fun flagSummary(flags: List<DslFlag>): String {
    val why = LinkedHashMap<String, MutableList<Int>>()
    for (f in flags) why.getOrPut(f.rule) { mutableListOf() }.also { list -> f.q?.takeIf { it != 0 }?.let { list += it } }
    return why.entries.joinToString("; ") { (rule, qs) -> rule + if (qs.isNotEmpty()) " (câu ${qs.joinToString(", ")})" else "" }
}
