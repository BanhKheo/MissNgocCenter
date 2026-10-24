package com.missngoc.mobile.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.local.entity.UploadStatus
import com.missngoc.mobile.data.remote.toUserMessage
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import java.io.File
import java.io.IOException

/**
 * Uploads every PENDING photo in pending_uploads, oldest first. Network or server errors retry later with
 * backoff; a refusal from the server (bad photo, duplicate, archived exam) marks the photo FAILED for the user.
 */
class UploadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = applicationContext.appContainer
        val dao = container.database.pendingUploadDao()
        if (container.tokenStore.token() == null) return Result.success() // resumes after the next login

        while (true) {
            val next = dao.getWaiting().firstOrNull() ?: return Result.success()
            val file = File(next.filePath)
            if (!file.exists()) {
                dao.update(next.copy(status = UploadStatus.FAILED, error = "Không tìm thấy file ảnh"))
                continue
            }
            try {
                val part = MultipartBody.Part.createFormData("file", file.name, file.asRequestBody("image/jpeg".toMediaType()))
                container.api.uploadImage(next.examId, next.studentId, part)
                file.delete()
                dao.delete(next)
            } catch (e: HttpException) {
                when {
                    e.code() == 401 -> return Result.success()
                    e.code() >= 500 -> return Result.retry()
                    else -> dao.update(next.copy(status = UploadStatus.FAILED, error = e.toUserMessage()))
                }
            } catch (e: IOException) {
                return Result.retry()
            }
        }
    }

    companion object {
        const val NAME = "upload-queue"
    }
}
