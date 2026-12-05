package com.missngoc.mobile.feature.exams

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.util.Rating
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.remote.ExamDto

/** Answer key state of an exam, as the web's keyStatus.tsx. */
enum class KeyState { Manual, Missing, Incomplete, Versions, Ready }

fun keyState(exam: ExamDto): KeyState = when {
    exam.isManual -> KeyState.Manual
    exam.answerKeys.isEmpty() -> KeyState.Missing
    exam.answerKeys.any { !it.complete } -> KeyState.Incomplete
    exam.answerKeys.size > 1 -> KeyState.Versions
    else -> KeyState.Ready
}

@Composable
fun KeyStatusTag(exam: ExamDto) {
    when (keyState(exam)) {
        KeyState.Manual -> StatusTag(stringResource(R.string.manual_exam), TagTone.Purple)
        KeyState.Missing -> StatusTag(stringResource(R.string.key_missing), TagTone.Red)
        KeyState.Incomplete -> StatusTag(stringResource(R.string.key_incomplete), TagTone.Orange)
        KeyState.Versions -> StatusTag(stringResource(R.string.key_versions, exam.answerKeys.size), TagTone.Green)
        KeyState.Ready -> StatusTag(stringResource(R.string.key_ready), TagTone.Green)
    }
}

@Composable
fun ExamStatusTag(exam: ExamDto) {
    if (exam.isOpen) StatusTag(stringResource(R.string.exam_open), TagTone.Cyan)
    else StatusTag(stringResource(R.string.exam_archived), TagTone.Neutral)
}

/** "Đã chấm x/y" of the exam list: graded over students not absent, as the web. */
fun listGraded(exam: ExamDto): Pair<Int, Int> =
    exam.count(SubmissionStatus.GRADED) to (exam.total - exam.count(SubmissionStatus.ABSENT))

@Composable
fun ratingLabel(rating: Rating): String = stringResource(
    when (rating) {
        Rating.Gioi -> R.string.rating_gioi
        Rating.Kha -> R.string.rating_kha
        Rating.TrungBinh -> R.string.rating_trung_binh
        Rating.Yeu -> R.string.rating_yeu
    }
)
