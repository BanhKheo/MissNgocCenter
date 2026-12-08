package com.missngoc.mobile.feature.feedback

import androidx.annotation.StringRes
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.FeedbackReplyDto

// Góp ý & báo lỗi (web: FeedbackPage.tsx, FeedbackDrawer.tsx, FeedbackFormModal.tsx, statusColor.ts, api/types.ts)

/** The web's FEEDBACK_TYPE_LABEL, in its order. */
val FEEDBACK_TYPE_LABEL: Map<String, String> = linkedMapOf("BUG" to "Báo lỗi", "SUGGESTION" to "Đề xuất")

/** The web's FEEDBACK_STATUS_LABEL, in its order. */
val FEEDBACK_STATUS_LABEL: Map<String, String> = linkedMapOf(
    "NEW" to "Mới gửi",
    "IN_PROGRESS" to "Đang xử lý",
    "DONE" to "Đã xong",
    "REJECTED" to "Không xử lý",
)

/** statusColor.ts: NEW default, IN_PROGRESS blue, DONE green, REJECTED red. */
fun feedbackStatusTone(status: String): TagTone = when (status) {
    "IN_PROGRESS" -> TagTone.Blue
    "DONE" -> TagTone.Green
    "REJECTED" -> TagTone.Red
    else -> TagTone.Neutral
}

fun feedbackTypeLabel(type: String): String = FEEDBACK_TYPE_LABEL[type] ?: type

fun feedbackStatusLabel(status: String): String = FEEDBACK_STATUS_LABEL[status] ?: status

object FeedbackLimits {
    const val TITLE_MIN = 3
    const val TITLE_MAX = 200
    const val CONTENT_MIN = 5
    const val CONTENT_MAX = 5000
    const val REPLY_MAX = 5000
    const val MAX_IMAGES = 5
    const val PAGE_SIZE = 20
}

/** "Tiêu đề": required, at least 3 characters (the field stops at 200). */
@StringRes
fun feedbackTitleError(title: String): Int? = when {
    title.isBlank() -> R.string.fb_title_required
    title.trim().length < FeedbackLimits.TITLE_MIN -> R.string.fb_title_short
    else -> null
}

/** "Nội dung": required, at least 5 characters (the field stops at 5,000). */
@StringRes
fun feedbackContentError(content: String): Int? = when {
    content.isBlank() -> R.string.fb_content_required
    content.trim().length < FeedbackLimits.CONTENT_MIN -> R.string.fb_content_short
    else -> null
}

/**
 * After sending: photos go one by one after the feedback, and a failed photo does not lose the feedback. [reason]
 * is the server's message for the first failed photo (for example over 15 MB); the phone does not check sizes.
 */
fun feedbackSentMessage(failedPhotos: Int, reason: String? = null): UiText = when {
    failedPhotos == 0 -> UiText.Res(R.string.fb_sent)
    reason.isNullOrBlank() -> UiText.Res(R.string.fb_sent_photos_failed, listOf(failedPhotos))
    else -> UiText.Res(R.string.fb_sent_photos_failed_reason, listOf(failedPhotos, reason))
}

/** A reply not written by the feedback's author is from an admin: tag "Quản trị". */
fun isAdminReply(reply: FeedbackReplyDto): Boolean = !reply.fromAuthor

/** Empty list: "Bạn chưa gửi góp ý nào" on Góp ý của tôi, "Chưa có góp ý nào" on Cả trung tâm. */
@StringRes
fun feedbackEmptyText(scope: FeedbackScope): Int = if (scope == FeedbackScope.Mine) R.string.fb_empty_mine else R.string.fb_empty_all

enum class FeedbackScope(val code: String) { Mine("mine"), All("all") }
