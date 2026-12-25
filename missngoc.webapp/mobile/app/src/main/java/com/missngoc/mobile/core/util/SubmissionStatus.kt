package com.missngoc.mobile.core.util

/** Paper statuses from the API (packages/core/src/domain.ts), in the web's order. */
object SubmissionStatus {
    const val NO_IMAGE = "NO_IMAGE"
    const val UPLOADED = "UPLOADED"
    const val QUEUED = "QUEUED"
    const val PROCESSING = "PROCESSING"
    const val NEEDS_REVIEW = "NEEDS_REVIEW"
    const val GRADED = "GRADED"
    const val FAILED = "FAILED"
    const val ABSENT = "ABSENT"

    /** App only: offline, the paper's status is not known yet. */
    const val UNKNOWN = "UNKNOWN"

    val ALL = listOf(NO_IMAGE, UPLOADED, QUEUED, PROCESSING, NEEDS_REVIEW, GRADED, FAILED, ABSENT)
}
