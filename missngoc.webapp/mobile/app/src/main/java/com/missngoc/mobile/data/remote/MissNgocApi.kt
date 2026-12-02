package com.missngoc.mobile.data.remote

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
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

    @GET("classes")
    suspend fun classes(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 200,
    ): ApiResponse<Paged<ClassDto>>

    @GET("exams")
    suspend fun exams(
        @Query("classId") classId: String,
        @Query("pageSize") pageSize: Int = 200,
    ): ApiResponse<Paged<ExamDto>>

    @GET("exams/{examId}/submissions")
    suspend fun submissions(@Path("examId") examId: String): ApiResponse<List<SubmissionRowDto>>

    @Multipart
    @POST("exams/{examId}/submissions/{studentId}/images")
    suspend fun uploadImage(
        @Path("examId") examId: String,
        @Path("studentId") studentId: String,
        @Part file: MultipartBody.Part, // part name must be "file"
    ): ApiResponse<SubmissionRowDto>

    @POST("exams/{examId}/grading-runs")
    suspend fun startGrading(
        @Path("examId") examId: String,
        @Body body: GradingRunRequest,
    ): ApiResponse<GradingRunDto>

    @GET("exams/{examId}/grading-runs/latest") // data is null before the first run
    suspend fun latestRun(@Path("examId") examId: String): ApiResponse<GradingRunDto>
}
