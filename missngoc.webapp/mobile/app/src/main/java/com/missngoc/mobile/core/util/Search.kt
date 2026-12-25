package com.missngoc.mobile.core.util

import java.text.Normalizer

private val MARKS = Regex("\\p{M}+")

/** Without accents and capitals, so names are found without typing marks: "Nguyễn Đức" → "nguyen duc" (web: text.ts). */
fun fold(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(MARKS, "")
        .replace('đ', 'd')
        .replace('Đ', 'd')
        .lowercase()

/** Whether any of [texts] contains [keyword], ignoring accents and case. An empty keyword matches everything. */
fun matches(keyword: String, vararg texts: String?): Boolean {
    val q = fold(keyword.trim())
    return q.isEmpty() || texts.any { it != null && fold(it).contains(q) }
}
