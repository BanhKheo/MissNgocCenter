package com.missngoc.mobile.util

import java.util.Locale

/** "2026-10-16T00:00:00.000Z" → "16/10/2026" */
fun formatDate(iso: String): String {
    val parts = iso.take(10).split("-")
    return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else iso
}

/** 8.50 → "8.5", 10.0 → "10" */
fun formatScore(score: Double): String =
    String.format(Locale.US, "%.2f", score).trimEnd('0').trimEnd('.')
