package com.missngoc.mobile.core.util

/** 1 = thứ 2 … 7 = chủ nhật, as packages/core/src/schedule.ts. */
val WEEKDAY_LABEL = mapOf(1 to "T2", 2 to "T3", 3 to "T4", 4 to "T5", 5 to "T6", 6 to "T7", 7 to "CN")

/** Days next to each other join with a hyphen, the others with " + ": [6, 7] → "T7-CN", [2, 4] → "T3 + T5". */
private fun formatDays(days: List<Int>): String {
    val sorted = days.distinct().filter { it in 1..7 }.sorted()
    val groups = mutableListOf<MutableList<Int>>()
    for (d in sorted) {
        val last = groups.lastOrNull()
        if (last != null && d == last.last() + 1) last.add(d) else groups.add(mutableListOf(d))
    }
    return groups.joinToString(" + ") { g ->
        if (g.size == 1) WEEKDAY_LABEL.getValue(g[0]) else "${WEEKDAY_LABEL.getValue(g.first())}-${WEEKDAY_LABEL.getValue(g.last())}"
    }
}

/** "T3 + T5 (18h00-19h30)"; empty when the class has no schedule. */
fun formatSchedule(days: List<Int>?, start: String? = null, end: String? = null): String {
    if (days.isNullOrEmpty()) return ""
    val d = formatDays(days)
    return if (!start.isNullOrEmpty() && !end.isNullOrEmpty()) "$d (${start.replace(':', 'h')}-${end.replace(':', 'h')})" else d
}
