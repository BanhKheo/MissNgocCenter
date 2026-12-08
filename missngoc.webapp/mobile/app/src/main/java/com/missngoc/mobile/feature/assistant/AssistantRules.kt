package com.missngoc.mobile.feature.assistant

import androidx.annotation.DrawableRes
import com.missngoc.mobile.R
import com.missngoc.mobile.data.remote.ChatMessage
import java.text.BreakIterator
import java.text.Normalizer
import java.util.Locale

// Trợ lý AI (web: AssistantFab.tsx, AssistantWelcome.tsx, TypedText.tsx, utils/greeting.ts)

/** Time to type one character (greeting.ts TYPE_STEP), in ms. */
const val TYPE_STEP_MS = 34L

/** The greeting starts typing when the orb and pills are nearly in place (AssistantWelcome.tsx TYPE_AT), in ms. */
const val TYPE_AT_MS = 1100L

/** The question field stops here, as the web's maxLength. */
const val MAX_QUESTION = 2000

/** The server gets the last 20 messages only. */
const val MAX_SENT_MESSAGES = 20

/** Greeting by the hour, calling the person by their given name (the last word of a Vietnamese full name). */
fun greetingOf(hour: Int, fullName: String?): String {
    val part = when {
        hour < 4 -> "tối"
        hour < 11 -> "sáng"
        hour < 13 -> "trưa"
        hour < 18 -> "chiều"
        else -> "tối"
    }
    val name = fullName?.trim()?.split(Regex("\\s+"))?.lastOrNull()?.takeIf { it.isNotEmpty() }
    return if (name != null) "Chào buổi $part, $name!" else "Chào buổi $part!"
}

/** A short label shown around the orb; the full [question] is what is sent. */
data class Suggestion(val label: String, val question: String, @DrawableRes val icon: Int)

val SUGGESTIONS = listOf(
    Suggestion("Tạo buổi học", "Cách tạo các buổi học theo lịch của lớp?", R.drawable.ic_calendar),
    Suggestion("Chấm bài", "Chấm bài bằng ảnh làm từng bước thế nào?", R.drawable.ic_camera),
    Suggestion("Câu điền từ", "Câu điền từ có nhiều cách viết đúng thì nhập ra sao?", R.drawable.ic_edit),
    Suggestion("Xuất điểm", "Cách xuất bảng điểm ra Excel?", R.drawable.ic_file_excel),
)

/** What goes to `assistant/chat`: the last [MAX_SENT_MESSAGES] messages. */
fun messagesToSend(messages: List<ChatMessage>): List<ChatMessage> = messages.takeLast(MAX_SENT_MESSAGES)

/**
 * The characters TypedText shows one by one: user-perceived characters of the NFC text, so a Vietnamese letter
 * with its marks ("ọ", "ệ") is never typed in pieces.
 */
fun typedChars(text: String): List<String> {
    val normalized = Normalizer.normalize(text, Normalizer.Form.NFC)
    val it = BreakIterator.getCharacterInstance(Locale("vi"))
    it.setText(normalized)
    val out = mutableListOf<String>()
    var start = it.first()
    var end = it.next()
    while (end != BreakIterator.DONE) {
        out += normalized.substring(start, end)
        start = end
        end = it.next()
    }
    return out
}

/** When the question line starts: after the greeting is typed, plus four steps (AssistantWelcome.tsx). */
fun questionDelayMs(greeting: String): Long = TYPE_AT_MS + (greeting.length + 4) * TYPE_STEP_MS
