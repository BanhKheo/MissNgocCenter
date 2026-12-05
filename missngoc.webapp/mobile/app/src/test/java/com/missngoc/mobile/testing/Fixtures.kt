package com.missngoc.mobile.testing

import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.local.entity.UploadStatus
import com.missngoc.mobile.data.remote.AnswerKeySummary
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.SubmissionRowDto

/** A paper row with only what a test cares about. */
fun row(
    id: String,
    name: String = "HS $id",
    status: String = SubmissionStatus.NO_IMAGE,
    images: Int = 0,
    score: Double? = null,
    code: String = id.uppercase(),
) = SubmissionRowDto(
    studentId = id, studentCode = code, fullName = name, inClass = true,
    submissionId = if (images > 0 || score != null) "sub-$id" else null,
    status = status, imageCount = images, versionCode = null, score = score,
    correctCount = null, uncertainCount = 0, nameMismatch = false, lastError = null,
)

fun exam(
    counts: Map<String, Int> = emptyMap(),
    mode: String = "AI",
    status: String = "OPEN",
    keys: List<AnswerKeySummary> = listOf(AnswerKeySummary("A", 40, true)),
) = ExamDto(
    id = "e1", title = "Unit 5 Test", examDate = "2026-10-16T00:00:00.000Z", gradingMode = mode,
    questionCount = 40, maxScore = 10.0, status = status, answerKeys = keys, counts = counts,
)

fun examEntity(id: String, mode: String = "AI", missing: Int = 0, waiting: Int = 0) = ExamEntity(
    id = id, classId = "c1", title = "Bài $id", examDate = "2026-10-16", gradingMode = mode,
    questionCount = 40, status = "OPEN", missingCount = missing, waitingCount = waiting,
)

fun pending(student: String, exam: String = "e1", failed: Boolean = false, id: Int = 0) = PendingUpload(
    _id = id, examId = exam, studentId = student, filePath = "/x/$student.jpg",
    status = if (failed) UploadStatus.FAILED else UploadStatus.PENDING, userId = "u1",
)
