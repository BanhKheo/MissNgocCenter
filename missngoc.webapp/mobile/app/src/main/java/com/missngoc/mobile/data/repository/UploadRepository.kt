package com.missngoc.mobile.data.repository

import android.content.Context
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.missngoc.mobile.core.util.CropRect
import com.missngoc.mobile.core.util.PhotoWarning
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.SessionStore
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.local.entity.UploadStatus
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.ProgressRequestBody
import com.missngoc.mobile.data.remote.isRetryableStatus
import com.missngoc.mobile.data.remote.statusOrNull
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.util.ImageUtils
import com.missngoc.mobile.work.UploadWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/** What happened to a photo after "Dùng ảnh này" (UI-SCREENS.md section 8). */
sealed interface SendResult {
    /** On the server, or it was there already ("đã tải lên cho học sinh này"). */
    data object Accepted : SendResult

    /** No network, timeout, server restarting: kept in the queue, sent later by [UploadWorker]. */
    data object Queued : SendResult

    /** The server refused it (400, 409…): its message, and the photo is not kept, as on the web. */
    data class Refused(val message: String) : SendResult
}

/** A photo taken or chosen, made upright and small, waiting on the check step. */
data class PreparedPhoto(val path: String, val warnings: List<PhotoWarning>)

/** What Chụp một học sinh needs from the queue; an interface so its ViewModel can be tested. */
interface PhotoSender {
    suspend fun prepare(source: Uri): PreparedPhoto
    suspend fun saveAndSend(
        photo: PreparedPhoto,
        crop: CropRect,
        target: PhotoTarget,
        onProgress: (Int) -> Unit,
    ): SendResult

    fun discardPrepared(photo: PreparedPhoto)
}

/** Whose paper a photo is: exam and student, with names for the banner and notifications. */
data class PhotoTarget(val examId: String, val examTitle: String?, val studentId: String, val studentName: String)

/**
 * The photo queue of the signed-in account (Room `pending_uploads` and files in `filesDir/captures`), as the web's
 * photoQueue.ts. A photo is saved on the phone first and then sent at once; it is claimed while sending, so the
 * Capture screen and [UploadWorker] never send the same photo twice.
 */
class UploadRepository(
    private val context: Context,
    private val api: MissNgocApi,
    private val db: MissNgocDatabase,
    private val sessionStore: SessionStore,
    /** Claims left by a killed process are reset at start; nothing is claimed before that. */
    private val recovery: Deferred<Int>,
) : PhotoSender {
    private val dao = db.pendingUploadDao()
    private val capturesDir = File(context.filesDir, "captures")
    private val preparedDir = File(context.cacheDir, "prepared")

    fun observe(userId: String): Flow<List<PendingUpload>> = dao.observeForUser(userId)

    /** Whether [UploadWorker] is sending, waiting for network or waiting to retry: WorkManager reports it as LiveData. */
    fun workStatus(): LiveData<List<WorkInfo>> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(UploadWorker.NAME)

    override suspend fun prepare(source: Uri): PreparedPhoto {
        val prepared = withContext(Dispatchers.Default) { ImageUtils.prepare(context, source) } // CPU work
        val file = withContext(Dispatchers.IO) {
            File(preparedDir, "${UUID.randomUUID()}.jpg").apply {
                parentFile?.mkdirs()
                writeBytes(prepared.bytes)
            }
        }
        return PreparedPhoto(file.path, prepared.warnings)
    }

    override fun discardPrepared(photo: PreparedPhoto) {
        File(photo.path).delete()
    }

    override suspend fun saveAndSend(
        photo: PreparedPhoto,
        crop: CropRect,
        target: PhotoTarget,
        onProgress: (Int) -> Unit,
    ): SendResult {
        val userId = checkNotNull(sessionStore.profile()?.id) { "Not signed in" }
        recovery.await()
        val bytes = withContext(Dispatchers.Default) { ImageUtils.crop(File(photo.path), crop) }
        val file = withContext(Dispatchers.IO) {
            File(capturesDir, "${UUID.randomUUID()}.jpg").apply {
                parentFile?.mkdirs()
                writeBytes(bytes)
            }
        }
        // Saved as claimed: the worker leaves it alone while this screen sends it
        val id = dao.insertOne(
            PendingUpload(
                examId = target.examId, studentId = target.studentId, filePath = file.path,
                status = UploadStatus.UPLOADING, userId = userId,
                studentName = target.studentName, examTitle = target.examTitle,
            )
        ).toInt()
        return try {
            send(target.examId, target.studentId, file, onProgress)
            finish(id, file)
            discardPrepared(photo)
            SendResult.Accepted
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                dao.release(id)
                enqueueUploads()
            }
            throw e
        } catch (e: Exception) {
            val message = e.toUserMessage()
            when {
                isRetryableStatus(e.statusOrNull()) -> {
                    dao.release(id)
                    enqueueUploads()
                    discardPrepared(photo)
                    SendResult.Queued
                }
                UploadWorker.isAlreadyUploaded(message) -> {
                    finish(id, file)
                    discardPrepared(photo)
                    SendResult.Accepted
                }
                else -> {
                    // As on the web: the server's answer stays on the check step, where the photo can be kept or retaken
                    dao.deleteById(id)
                    withContext(Dispatchers.IO) { file.delete() }
                    SendResult.Refused(message)
                }
            }
        }
    }

    private suspend fun send(examId: String, studentId: String, file: File, onProgress: (Int) -> Unit) {
        val body = ProgressRequestBody(file.asRequestBody(JPEG), onProgress)
        val part = MultipartBody.Part.createFormData("file", "bai.jpg", body)
        api.uploadImage(examId, studentId, part)
    }

    private suspend fun finish(id: Int, file: File) {
        withContext(Dispatchers.IO) { file.delete() }
        dao.deleteById(id)
    }

    /** "Thử ngay": refused photos go back to the queue and the queue runs now. */
    suspend fun retryAll(userId: String) {
        dao.retryFailed(userId)
        enqueueUploads()
    }

    /** "Bỏ ảnh này": the photo exists nowhere else, so the screen asks first. */
    suspend fun discard(upload: PendingUpload) {
        withContext(Dispatchers.IO) { File(upload.filePath).delete() }
        dao.delete(upload)
    }

    suspend fun retry(upload: PendingUpload) {
        dao.update(upload.copy(status = UploadStatus.PENDING, error = null))
        enqueueUploads()
    }

    fun enqueueUploads() {
        val request = OneTimeWorkRequestBuilder<UploadWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        // APPEND_OR_REPLACE: a photo saved while the worker is running still gets its own run afterwards
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UploadWorker.NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** Photos saved by a build before database version 2 have no owner; [userId] is the first account signed in since. */
    suspend fun adoptOrphanPhotos(userId: String): Int = dao.adoptOrphans(userId)

    fun countForUser(userId: String): Flow<Int> = dao.countForUser(userId)

    private companion object {
        val JPEG = "image/jpeg".toMediaType()
    }
}
