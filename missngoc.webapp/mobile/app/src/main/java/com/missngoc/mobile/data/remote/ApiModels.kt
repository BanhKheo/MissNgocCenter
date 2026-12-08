package com.missngoc.mobile.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Json

/** Every JSON response is wrapped as { status, data, timestamp, path } by the API's ResponseInterceptor. */
@JsonClass(generateAdapter = true)
data class ApiResponse<T>(val status: Int, val data: T?)

fun <T> ApiResponse<T>.requireData(): T = data ?: throw IllegalStateException("Máy chủ không trả dữ liệu")

@JsonClass(generateAdapter = true)
data class Paged<T>(val items: List<T>, val total: Int, val page: Int, val pageSize: Int)

@JsonClass(generateAdapter = true)
data class LoginRequest(val username: String, val password: String)

@JsonClass(generateAdapter = true)
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

@JsonClass(generateAdapter = true)
data class LoginResult(val accessToken: String, val user: AuthUser)

@JsonClass(generateAdapter = true)
data class AuthUser(
    val id: String,
    val username: String,
    val fullName: String,
    val role: String,
    val permissions: List<String>,
    val mustChangePassword: Boolean,
)

/** A class (GET classes). Fields after [examCount] were added in phase 2 and are optional for old test fixtures. */
@JsonClass(generateAdapter = true)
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

@JsonClass(generateAdapter = true)
data class PersonRef(val id: String, val fullName: String)

/** `classes/options`, `iam/users/options`: id and display name. */
@JsonClass(generateAdapter = true)
data class OptionDto(val id: String, val label: String)

/** An exam (GET exams, GET exams/:id), as the web's ExamRow. */
@JsonClass(generateAdapter = true)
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
    /** Choice letters of an AI exam: "ABCD" or "ABCDE". */
    val options: String? = null,
    /** The parts of an exam entered with "Soạn đáp án bằng AI"; null for others. */
    val structure: List<ExamPart>? = null,
    /** How the paper is laid out, for the AI (ExamDSL's `layout`). */
    val layoutHint: String? = null,
)

/**
 * One part of the paper (web: ExamPart): [from]–[to] are the numbers printed on the paper, [firstQ]–[lastQ] the
 * system's question numbers.
 */
@JsonClass(generateAdapter = true)
data class ExamPart(
    val name: String,
    val kind: String = "choice",
    val from: Int,
    val to: Int,
    val points: Double = 0.0,
    val readAt: String = "",
    val ignoreAccents: Boolean = false,
    val boxWins: Boolean = false,
    val firstQ: Int,
    val lastQ: Int,
)

@JsonClass(generateAdapter = true)
data class ClassRef(val id: String, val name: String)

@JsonClass(generateAdapter = true)
data class CategoryRef(val id: String, val name: String, val weight: Double)

@JsonClass(generateAdapter = true)
data class SessionRef(val id: String, val date: String)

@JsonClass(generateAdapter = true)
data class AnswerKeySummary(val versionCode: String, val itemCount: Int, val complete: Boolean)

/** One student of the exam's class with the state of their submission (GET exams/:id/submissions). */
@JsonClass(generateAdapter = true)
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
@JsonClass(generateAdapter = true)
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

@JsonClass(generateAdapter = true)
data class StudentRef(val id: String, val studentCode: String, val fullName: String)

@JsonClass(generateAdapter = true)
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
@JsonClass(generateAdapter = true)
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

@JsonClass(generateAdapter = true)
data class SubmissionResult(val score: Double, val correctCount: Int)

@JsonClass(generateAdapter = true)
data class VersionCodeRequest(val versionCode: String)

@JsonClass(generateAdapter = true)
data class SubmissionImage(val id: String, val pageNo: Int, val uploadedAt: String)

@JsonClass(generateAdapter = true)
data class AbsentRequest(val absent: Boolean)

@JsonClass(generateAdapter = true)
data class MoveImageRequest(val studentId: String)

@JsonClass(generateAdapter = true)
data class GradingRunRequest(val regrade: Boolean)

@JsonClass(generateAdapter = true)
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

// ───── Phase 4: classes, students, sessions, attendance, exam forms ─────

/** A student of a class (GET classes/:id/students?includeLeft=true), as the web's StudentRow. */
@JsonClass(generateAdapter = true)
data class StudentDto(
    val id: String,
    val studentCode: String,
    val fullName: String,
    val dob: String? = null,
    val parentPhone: String? = null,
    val joinedAt: String? = null,
    /** Set when the student left the class or moved to another one. */
    val leftAt: String? = null,
)

