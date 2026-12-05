package com.missngoc.mobile.feature.capture

import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.local.entity.StudentEntity
import com.missngoc.mobile.data.local.entity.UploadStatus
import com.missngoc.mobile.data.remote.SubmissionRowDto

// Rules of Chụp bài, ported from the web's CapturePage.tsx and StudentCapture.tsx.

/** What a photo on the phone means for a student's row: it replaces the server's status (UI-STYLE.md section 10). */
enum class PhoneState { None, Waiting, Refused }

/** Refused needs an action, so it wins over waiting. */
fun phoneState(pending: List<PendingUpload>, examId: String, studentId: String): PhoneState {
    val mine = pending.filter { it.examId == examId && it.studentId == studentId }
    return when {
        mine.isEmpty() -> PhoneState.None
        mine.any { it.status == UploadStatus.FAILED } -> PhoneState.Refused
        else -> PhoneState.Waiting
    }
}

/** A student "has a photo" when it is on the server or still on the phone. */
fun hasImage(row: SubmissionRowDto, pending: List<PendingUpload>, examId: String): Boolean =
    row.imageCount > 0 || pending.any { it.examId == examId && it.studentId == row.studentId }

/**
 * The next student without a photo after [studentId], going round the list once; absent students are skipped.
 * Null when everyone else has one.
 */
fun nextAfter(rows: List<SubmissionRowDto>, studentId: String, hasImage: (SubmissionRowDto) -> Boolean): SubmissionRowDto? {
    if (rows.isEmpty()) return null
    val start = rows.indexOfFirst { it.studentId == studentId }
    for (i in 1..rows.size) {
        val row = rows[Math.floorMod(start + i, rows.size)]
        if (row.studentId != studentId && row.status != SubmissionStatus.ABSENT && !hasImage(row)) return row
    }
    return null
}

/** Exams that take photos: AI-graded only. Manual exams are filled in the gradebook. */
fun capturable(exams: List<ExamEntity>): List<ExamEntity> = exams.filter { it.gradingMode == "AI" }

/** The last exam used for this class; else the first with papers missing or waiting; else the first. */
fun defaultExam(exams: List<ExamEntity>, saved: String?): ExamEntity? =
    exams.firstOrNull { it.id == saved }
        ?: exams.firstOrNull { it.missingCount > 0 || it.waitingCount > 0 }
        ?: exams.firstOrNull()

/** "18/28 đã có ảnh": students not absent, counting photos still on the phone. */
data class CaptureProgress(val done: Int, val present: Int) {
    val complete: Boolean get() = present > 0 && done == present
}

fun captureProgress(rows: List<SubmissionRowDto>, hasImage: (SubmissionRowDto) -> Boolean): CaptureProgress {
    val present = rows.filter { it.status != SubmissionStatus.ABSENT }
    return CaptureProgress(present.count(hasImage), present.size)
}

/** Offline: the saved names, status not known yet ("Chưa rõ"); capturing still works. */
fun offlineRows(students: List<StudentEntity>): List<SubmissionRowDto> = students.map {
    SubmissionRowDto(
        studentId = it.id, studentCode = it.studentCode, fullName = it.fullName, inClass = true,
        submissionId = null, status = SubmissionStatus.UNKNOWN, imageCount = 0, versionCode = null, score = null,
        correctCount = null, uncertainCount = 0, nameMismatch = false, lastError = null,
    )
}

/** The banner over the list: photos waiting, photos refused. */
data class QueueSummary(val waiting: Int, val refused: List<PendingUpload>) {
    val any: Boolean get() = waiting > 0 || refused.isNotEmpty()
}

fun queueSummary(pending: List<PendingUpload>): QueueSummary =
    QueueSummary(
        waiting = pending.count { it.status != UploadStatus.FAILED },
        refused = pending.filter { it.status == UploadStatus.FAILED },
    )

/** Photo buttons are off while the paper is being graded or the student is absent. */
fun photoBusy(status: String): Boolean = status == SubmissionStatus.QUEUED || status == SubmissionStatus.PROCESSING
