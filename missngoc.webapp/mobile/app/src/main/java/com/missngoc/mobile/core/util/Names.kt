package com.missngoc.mobile.core.util

/** First letter of the family name and of the given name, as the web's AppHeader: "Nguyễn Tấn Khánh" → "NK". */
fun initialsOf(fullName: String): String {
    val words = fullName.split(' ').filter { it.isNotBlank() }
    val letters = if (words.size > 1) {
        words.first().take(1) + words.last().take(1)
    } else {
        (words.firstOrNull() ?: "?").take(1)
    }
    return letters.uppercase()
}
