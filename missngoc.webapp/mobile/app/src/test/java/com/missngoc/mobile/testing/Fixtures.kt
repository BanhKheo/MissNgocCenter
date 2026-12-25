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

fun answer(
    q: Int,
    kind: String = "choice",
    detected: String? = "A",
    final: String? = detected,
    status: String = "clear",
    isCorrect: Boolean? = true,
    correct: List<String>? = listOf("A"),
    reviewed: Boolean = false,
    needsReview: Boolean = false,
) = com.missngoc.mobile.data.remote.AnswerDto(q, kind, detected, status, final, isCorrect, correct, reviewed, needsReview)

/** A paper in Duyệt bài: [uncertain] questions to review among 10. */
fun detail(
    id: String = "sub-a",
    status: String = SubmissionStatus.NEEDS_REVIEW,
    version: Int = 1,
    name: String = "Nguyễn Văn An",
    codes: List<String> = listOf("A"),
    uncertain: Int = 2,
) = com.missngoc.mobile.data.remote.SubmissionDetailDto(
    id = id, status = status, version = version, versionCode = codes.firstOrNull(),
    student = com.missngoc.mobile.data.remote.StudentRef("st-$id", "HS1", name),
    exam = com.missngoc.mobile.data.remote.SubmissionExam("e1", "Unit 5 Test", 10, "ABCD", 10.0, "Lớp 6A", codes),
    images = listOf(com.missngoc.mobile.data.remote.SubmissionImage("img-$id", 1, "2026-10-16")),
    answers = (1..10).map { q ->
        if (q <= uncertain) answer(q, detected = "B", status = "unclear", isCorrect = false, correct = listOf("C"), needsReview = true)
        else answer(q)
    },
    result = com.missngoc.mobile.data.remote.SubmissionResult(8.0, 8),
)
