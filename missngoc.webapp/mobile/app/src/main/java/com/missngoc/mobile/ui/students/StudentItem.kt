package com.missngoc.mobile.ui.students

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.missngoc.mobile.R

/** One row of the student list: the student, their status on the server, and photos still on the phone. */
data class StudentItem(
    val studentId: String,
    val studentCode: String,
    val fullName: String,
    val serverStatus: String?, // null when offline
    val score: Double?,
    val imageCount: Int,
    val waitingUploads: Int = 0,
    val failedUploads: Int = 0,
)

@StringRes
fun statusLabel(status: String?): Int = when (status) {
    "NO_IMAGE" -> R.string.status_no_image
    "UPLOADED" -> R.string.status_uploaded
    "QUEUED" -> R.string.status_queued
    "PROCESSING" -> R.string.status_processing
    "NEEDS_REVIEW" -> R.string.status_needs_review
    "GRADED" -> R.string.status_graded
    "FAILED" -> R.string.status_failed
    "ABSENT" -> R.string.status_absent
    else -> R.string.status_unknown
}

@ColorRes
fun statusColor(status: String?): Int = when (status) {
    "GRADED" -> R.color.status_ok
    "NEEDS_REVIEW", "QUEUED", "PROCESSING", "UPLOADED" -> R.color.status_warn
    "FAILED" -> R.color.status_error
    else -> R.color.status_neutral
}
