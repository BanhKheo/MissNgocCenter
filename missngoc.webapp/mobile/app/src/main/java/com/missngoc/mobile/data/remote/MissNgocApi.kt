package com.missngoc.mobile.data.remote

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/** Endpoints of missngoc.services/api used by the app. Base URL ends with /api/v1/. */
interface MissNgocApi {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): ApiResponse<LoginResult>

    @GET("auth/me") // the profile with today's permissions; also allowed while a password change is pending
    suspend fun me(): ApiResponse<AuthUser>

    @PUT("auth/me/password") // 204, no body
    suspend fun changePassword(@Body body: ChangePasswordRequest): Response<Unit>

    /** Without [status] the server returns active classes only; "ALL" returns both. Null queries are left out. */
    @GET("classes")
    suspend fun classes(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 200,
        @Query("keyword") keyword: String? = null,
        @Query("status") status: String? = null,
        @Query("teacherId") teacherId: String? = null,
        @Query("todayOnly") todayOnly: Boolean? = null,
    ): ApiResponse<Paged<ClassDto>>

    /** Active classes the account may see, by name: the web's class pickers. */
    @GET("classes/options")
    suspend fun classOptions(): ApiResponse<List<OptionDto>>

    @GET("classes/{id}")
    suspend fun classDetail(@Path("id") id: String): ApiResponse<ClassDto>

    /** Teachers for the class filter; CLS.AD or USER.AD only. */
    @GET("iam/users/options")
    suspend fun userOptions(): ApiResponse<List<OptionDto>>

    /** Without [status] the server returns open exams only. Newest exam date first. */
    @GET("exams")
    suspend fun exams(
        @Query("classId") classId: String?,
        @Query("pageSize") pageSize: Int = 200,
        @Query("page") page: Int = 1,
        @Query("keyword") keyword: String? = null,
        @Query("status") status: String? = null,
    ): ApiResponse<Paged<ExamDto>>

    @GET("exams/{id}")
    suspend fun exam(@Path("id") id: String): ApiResponse<ExamDto>

    // ───── Phase 4. Bodies are built with [jsonBody], so a null clears a value instead of being left out. ─────

    @POST("classes")
    suspend fun createClass(@Body body: RequestBody): ApiResponse<ClassDto>

    /** Edit, schedule, archive ({ status }). */
    @PATCH("classes/{id}")
    suspend fun updateClass(@Path("id") id: String, @Body body: RequestBody): ApiResponse<ClassDto>

    /** CLS.AD, EXAM.AD, GRD.USER, RPT.AD, RPT.USER; not ATT.USER. */
    @GET("classes/{classId}/students")
    suspend fun students(@Path("classId") classId: String, @Query("includeLeft") includeLeft: Boolean = true): ApiResponse<List<StudentDto>>

    @POST("classes/{classId}/students")
    suspend fun createStudent(@Path("classId") classId: String, @Body body: RequestBody): ApiResponse<StudentDto>

    @PATCH("students/{id}")
    suspend fun updateStudent(@Path("id") id: String, @Body body: RequestBody): ApiResponse<StudentDto>

    @POST("classes/{classId}/students/{studentId}/transfer") // 204
    suspend fun transferStudent(@Path("classId") classId: String, @Path("studentId") studentId: String, @Body body: RequestBody): Response<Unit>

    @DELETE("classes/{classId}/students/{studentId}") // 204
    suspend fun removeStudent(@Path("classId") classId: String, @Path("studentId") studentId: String): Response<Unit>

    @GET("classes/{id}/sessions")
    suspend fun sessions(@Path("id") classId: String): ApiResponse<List<SessionDto>>

    @GET("class-sessions/{id}")
    suspend fun session(@Path("id") id: String): ApiResponse<SessionDetailDto>

    /** { mode: "create" | "sync" } */
    @POST("classes/{id}/sessions/generate")
    suspend fun generateSessions(@Path("id") classId: String, @Body body: RequestBody): ApiResponse<GenerateResult>

    /** { date: "yyyy-MM-dd", note? } */
    @POST("classes/{id}/sessions")
    suspend fun createSession(@Path("id") classId: String, @Body body: RequestBody): ApiResponse<SessionDto>

    @DELETE("class-sessions/{id}")
    suspend fun deleteSession(@Path("id") id: String): Response<Unit>

    /** { items: [{ studentId, status, homework }] }; null clears a code. */
    @PUT("class-sessions/{id}/attendance")
    suspend fun setAttendance(@Path("id") id: String, @Body body: RequestBody): Response<Unit>

    @POST("exams")
    suspend fun createExam(@Body body: RequestBody): ApiResponse<ExamDto>

    /** Edit, archive ({ status }). */
    @PATCH("exams/{id}")
    suspend fun updateExam(@Path("id") id: String, @Body body: RequestBody): ApiResponse<ExamDto>

    @GET("assessment-categories")
    suspend fun categories(): ApiResponse<List<CategoryDto>>

    @GET("gradebook-template")
    suspend fun gradebookTemplate(): ApiResponse<GradebookTemplateDto>

    // ───── Phase 5: Sổ điểm, Bảng điểm, Thống kê câu sai, Excel ─────

    /** The whole course without dates; a month with from and to ("yyyy-MM-dd"). */
    @GET("classes/{id}/gradebook")
    suspend fun gradebook(@Path("id") classId: String, @Query("from") from: String?, @Query("to") to: String?): ApiResponse<GradebookDto>

    /** The same grid as an .xlsx file; the name is in Content-Disposition. Streamed, never held in memory. */
    @Streaming
    @GET("classes/{id}/gradebook")
    suspend fun gradebookFile(
        @Path("id") classId: String,
        @Query("from") from: String?,
        @Query("to") to: String?,
        @Query("format") format: String = "xlsx",
    ): Response<ResponseBody>

    /** Manual score: { score: number | null, absent? }. */
    @PUT("exams/{examId}/scores/{studentId}")
    suspend fun setScore(@Path("examId") examId: String, @Path("studentId") studentId: String, @Body body: RequestBody): Response<Unit>

    /** RPT.AD, RPT.USER. */
    @GET("exams/{id}/report")
    suspend fun report(@Path("id") examId: String): ApiResponse<ReportDto>

    @Streaming
    @GET("exams/{id}/report")
    suspend fun reportFile(@Path("id") examId: String, @Query("format") format: String = "xlsx"): Response<ResponseBody>

    /** RPT.AD, RPT.USER. */
    @GET("exams/{id}/stats")
    suspend fun stats(@Path("id") examId: String): ApiResponse<List<QuestionStatsVersionDto>>

    // ───── Phase 6: Đáp án, Nhập từ Excel, Soạn đáp án bằng AI ─────

    /** EXAM.AD or GRD.USER. */
    @GET("exams/{id}/answer-keys")
    suspend fun answerKeys(@Path("id") examId: String): ApiResponse<List<AnswerKeyGridDto>>

    /** EXAM.AD. [code]: the version, "_" for "Mã đề chung". Body { items: [{ q, kind, correct, points? }] }. */
    @PUT("exams/{id}/answer-keys/{code}")
    suspend fun putAnswerKey(@Path("id") examId: String, @Path("code") code: String, @Body body: RequestBody): ApiResponse<KeySaveResult>

    @DELETE("exams/{id}/answer-keys/{code}") // 204
    suspend fun deleteAnswerKey(@Path("id") examId: String, @Path("code") code: String): Response<Unit>

    /** CLS.AD or EXAM.AD; [type] is "students" (with classId) or "answer-keys" (with examId). */
    @GET("import-specs/{type}")
    suspend fun importSpec(@Path("type") type: String, @Query("classId") classId: String?, @Query("examId") examId: String?): ApiResponse<ImportSpecDto>

    @Streaming
    @GET("import-specs/{type}/template")
    suspend fun importTemplate(@Path("type") type: String, @Query("classId") classId: String?, @Query("examId") examId: String?): Response<ResponseBody>

    /** dryRun = true only checks the file; false saves it when every row is valid. Part name "file". */
    @Multipart
    @POST("classes/{id}/students/import")
    suspend fun importStudents(@Path("id") classId: String, @Query("dryRun") dryRun: Boolean, @Part file: MultipartBody.Part): ApiResponse<ImportPreviewDto>

    @Multipart
    @POST("exams/{id}/answer-keys/import")
    suspend fun importAnswerKeys(@Path("id") examId: String, @Query("dryRun") dryRun: Boolean, @Part file: MultipartBody.Part): ApiResponse<ImportPreviewDto>

    @GET("exams/{id}/ai-answer/prompt")
    suspend fun aiPrompt(@Path("id") examId: String): ApiResponse<PromptDto>

    @Streaming
    @GET("exams/{id}/ai-answer/template")
    suspend fun aiTemplate(@Path("id") examId: String): Response<ResponseBody>

    /** The .xlsx the AI returned; only a preview, nothing saved. */
    @Multipart
    @POST("exams/{id}/ai-answer/parse")
    suspend fun aiParseFile(@Path("id") examId: String, @Part file: MultipartBody.Part): ApiResponse<AiPreviewDto>

    /** { text }: the tables pasted. */
    @POST("exams/{id}/ai-answer/parse")
    suspend fun aiParseText(@Path("id") examId: String, @Body body: RequestBody): ApiResponse<AiPreviewDto>

    /** { tables } as the preview returned them. */
    @POST("exams/{id}/ai-answer/apply")
    suspend fun aiApply(@Path("id") examId: String, @Body body: RequestBody): ApiResponse<KeySaveResult>

    // Bodies of the IAM writes are not read: the lists reload after each one.
    // ───── Phase 7: Góp ý, Trợ lý AI, Quản lý nhân sự, Vai trò và quyền ─────

    /** [scope] "mine" or "all"; null filters are left out. */
    @GET("feedback")
    suspend fun feedback(
        @Query("scope") scope: String,
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int = 20,
        @Query("keyword") keyword: String? = null,
        @Query("status") status: String? = null,
        @Query("type") type: String? = null,
    ): ApiResponse<FeedbackListDto>

    @GET("feedback/unread-count")
    suspend fun feedbackUnread(): ApiResponse<CountDto>

    /** Opening it marks it read for the author. */
    @GET("feedback/{id}")
    suspend fun feedbackItem(@Path("id") id: String): ApiResponse<FeedbackDetailDto>

    @POST("feedback")
    suspend fun createFeedback(@Body body: FeedbackCreateRequest): ApiResponse<IdDto>

    @POST("feedback/{id}/replies")
    suspend fun replyFeedback(@Path("id") id: String, @Body body: ContentRequest): ApiResponse<FeedbackDetailDto>

    /** SYS.AD. */
    @PATCH("feedback/{id}/status")
    suspend fun setFeedbackStatus(@Path("id") id: String, @Body body: StatusRequest): ApiResponse<FeedbackDetailDto>

    /** Part name "file"; 15 MB at most (the server refuses larger). */
    @Multipart
    @POST("feedback/{id}/images")
    suspend fun addFeedbackImage(@Path("id") id: String, @Part file: MultipartBody.Part): ApiResponse<IdDto>

    @GET("assistant/status")
    suspend fun assistantStatus(): ApiResponse<AssistantStatusDto>

    @POST("assistant/chat")
    suspend fun assistantChat(@Body body: ChatRequest): ApiResponse<ChatReplyDto>

    /** USER.AD. */
    @GET("iam/users")
    suspend fun users(
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int = 20,
        @Query("keyword") keyword: String? = null,
    ): ApiResponse<Paged<UserRowDto>>

    /** { username, fullName, roleId, password } */
    @POST("iam/users")
    suspend fun createUser(@Body body: RequestBody): Response<Unit>

    /** { fullName?, roleId?, status? } */
    @PATCH("iam/users/{id}")
    suspend fun updateUser(@Path("id") id: String, @Body body: RequestBody): Response<Unit>

    /** { password }; 204. */
    @POST("iam/users/{id}/password-reset")
    suspend fun resetPassword(@Path("id") id: String, @Body body: RequestBody): Response<Unit>

    @GET("iam/roles/options")
    suspend fun roleOptions(): ApiResponse<List<RoleOptionDto>>

    @GET("iam/roles")
    suspend fun roles(): ApiResponse<List<RoleRowDto>>

    @GET("iam/roles/{id}")
    suspend fun role(@Path("id") id: String): ApiResponse<RoleDetailDto>

    /** { name, description?, permissions } */
    @POST("iam/roles")
    suspend fun createRole(@Body body: RequestBody): Response<Unit>

    /** { description, permissions } */
    @PUT("iam/roles/{id}")
    suspend fun updateRole(@Path("id") id: String, @Body body: RequestBody): Response<Unit>

    /** 204; refused while the role still has accounts. */
    @DELETE("iam/roles/{id}")
    suspend fun deleteRole(@Path("id") id: String): Response<Unit>

    @GET("iam/permissions")
    suspend fun permissions(): ApiResponse<List<PermissionGroupDto>>

    // ───── Phase 8: ExamDSL, Trợ lý AI (quản trị), Mẫu bảng điểm, Sổ điểm và hệ số, Nhật ký thao tác ─────

    /** EXAM.AD. { status, data: { source: string | null } }, read with [DslJson]. */
    @GET("exams/{id}/dsl")
    suspend fun examDsl(@Path("id") examId: String): ResponseBody

    /** The exam's fields from the compiler's exam block, numbers as it wrote them. */
    @PATCH("exams/{id}")
    suspend fun patchExamRaw(@Path("id") id: String, @Body body: RequestBody): ResponseBody

    /** EXAM.AD. { source } */
    @PUT("exams/{id}/dsl")
    suspend fun putExamDsl(@Path("id") examId: String, @Body body: RequestBody): ResponseBody

    /** EXAM.AD. { status, data: { submissions: [{ studentName, raw }] } }: kept raw for the compiler's simulate. */
    @GET("exams/{id}/dsl/sheets")
    suspend fun examDslSheets(@Path("id") examId: String): ResponseBody

    /** SYS.AD. Null month: this month (Vietnam time). */
    @GET("ai/usage")
    suspend fun aiUsage(@Query("month") month: String?): ApiResponse<AiUsageDto>

    @GET("ai/settings")
    suspend fun aiSettings(): ApiResponse<AiSettingsDto>

    @PUT("ai/settings")
    suspend fun putAiSettings(@Body body: AiSettingsRequest): ApiResponse<AiSettingsDto>

    @POST("ai/test")
    suspend fun aiTest(): ApiResponse<AiTestResultDto>

    @GET("report-templates/default")
    suspend fun reportTemplate(): ApiResponse<ReportTemplateDto>

    /** SYS.AD. { config } */
    @PUT("report-templates/default")
    suspend fun putReportTemplate(@Body body: ReportTemplateRequest): ResponseBody

    /** SYS.AD. The ExamDSL's report block as the compiler wrote it: { config }. */
    @PUT("report-templates/default")
    suspend fun putReportTemplateRaw(@Body body: RequestBody): ResponseBody

    /** SYS.AD. { name, weight, sortOrder } */
    @POST("assessment-categories")
    suspend fun createCategory(@Body body: RequestBody): ResponseBody

    /** SYS.AD. Any of { name, weight, headerFill, headerFont, sortOrder }. */
    @PATCH("assessment-categories/{id}")
    suspend fun updateCategory(@Path("id") id: String, @Body body: RequestBody): ResponseBody

    @DELETE("assessment-categories/{id}")
    suspend fun deleteCategory(@Path("id") id: String): Response<Unit>

    /** SYS.AD. { config } */
    @PUT("gradebook-template")
    suspend fun putGradebookTemplate(@Body body: GradebookTemplateRequest): ResponseBody

    /** SYS.AD. Newest first; [keyword] filters the action code. Read with [DslJson]: before and after stay raw. */
    @GET("audit-logs")
    suspend fun auditLogs(
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int = 50,
        @Query("keyword") keyword: String? = null,
    ): ResponseBody

    @GET("exams/{examId}/submissions")
    suspend fun submissions(@Path("examId") examId: String): ApiResponse<List<SubmissionRowDto>>

    @Multipart
    @POST("exams/{examId}/submissions/{studentId}/images")
    suspend fun uploadImage(
        @Path("examId") examId: String,
        @Path("studentId") studentId: String,
        @Part file: MultipartBody.Part, // part name must be "file"
    ): ApiResponse<SubmissionRowDto>

    @PUT("exams/{examId}/submissions/{studentId}/absent")
    suspend fun setAbsent(
        @Path("examId") examId: String,
        @Path("studentId") studentId: String,
        @Body body: AbsentRequest,
    ): Response<Unit>

    @GET("submissions/{id}")
    suspend fun submission(@Path("id") id: String): ApiResponse<SubmissionDetailDto>

    /** Review: [ifMatch] is the paper's version; 412 when someone else changed it first. Body from [answerBody]. */
    @PATCH("submissions/{id}/answers/{q}")
    suspend fun setAnswer(
        @Path("id") id: String,
        @Path("q") q: Int,
        @Header("If-Match") ifMatch: String,
        @Body body: RequestBody,
    ): ApiResponse<SubmissionDetailDto>

    @PATCH("submissions/{id}")
    suspend fun setVersionCode(
        @Path("id") id: String,
        @Header("If-Match") ifMatch: String,
        @Body body: VersionCodeRequest,
    ): ApiResponse<SubmissionDetailDto>

    /** "Duyệt xong": keeps the other answers as the AI read them. */
    @POST("submissions/{id}/confirm")
    suspend fun confirm(@Path("id") id: String, @Header("If-Match") ifMatch: String): ApiResponse<SubmissionDetailDto>

    @DELETE("submission-images/{id}")
    suspend fun deleteImage(@Path("id") id: String): Response<Unit>

    @POST("submission-images/{id}/move")
    suspend fun moveImage(@Path("id") id: String, @Body body: MoveImageRequest): Response<Unit>

    @POST("exams/{examId}/grading-runs")
    suspend fun startGrading(
        @Path("examId") examId: String,
        @Body body: GradingRunRequest,
    ): ApiResponse<GradingRunDto>

    @GET("exams/{examId}/grading-runs/latest") // data is null before the first run
    suspend fun latestRun(@Path("examId") examId: String): ApiResponse<GradingRunDto>

    /** Progress of one run; the web asks every 2 s. */
    @GET("exams/{examId}/grading-runs/{runId}")
    suspend fun gradingRun(@Path("examId") examId: String, @Path("runId") runId: String): ApiResponse<GradingRunDto>
}

/**
 * `{"finalChoice": …}` with an explicit null for "–" (bỏ trống): Moshi leaves nulls out, and the server needs the key.
 */
fun answerJson(choice: String?): String =
    "{\"finalChoice\":${if (choice == null) "null" else ApiClient.moshi.adapter(String::class.java).toJson(choice)}}"

fun answerBody(choice: String?): RequestBody = answerJson(choice).toRequestBody("application/json".toMediaType())

/**
 * A JSON body that keeps explicit nulls ("teacherId": null removes the teacher; "status": null clears an attendance
 * code). Values: strings, numbers, booleans, null, lists and maps of those.
 */
fun jsonText(body: Map<String, Any?>): String {
    val type = com.squareup.moshi.Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    return ApiClient.moshi.adapter<Map<String, Any?>>(type).serializeNulls().toJson(body)
}

fun jsonBody(body: Map<String, Any?>): RequestBody = jsonText(body).toRequestBody("application/json".toMediaType())
