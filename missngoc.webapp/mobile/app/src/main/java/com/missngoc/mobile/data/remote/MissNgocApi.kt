package com.missngoc.mobile.data.remote

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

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