/** A session of a class (GET classes/:id/sessions), as the web's SessionRow. */
@JsonClass(generateAdapter = true)
data class SessionDto(
    val id: String,
    val date: String,
    val note: String? = null,
    /** Number of the session in the whole course, from 1. */
    val number: Int,
    val attendanceCount: Int = 0,
    val exams: List<SessionExamRef> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SessionExamRef(val id: String, val title: String)

/** GET class-sessions/:id, as the web's SessionDetail. */
@JsonClass(generateAdapter = true)
data class SessionDetailDto(
    val id: String,
    val classId: String,
    val className: String,
    val date: String,
    val note: String? = null,
    val number: Int,
    val total: Int = 0,
    val exams: List<SessionExam> = emptyList(),
    val students: List<SessionStudent> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SessionExam(val id: String, val title: String, val maxScore: Double, val gradingMode: String = "AI")

@JsonClass(generateAdapter = true)
data class SessionStudent(
    val studentId: String,
    val studentCode: String,
    val fullName: String,
    val status: String? = null,
    val homework: String? = null,
    /** By exam id. */
    val scores: Map<String, ScoreCell> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class ScoreCell(val status: String, val score: Double? = null)

/** POST classes/:id/sessions/generate. */
@JsonClass(generateAdapter = true)
data class GenerateResult(val created: Int, val removed: Int)

/** Loại bài (GET assessment-categories). The header colors and [examCount] are for Sổ điểm và hệ số. */
@JsonClass(generateAdapter = true)
data class CategoryDto(
    val id: String,
    val name: String,
    val weight: Double,
    val sortOrder: Int = 0,
    val headerFill: String? = null,
    val headerFont: String? = null,
    val examCount: Int = 0,
)

/** Colors of a gradebook header ("#RRGGBB"). */
@JsonClass(generateAdapter = true)
data class HeaderColors(val fill: String = "#FFFFFF", val font: String = "#000000")

/**
 * GET / PUT gradebook-template (web: GradebookTemplate). Buổi học uses only the codes; Sổ điểm và hệ số edits it all
 * and sends it back whole.
 */
@JsonClass(generateAdapter = true)
data class GradebookTemplateDto(
    val title: String = "",
    val header: HeaderColors = HeaderColors(),
    val sessionHeader: HeaderColors = HeaderColors(),
    val homeworkHeader: HeaderColors = HeaderColors(),
    val scoreHeader: HeaderColors = HeaderColors(),
    val scoreColumnFill: String = "#FFFFFF",
    val lowScore: LowScoreDto = LowScoreDto(),
    val highlightLowAverage: Boolean = false,
    val averageDecimals: Int = 1,
    val showStudentCode: Boolean = false,
    val attendanceCodes: List<AttendanceCode> = emptyList(),
    val homeworkCodes: List<HomeworkCode> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AttendanceCode(val code: String, val label: String, val present: Boolean = false, val fill: String? = null, val font: String? = null)

@JsonClass(generateAdapter = true)
data class HomeworkCode(val code: String, val label: String, val fill: String? = null, val font: String? = null)

// ───── Phase 5: Sổ điểm, Bảng điểm, Thống kê câu sai ─────

/** Colors of a cell or header, from the server's templates ("#RRGGBB"). */
@JsonClass(generateAdapter = true)
data class CellStyleDto(val fill: String? = null, val font: String? = null, val bold: Boolean = false)

/**
 * A column of GET classes/:id/gradebook. [kind]: stt, studentCode, fullName, average, rank, attendance, homework,
 * score, total. Sessions carry [sessionId]; exams carry [examId], [gradingMode], [maxScore] and [weight].
 */
@JsonClass(generateAdapter = true)
data class GbColumnDto(
    val key: String,
    val kind: String,
    val title: String,
    val subtitle: String? = null,
    val width: Int = 10,
    val header: CellStyleDto? = null,
    val sessionId: String? = null,
    val examId: String? = null,
    val gradingMode: String? = null,
    val maxScore: Double? = null,
    val weight: Double? = null,
)

/** [value] is a code or name (String), a number (Double), or null. [pending]: an AI score still to review. */
@JsonClass(generateAdapter = true)
data class GbCellDto(
    val value: Any? = null,
    val style: CellStyleDto? = null,
    val submissionId: String? = null,
    val pending: Boolean = false,
)

/** [inClass] is false for students who left or moved: shown, never editable. */
@JsonClass(generateAdapter = true)
data class GbRowDto(val key: String, val studentId: String, val inClass: Boolean = true, val cells: Map<String, GbCellDto> = emptyMap())

@JsonClass(generateAdapter = true)
data class LowScoreDto(val below: Double = 5.0, val fill: String? = null, val font: String? = null)

/** GET classes/:id/gradebook?from&to: columns, cells, colors, averages and ranks, all decided by the server. */
@JsonClass(generateAdapter = true)
data class GradebookDto(
    val title: String,
    val subtitle: String = "",
    val columns: List<GbColumnDto> = emptyList(),
    val rows: List<GbRowDto> = emptyList(),
    val attendanceCodes: List<AttendanceCode> = emptyList(),
    val homeworkCodes: List<HomeworkCode> = emptyList(),
    val lowScore: LowScoreDto = LowScoreDto(),
)

@JsonClass(generateAdapter = true)
data class ReportColumnDto(val key: String, val title: String, val width: Int = 10, val question: Int? = null)

@JsonClass(generateAdapter = true)
data class ReportCellDto(val value: Any? = null, val style: CellStyleDto? = null)

@JsonClass(generateAdapter = true)
data class ReportRowDto(
    val key: String,
    val studentId: String,
    val submissionId: String? = null,
    val status: String,
    /** The row's color (a paper still to review is yellow). */
    val style: CellStyleDto? = null,
    val cells: Map<String, ReportCellDto> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class ReportSummaryDto(
    val total: Int = 0,
    val graded: Int = 0,
    val needsReview: Int = 0,
    val absent: Int = 0,
    val average: Double? = null,
    val max: Double? = null,
    val min: Double? = null,
)

/** GET exams/:id/report: the same grid the Excel file is drawn from. */
@JsonClass(generateAdapter = true)
data class ReportDto(
    val title: String,
    val subtitle: String = "",
    val header: CellStyleDto? = null,
    val columns: List<ReportColumnDto> = emptyList(),
    val rows: List<ReportRowDto> = emptyList(),
    val maxScore: Double = 10.0,
    val summary: ReportSummaryDto = ReportSummaryDto(),
)

@JsonClass(generateAdapter = true)
data class TopWrongDto(val choice: String, val count: Int)

@JsonClass(generateAdapter = true)
data class QuestionStatDto(
    val q: Int,
    val kind: String = "choice",
    val correct: List<String> = emptyList(),
    val answered: Int = 0,
    /** Null when nobody answered. */
    val correctRate: Double? = null,
    val topWrong: TopWrongDto? = null,
)

/** GET exams/:id/stats: one entry per version code; graded papers only. */
@JsonClass(generateAdapter = true)
data class QuestionStatsVersionDto(val versionCode: String = "", val submissions: Int = 0, val questions: List<QuestionStatDto> = emptyList())

// ───── Phase 6: Đáp án, Nhập từ Excel, Soạn đáp án bằng AI ─────

/** One question of an answer key: kind "choice" (letters) or "text" (accepted spellings). */
@JsonClass(generateAdapter = true)
data class AnswerKeyItemDto(val q: Int, val kind: String = "choice", val correct: List<String> = emptyList(), val points: Double? = null)

/** GET exams/:id/answer-keys: one entry per version code; "" is "Mã đề chung". */
@JsonClass(generateAdapter = true)
data class AnswerKeyGridDto(val versionCode: String = "", val items: List<AnswerKeyItemDto> = emptyList())

/** PUT exams/:id/answer-keys/:code and POST …/ai-answer/apply. */
@JsonClass(generateAdapter = true)
data class KeySaveResult(val rescored: Int = 0, val needRegrade: Int = 0, val warnings: List<String> = emptyList())

/** GET import-specs/:type: the columns, rules and chatbot prompt of an Excel import. */
@JsonClass(generateAdapter = true)
data class ImportSpecDto(
    val type: String = "",
    val title: String = "",
    val columns: List<ImportColumnDto> = emptyList(),
    val rules: List<String> = emptyList(),
    val prompt: String = "",
    val privacyNote: String? = null,
    val maxRows: Int = 0,
)

@JsonClass(generateAdapter = true)
data class ImportColumnDto(val header: String, val required: Boolean = false, val format: String = "", val examples: List<String?> = emptyList())

@JsonClass(generateAdapter = true)
data class ImportErrorDto(val column: String = "", val message: String = "")

@JsonClass(generateAdapter = true)
data class ImportRowDto(
    val rowNumber: Int,
    val values: Map<String, String?> = emptyMap(),
    val errors: List<ImportErrorDto> = emptyList(),
    /** "create" or "update". */
    val action: String? = null,
)

@JsonClass(generateAdapter = true)
data class ImportSummaryDto(val total: Int = 0, val valid: Int = 0, val invalid: Int = 0, val create: Int = 0, val update: Int = 0)

/** The preview of an import (dryRun) or its result. [extra]: the answer keys read from the file, for answer keys. */
@JsonClass(generateAdapter = true)
data class ImportPreviewDto(
    val type: String = "",
    val headers: List<String> = emptyList(),
    val rows: List<ImportRowDto> = emptyList(),
    val fileErrors: List<String> = emptyList(),
    val summary: ImportSummaryDto = ImportSummaryDto(),
    val canSave: Boolean = false,
    val saved: Boolean = false,
    val extra: List<AnswerKeyGridDto>? = null,
)

@JsonClass(generateAdapter = true)
data class PromptDto(val prompt: String = "")

@JsonClass(generateAdapter = true)
data class AiInfoDto(val title: String? = null, val maxScore: Double = 0.0, val pages: Int = 1, val sheetType: String = "", val options: String = "")

@JsonClass(generateAdapter = true)
data class AiResultDto(
    val info: AiInfoDto = AiInfoDto(),
    val parts: List<ExamPart> = emptyList(),
    val questionCount: Int = 0,
    val keys: List<AnswerKeyGridDto> = emptyList(),
    val layoutHint: String = "",
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)

/** POST exams/:id/ai-answer/parse. [tables] go back unchanged to …/apply. */
@JsonClass(generateAdapter = true)
data class AiPreviewDto(val tables: Map<String, Any?> = emptyMap(), val result: AiResultDto = AiResultDto())

// ───── Phase 7: Góp ý, Trợ lý AI, Quản lý nhân sự, Vai trò và quyền ─────

/** One row of GET feedback, as the web's FeedbackRow. [unread]: an admin replied and the author has not looked yet. */
@JsonClass(generateAdapter = true)
data class FeedbackRowDto(
    val id: String,
    val type: String,
    val title: String,
    val content: String = "",
    val status: String,
    val author: PersonRef,
    val imageCount: Int = 0,
    val replyCount: Int = 0,
    val createdAt: String,
    val lastReplyAt: String? = null,
    val unread: Boolean = false,
)

/** GET feedback: a page plus the author's unread count. */
@JsonClass(generateAdapter = true)
data class FeedbackListDto(
    val items: List<FeedbackRowDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val pageSize: Int = 20,
    val unreadCount: Int = 0,
)

@JsonClass(generateAdapter = true)
data class FeedbackImageRef(val id: String)

/** [fromAuthor]: written by the person who sent the feedback; otherwise by an admin ("Quản trị"). */
@JsonClass(generateAdapter = true)
data class FeedbackReplyDto(val id: String, val content: String, val createdAt: String, val author: PersonRef, val fromAuthor: Boolean = false)

/** GET feedback/:id, also what replies and status changes return. Opening it marks it read for the author. */
@JsonClass(generateAdapter = true)
data class FeedbackDetailDto(
    val id: String,
    val type: String,
    val title: String,
    val content: String,
    val status: String,
    val author: PersonRef,
    val createdAt: String,
    val lastReplyAt: String? = null,
    val canReply: Boolean = false,
    val images: List<FeedbackImageRef> = emptyList(),
    val replies: List<FeedbackReplyDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class FeedbackCreateRequest(val type: String, val title: String, val content: String)

@JsonClass(generateAdapter = true)
data class ContentRequest(val content: String)

@JsonClass(generateAdapter = true)
data class StatusRequest(val status: String)

@JsonClass(generateAdapter = true)
data class IdDto(val id: String)

@JsonClass(generateAdapter = true)
data class CountDto(val count: Int = 0)

/** GET assistant/status: the button shows when [enabled]; [paused] once the month's budget is spent. */
@JsonClass(generateAdapter = true)
data class AssistantStatusDto(val enabled: Boolean = false, val paused: Boolean = false, val engine: String? = null)

/** [role]: "user" or "assistant". */
@JsonClass(generateAdapter = true)
data class ChatMessage(val role: String, val content: String)

@JsonClass(generateAdapter = true)
data class ChatRequest(val messages: List<ChatMessage>)

@JsonClass(generateAdapter = true)
data class ChatReplyDto(val reply: String = "", val model: String? = null)

@JsonClass(generateAdapter = true)
data class RoleRef(val id: String, val name: String, val description: String? = null)

/** One row of GET iam/users, as the web's UserRow. [status]: ACTIVE or BANNED. */
@JsonClass(generateAdapter = true)
data class UserRowDto(
    val id: String,
    val username: String,
    val fullName: String,
    val status: String = "ACTIVE",
    val mustChangePassword: Boolean = false,
    val lastLoginAt: String? = null,
    val createdAt: String? = null,
    val role: RoleRef,
)

/** GET iam/roles/options: [label] to show, [name] the role code. */
@JsonClass(generateAdapter = true)
data class RoleOptionDto(val id: String, val label: String, val name: String? = null)

/** One row of GET iam/roles. */
@JsonClass(generateAdapter = true)
data class RoleRowDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val isSystem: Boolean = false,
    val userCount: Int = 0,
    val permissions: List<String> = emptyList(),
)

/** [name] is the code ("SYS.AD"); [isInRole] only in a role's own groups. */
@JsonClass(generateAdapter = true)
data class PermissionItemDto(val id: String, val name: String, val displayName: String = "", val isInRole: Boolean = false)

@JsonClass(generateAdapter = true)
data class PermissionGroupDto(val id: String, val name: String, val permissions: List<PermissionItemDto> = emptyList())

/** GET iam/roles/:id. [editable] is false for ADMIN, which always has every permission. */
@JsonClass(generateAdapter = true)
data class RoleDetailDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val isSystem: Boolean = false,
    val editable: Boolean = true,
    val groups: List<PermissionGroupDto> = emptyList(),
)

// ───── Phase 8: Trợ lý AI (quản trị), Mẫu bảng điểm, Sổ điểm và hệ số ─────

@JsonClass(generateAdapter = true)
data class AiUserUsage(val userId: String? = null, val fullName: String = "", val questions: Int = 0, val calls: Int = 0, val costUsd: Double = 0.0)

@JsonClass(generateAdapter = true)
data class AiFeatureUsage(val feature: String = "", val label: String = "", val calls: Int = 0, val errors: Int = 0, val costUsd: Double = 0.0)

@JsonClass(generateAdapter = true)
data class AiDayUsage(val date: String = "", val calls: Int = 0, val costUsd: Double = 0.0)

/** GET ai/usage?month=YYYY-MM (SYS.AD). [percent] is null without a budget. */
@JsonClass(generateAdapter = true)
data class AiUsageDto(
    val month: String = "",
    val enabled: Boolean = false,
    val budgetUsd: Double = 0.0,
    val spentUsd: Double = 0.0,
    val percent: Int? = null,
    val paused: Boolean = false,
    val calls: Int = 0,
    val chatQuestions: Int = 0,
    val activeUsers: Int = 0,
    val errors: Int = 0,
    val byUser: List<AiUserUsage> = emptyList(),
    val byFeature: List<AiFeatureUsage> = emptyList(),
    val byDay: List<AiDayUsage> = emptyList(),
)

/** GET / PUT ai/settings. The engines are only named, never their keys. */
@JsonClass(generateAdapter = true)
data class AiSettingsDto(
    val enabled: Boolean = false,
    val monthlyBudgetUsd: Double = 0.0,
    val assistantEngine: String = "",
    val gradingEngine: String = "",
)

@JsonClass(generateAdapter = true)
data class AiSettingsRequest(val enabled: Boolean, val monthlyBudgetUsd: Double)

/** POST ai/test. */
@JsonClass(generateAdapter = true)
data class AiTestResultDto(val ok: Boolean = false, val engine: String = "", val model: String? = null, val mock: Boolean = false, val error: String? = null)

@JsonClass(generateAdapter = true)
data class ReportHeader(val fill: String = "#1F4E78", val font: String = "#FFFFFF", val bold: Boolean = true)

/** A cell style of the report template; [font] may be missing (Ô bỏ trống). */
@JsonClass(generateAdapter = true)
data class ReportCellStyle(val fill: String = "#FFFFFF", val font: String? = null)

@JsonClass(generateAdapter = true)
data class ReportRowFill(val fill: String = "#FFF2CC")

@JsonClass(generateAdapter = true)
data class ScoreBand(val min: Double = 0.0, val label: String = "", val fill: String = "#FFFFFF", val font: String = "#000000")

/** GET / PUT report-templates/default (web: ReportTemplateConfig), sent back whole as { config }. */
@JsonClass(generateAdapter = true)
data class ReportTemplateDto(
    val title: String = "",
    val header: ReportHeader = ReportHeader(),
    val columns: List<String> = emptyList(),
    val showPerQuestion: Boolean = true,
    val wrongCell: ReportCellStyle = ReportCellStyle(),
    val blankCell: ReportCellStyle = ReportCellStyle(),
    val needsReviewRow: ReportRowFill = ReportRowFill(),
    val scoreBands: List<ScoreBand> = emptyList(),
    val freezeHeader: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class ReportTemplateRequest(val config: ReportTemplateDto)

@JsonClass(generateAdapter = true)
data class GradebookTemplateRequest(val config: GradebookTemplateDto)
