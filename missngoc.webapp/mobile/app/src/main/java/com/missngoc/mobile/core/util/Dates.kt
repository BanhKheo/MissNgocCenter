package com.missngoc.mobile.core.util

import java.util.Calendar
import java.util.Locale

// Calendar dates as "yyyy-MM-dd" strings, never shifted by time zone: a session on 25/11 is on 25/11 wherever the
// phone is. java.time needs API 26, so the few sums needed are done here (minSdk 24).

/** "2026-11-25T00:00:00.000Z" → "2026-11-25" (web: `ymd`). */
fun ymd(iso: String): String = iso.take(10)

/** Days since 1970-01-01 of a "yyyy-MM-dd" date (Howard Hinnant's days_from_civil). */
fun epochDay(date: String): Long {
    val (y0, m, d) = ymd(date).split("-").map { it.toLong() }
    val y = if (m <= 2) y0 - 1 else y0
    val era = Math.floorDiv(y, 400L)
    val yoe = y - era * 400
    val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097 + doe - 719468
}

/** The "yyyy-MM-dd" date of a day count since 1970-01-01. */
fun dateOfEpochDay(day: Long): String {
    val z = day + 719468
    val era = Math.floorDiv(z, 146097L)
    val doe = z - era * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = mp + (if (mp < 10) 3 else -9)
    val y = yoe + era * 400 + (if (m <= 2) 1 else 0)
    return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
}

/** 1 = thứ 2 … 7 = chủ nhật, as the web's `dayjs(date).day() || 7`. 1970-01-01 was a Thursday. */
fun weekdayOf(date: String): Int = (Math.floorMod(epochDay(date) + 3, 7L) + 1).toInt()

/** "T3", "CN": the web's `WEEKDAY_LABEL[dayjs(date).day() || 7]`. */
fun weekdayLabel(date: String): String = WEEKDAY_LABEL.getValue(weekdayOf(date))

/** Today on this phone, as the web's `dayjs().format('YYYY-MM-DD')`. */
fun todayDate(): String {
    val c = Calendar.getInstance()
    return String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

/** A Material date picker's UTC midnight millis to a calendar date, and back. */
fun dateOfUtcMillis(millis: Long): String = dateOfEpochDay(Math.floorDiv(millis, 86_400_000L))

fun utcMillisOf(date: String): Long = epochDay(date) * 86_400_000L

/**
 * The web's formatDateTime: an ISO instant from the server ("2026-10-24T03:15:00.000Z") as "dd/MM/yyyy HH:mm" in
 * the phone's time zone ("dd/MM/yyyy HH:mm:ss" [withSeconds]); "" when missing or unreadable.
 */
fun formatDateTime(iso: String?, zone: java.util.TimeZone = java.util.TimeZone.getDefault(), withSeconds: Boolean = false): String {
    if (iso.isNullOrBlank()) return ""
    val parsed = ISO_PATTERNS.firstNotNullOfOrNull { pattern ->
        runCatching { java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply { isLenient = false }.parse(iso) }.getOrNull()
    } ?: return ""
    return java.text.SimpleDateFormat(if (withSeconds) "dd/MM/yyyy HH:mm:ss" else "dd/MM/yyyy HH:mm", java.util.Locale.US)
        .apply { timeZone = zone }.format(parsed)
}

private val ISO_PATTERNS = listOf("yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mm:ssX", "yyyy-MM-dd'T'HH:mmX")
