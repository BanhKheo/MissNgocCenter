package com.missngoc.mobile.feature.settings

import com.missngoc.mobile.data.remote.AiTestResultDto
import com.missngoc.mobile.data.remote.AuditLogDto
import com.missngoc.mobile.data.remote.ReportTemplateDto
import com.missngoc.mobile.data.remote.ScoreBand
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// Rules of the admin screens, ported from AiAssistantPage.tsx, ReportTemplatePage.tsx, GradebookSettingsPage.tsx
// and AuditLogsPage.tsx.

// ───── Trợ lý AI (quản trị) ─────

private val VI_MONEY = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US).apply { groupingSeparator = '.'; decimalSeparator = ',' })
    .apply { roundingMode = RoundingMode.HALF_UP } // Intl rounds half away from zero

/** 2,39 $ in Vietnamese style; amounts below one cent read "< 0,01 $". */
fun formatUsd(n: Double): String {
    if (n > 0 && n < 0.01) return "< 0,01 $"
    return "${VI_MONEY.format(BigDecimal.valueOf(n))} $"
}

/** The current month in Vietnam time, "YYYY-MM", [back] months earlier. */
fun monthKey(back: Int, nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = nowMillis + 7 * 3_600_000L }
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.add(Calendar.MONTH, -back)
    return String.format(Locale.ROOT, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

/** "2026-12-08" → "08/12" */
fun dmShort(iso: String): String = iso.drop(5).split("-").reversed().joinToString("/")

/** Engines, as the server names them. */
val ENGINE_LABEL: Map<String, String> = mapOf(
    "claude" to "Claude (Anthropic)",
    "gemini" to "Gemini (Google)",
    "mock" to "Chế độ thử (chưa nối AI thật)",
)

fun engineLabel(engine: String?): String = engine?.let { ENGINE_LABEL[it] ?: it }.orEmpty()

/** The budget figure turns red from 100 %. */
fun overBudget(percent: Int?): Boolean = percent != null && percent >= 100

/** Width of the budget bar, 0–1. */
fun budgetFill(percent: Int): Float = (percent.coerceIn(0, 100)) / 100f

/** Width of a day's bar, 0–1: at least 2 %, the busiest day full. */
fun dayFill(cost: Double, maxDay: Double): Float = (maxOf(2.0, cost / maxOf(1.0, maxDay) * 100) / 100).toFloat().coerceAtMost(1f)

/** The busiest day's cost, at least 1 as on the web (Math.max(1, ...)). */
fun maxDayCost(costs: List<Double>): Double = maxOf(1.0, costs.maxOrNull() ?: 0.0)

/** Ngân sách mỗi tháng (USD): 0–10 000, at most 2 decimals; "," or "." as the decimal mark. Null when not valid. */
fun parseBudget(text: String): Double? {
    val t = text.trim().replace(',', '.')
    if (t.isEmpty()) return 0.0
    val v = t.toBigDecimalOrNull() ?: return null
    if (v.scale() > 2 || v < BigDecimal.ZERO || v > BigDecimal(10_000)) return null
    return v.toDouble()
}

/** A budget as typed: 5 → "5", 2.5 → "2,5". */
fun budgetText(v: Double): String = BigDecimal.valueOf(v).stripTrailingZeros().toPlainString().replace('.', ',')

enum class TestTone { Success, Warning, Error }

/** The connection test's card: success, test mode, or the reason it failed. */
fun testMessage(r: AiTestResultDto): Pair<TestTone, String> = when {
    !r.ok -> TestTone.Error to "Không kết nối được: ${r.error ?: "lỗi không rõ"}"
    r.mock -> TestTone.Warning to "Đang ở chế độ thử, chưa có khoá API nên chưa gọi AI thật"
    else -> TestTone.Success to "Kết nối tốt (${r.model})"
}

// ───── Mẫu bảng điểm ─────

/** The report's columns, in the web's order. */
val REPORT_COLUMNS: List<Pair<String, String>> = listOf(
    "stt" to "STT",
    "studentCode" to "Mã HS",
    "fullName" to "Họ và tên",
    "versionCode" to "Mã đề",
    "correctCount" to "Số câu đúng",
    "score" to "Điểm",
    "rank" to "Xếp loại",
    "note" to "Ghi chú",
)

/** Ticking a column keeps the web's order, whatever order they were ticked in. */
fun toggleColumn(columns: List<String>, key: String): List<String> {
    val next = if (key in columns) columns - key else columns + key
    return REPORT_COLUMNS.map { it.first }.filter { it in next }
}

/** Saved highest first, as the web does before PUT. */
fun sortBands(bands: List<ScoreBand>): List<ScoreBand> = bands.sortedByDescending { it.min }

fun forSaving(config: ReportTemplateDto): ReportTemplateDto = config.copy(scoreBands = sortBands(config.scoreBands))

/** "Thêm dải": a new band at 0, white with black text. */
val NEW_BAND = ScoreBand(min = 0.0, label = "Mới", fill = "#FFFFFF", font = "#000000")

/** The band a sample score falls in, as the report picks it: the first, highest first, whose min it reaches. */
fun bandFor(score10: Double, bands: List<ScoreBand>): ScoreBand? = sortBands(bands).firstOrNull { score10 >= it.min } ?: sortBands(bands).lastOrNull()

/** The title with sample names: {className} and {examTitle}. */
fun sampleTitle(title: String, className: String, examTitle: String): String =
    title.replace("{className}", className).replace("{examTitle}", examTitle)

// ───── Nhật ký thao tác ─────

/** The web's ACTION_LABEL; unknown codes show as they are. */
val ACTION_LABEL: Map<String, String> = mapOf(
    "user.create" to "Tạo tài khoản",
    "user.update" to "Sửa tài khoản",
    "user.reset-password" to "Đặt lại mật khẩu",
    "user.change-password" to "Đổi mật khẩu",
    "role.create" to "Tạo vai trò",
    "role.update" to "Sửa quyền vai trò",
    "role.delete" to "Xoá vai trò",
    "class.create" to "Tạo lớp",
    "class.update" to "Sửa lớp",
    "student.create" to "Thêm học sinh",
    "student.update" to "Sửa học sinh",
    "student.import" to "Nhập học sinh từ Excel",
    "student.transfer" to "Chuyển lớp",
    "student.leave-class" to "Rời lớp",
    "exam.create" to "Tạo bài kiểm tra",
    "exam.update" to "Sửa bài kiểm tra",
    "answer-key.save" to "Lưu đáp án",
    "answer-key.delete" to "Xoá đáp án",
    "grading.run" to "Chấm bài",
    "submission.answer.update" to "Sửa câu khi duyệt",
    "submission.confirm" to "Duyệt xong",
    "submission.version-code" to "Sửa mã đề",
    "submission.image.delete" to "Xoá ảnh",
    "submission.image.move" to "Chuyển ảnh",
    "report-template.update" to "Sửa mẫu bảng điểm",
)

fun actionLabel(action: String): String = ACTION_LABEL[action] ?: action

/** "class · 1a2b3c4d": the entity and the first 8 characters of its id. */
fun entityLabel(row: AuditLogDto): String = row.entity + (row.entityId?.takeIf { it.isNotEmpty() }?.let { " · ${it.take(8)}" } ?: "")

/** "—" when the account is gone. */
fun actorLabel(row: AuditLogDto): String = row.actor?.fullName ?: "—"
