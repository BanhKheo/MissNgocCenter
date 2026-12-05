package com.missngoc.mobile.core.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A screen to open from outside the screen that asks: a notification, or another tab. */
sealed interface AppLink {
    /** Bài kiểm tra → Bài làm: `missngoc://app/exams/{id}`. */
    data class Exam(val id: String) : AppLink

    /** Chụp bài for that exam: `missngoc://app/capture?examId={id}`. */
    data class Capture(val examId: String) : AppLink
}

/** The two links of the notifications (README, Screens and navigation). Anything else is ignored. */
fun parseAppLink(link: String?): AppLink? {
    if (link == null || !link.startsWith(PREFIX)) return null
    val rest = link.removePrefix(PREFIX)
    val path = rest.substringBefore('?')
    val query = rest.substringAfter('?', "")
    return when {
        path.startsWith("exams/") -> path.removePrefix("exams/").trimEnd('/').takeIf { it.isNotEmpty() && '/' !in it }?.let(AppLink::Exam)
        path == "capture" -> query.split('&')
            .firstOrNull { it.startsWith("examId=") }
            ?.removePrefix("examId=")
            ?.takeIf { it.isNotEmpty() }
            ?.let(AppLink::Capture)
        else -> null
    }
}

private const val PREFIX = "missngoc://app/"

/**
 * Links waiting to be opened. A notification tapped before sign-in waits here until the shell is ready; "Tải cả xấp
 * ảnh" leaves the exam for Chụp bài, which picks it up when it shows.
 */
class AppLinks {
    private val _pending = MutableStateFlow<AppLink?>(null)
    val pending: StateFlow<AppLink?> = _pending.asStateFlow()

    private val _captureExam = MutableStateFlow<String?>(null)

    /** The exam Chụp bài should open, as the web's `/capture?examId=`. */
    val captureExam: StateFlow<String?> = _captureExam.asStateFlow()

    private val _captureStudent = MutableStateFlow<String?>(null)

    /** With [captureExam]: the student to photograph at once (Bài làm → row menu → Chụp bài). */
    val captureStudent: StateFlow<String?> = _captureStudent.asStateFlow()

    fun open(link: AppLink) {
        _pending.value = link
    }

    fun handled() {
        _pending.value = null
    }

    fun requestCapture(examId: String, studentId: String? = null) {
        _captureStudent.value = studentId
        _captureExam.value = examId
    }

    fun captureHandled() {
        _captureExam.value = null
    }

    /** The student of the last request, once: Chụp bài opens them after choosing the exam. */
    fun takeCaptureStudent(): String? = _captureStudent.value.also { _captureStudent.value = null }
}
