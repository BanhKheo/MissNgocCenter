package com.missngoc.mobile.data.remote

import com.squareup.moshi.Json

/** Every JSON response is wrapped as { status, data, timestamp, path } by the API's ResponseInterceptor. */
data class ApiResponse<T>(val status: Int, val data: T?)

fun <T> ApiResponse<T>.requireData(): T = data ?: throw IllegalStateException("Máy chủ không trả dữ liệu")

data class Paged<T>(val items: List<T>, val total: Int, val page: Int, val pageSize: Int)

data class LoginRequest(val username: String, val password: String)

data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

data class LoginResult(val accessToken: String, val user: AuthUser)

data class AuthUser(
    val id: String,
    val username: String,
    val fullName: String,
    val role: String,
    val permissions: List<String>,
    val mustChangePassword: Boolean,
)

/** A class (GET classes). Fields after [examCount] were added in phase 2 and are optional for old test fixtures. */
data class ClassDto(
    val id: String,
    val name: String,
    val level: String?,
    val status: String, // ACTIVE or ARCHIVED
    val studentCount: Int,
    val examCount: Int,
    val code: String? = null,
    /** 1 = thứ 2 … 7 = chủ nhật */
    val scheduleDays: List<Int> = emptyList(),
    val scheduleStart: String? = null,
    val scheduleEnd: String? = null,
    val teacher: PersonRef? = null,
    val startDate: String? = null,
    val endDate: String? = null,
)

data class PersonRef(val id: String, val fullName: String)

/** `classes/options`, `iam/users/options`: id and display name. */
data class OptionDto(val id: String, val label: String)

/** An exam (GET exams, GET exams/:id), as the web's ExamRow. */
data class ExamDto(
    val id: String,
    val title: String,
    val examDate: String,
    val gradingMode: String, // AI or MANUAL
    val questionCount: Int,
    val maxScore: Double,
    val status: String, // OPEN or ARCHIVED
    @Json(name = "class") val classRef: ClassRef? = null,
    val category: CategoryRef? = null,
    val effectiveWeight: Double = 1.0,
    val session: SessionRef? = null,
    val answerKeys: List<AnswerKeySummary> = emptyList(),
    /** Papers by status (SubmissionStatus → count) plus "total". */
    val counts: Map<String, Int> = emptyMap(),
)

data class ClassRef(val id: String, val name: String)

data class CategoryRef(val id: String, val name: String, val weight: Double)

data class SessionRef(val id: String, val date: String)

data class AnswerKeySummary(val versionCode: String, val itemCount: Int, val complete: Boolean)

/** One student of the exam's class with the state of their submission (GET exams/:id/submissions). */
data class SubmissionRowDto(
    val studentId: String,
    val studentCode: String,
    val fullName: String,
    val inClass: Boolean,
    val submissionId: String?,
    val status: String,
    val imageCount: Int,
    val versionCode: String?,
    val score: Double?,
    val correctCount: Int?,
    val uncertainCount: Int,
    val nameMismatch: Boolean,
    val lastError: String?,
    /** Username of the person who reviewed answers of this paper. */
    val reviewedBy: String? = null,
    /** Attendance code at the session linked to the exam; null if none. */
    val attendance: String? = null,
)

/** GET submissions/:id, as the web's SubmissionDetail. Fields after [images] are optional for old test fixtures. */
data class SubmissionDetailDto(
    val id: String,
    val status: String,
    val version: Int,
    val images: List<SubmissionImage> = emptyList(),
    val versionCode: String? = null,
    val studentNameRead: String? = null,
    val nameMismatch: Boolean = false,
    val lastError: String? = null,
    val student: StudentRef? = null,
    val exam: SubmissionExam? = null,
    val answers: List<AnswerDto> = emptyList(),
    val result: SubmissionResult? = null,
)

data class StudentRef(val id: String, val studentCode: String, val fullName: String)

data class SubmissionExam(
    val id: String,
    val title: String,
    val questionCount: Int,
    /** Choice letters, e.g. "ABCD". */
    val options: String,
    val maxScore: Double,
    val className: String,
    val versionCodes: List<String> = emptyList(),
)

/** One question of a paper. [kind]: "choice" or "text"; [status]: clear, blank, multiple, unclear. */
data class AnswerDto(
    val q: Int,
    val kind: String = "choice",
    val detectedChoice: String?,
    val status: String,
    val finalChoice: String?,
    val isCorrect: Boolean?,
    /** Accepted answers for the paper's version code; null while the code is unknown. */
    val correct: List<String>?,
    val reviewed: Boolean,
    val needsReview: Boolean,
)

data class SubmissionResult(val score: Double, val correctCount: Int)

data class VersionCodeRequest(val versionCode: String)

data class SubmissionImage(val id: String, val pageNo: Int, val uploadedAt: String)

data class AbsentRequest(val absent: Boolean)

data class MoveImageRequest(val studentId: String)

data class GradingRunRequest(val regrade: Boolean)

data class GradingRunDto(
    val id: String,
    val examId: String,
    val regrade: Boolean,
    val createdAt: String,
    val total: Int,
    val done: Int,
    val finished: Boolean,
    val counts: Map<String, Int>,
)
