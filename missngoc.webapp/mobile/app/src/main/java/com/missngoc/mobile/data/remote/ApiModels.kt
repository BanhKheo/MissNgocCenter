package com.missngoc.mobile.data.remote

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

data class ClassDto(
    val id: String,
    val name: String,
    val level: String?,
    val status: String,
    val studentCount: Int,
    val examCount: Int,
)

data class ExamDto(
    val id: String,
    val title: String,
    val examDate: String,
    val gradingMode: String, // AI or MANUAL
    val questionCount: Int,
    val maxScore: Double,
    val status: String,
)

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
)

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
